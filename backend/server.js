require("dotenv").config();
const express = require("express");
const helmet = require("helmet");
const cors = require("cors");
const jwt = require("jsonwebtoken");
const crypto = require("crypto");
const rateLimit = require("express-rate-limit");
const { Pool } = require("pg");
const { sendOtpSms } = require("./services/sms");
const { createPayment } = require("./services/payment");
const { submitRecharge } = require("./services/recharge");
const { activateWifi } = require("./services/wifi");

const isProd = process.env.NODE_ENV === "production";
const JWT_ISSUER = "internet-seller-pro";

function loadSecret(name) {
  const value = process.env[name];
  if (value && value.length >= 16) return value;
  if (isProd) {
    throw new Error(`${name} must be configured with at least 16 characters in production`);
  }
  console.warn(`[WARN] ${name} not set; using ephemeral in-memory secret for development.`);
  return crypto.randomBytes(32).toString("hex");
}

const JWT_SECRET = loadSecret("JWT_SECRET");
const OTP_SECRET = loadSecret("OTP_SECRET");

const app = express();
app.set("trust proxy", 1);

const db = new Pool({
  connectionString: process.env.DATABASE_URL,
  ssl: isProd ? { rejectUnauthorized: true } : false
});

app.use(helmet());
app.use(
  cors({
    origin: process.env.APP_ORIGIN || false
  })
);

// Preserve raw bytes for HMAC signature verification on payment webhooks.
app.use("/webhooks/payment", express.raw({ type: "application/json", limit: "64kb" }));
app.use(express.json({ limit: "20kb" }));

const sendOtpLimiter = rateLimit({
  windowMs: 15 * 60 * 1000,
  limit: 5,
  standardHeaders: "draft-7",
  legacyHeaders: false
});

const verifyOtpLimiter = rateLimit({
  windowMs: 15 * 60 * 1000,
  limit: 15,
  standardHeaders: "draft-7",
  legacyHeaders: false
});

function phoneValid(phone) {
  return /^[6-9]\d{9}$/.test(String(phone || ""));
}

function parsePositiveInt(value) {
  const num = Number(value);
  return Number.isSafeInteger(num) && num > 0 ? num : null;
}

function otpHash(phone, otp) {
  return crypto
    .createHmac("sha256", OTP_SECRET)
    .update(`${phone}:${otp}`)
    .digest("hex");
}

function safeEqualHex(expectedHex, suppliedHex) {
  if (typeof expectedHex !== "string" || typeof suppliedHex !== "string") return false;
  const expectedBuf = Buffer.from(expectedHex, "utf8");
  const suppliedBuf = Buffer.from(suppliedHex, "utf8");
  if (expectedBuf.length !== suppliedBuf.length) return false;
  return crypto.timingSafeEqual(expectedBuf, suppliedBuf);
}

async function auth(req, res, next) {
  try {
    const header = req.headers.authorization || "";
    const token = header.startsWith("Bearer ") ? header.slice(7).trim() : "";
    if (!token) {
      return res.status(401).json({ error: "Login required" });
    }
    const decoded = jwt.verify(token, JWT_SECRET, {
      algorithms: ["HS256"],
      issuer: JWT_ISSUER
    });
    const userId = parsePositiveInt(decoded.sub);
    if (!userId) {
      return res.status(401).json({ error: "Invalid token subject" });
    }
    const result = await db.query(
      "SELECT id, phone, role FROM users WHERE id = $1",
      [userId]
    );
    if (!result.rowCount) {
      return res.status(401).json({ error: "User account not found" });
    }
    req.user = result.rows[0];
    next();
  } catch {
    return res.status(401).json({ error: "Invalid or expired token" });
  }
}

function admin(req, res, next) {
  if (!req.user || req.user.role !== "ADMIN") {
    return res.status(403).json({ error: "Admin access required" });
  }
  next();
}

app.get("/health", async (req, res) => {
  try {
    await db.query("SELECT 1");
    res.json({ status: "ok", service: "Internet Seller Pro" });
  } catch {
    res.status(503).json({ status: "degraded", error: "Database unavailable" });
  }
});

// Send real OTP through configured SMS provider.
app.post("/auth/send-otp", sendOtpLimiter, async (req, res) => {
  try {
    const { phone } = req.body || {};
    if (!phoneValid(phone)) {
      return res.status(400).json({ error: "Invalid mobile number" });
    }
    const otp = String(crypto.randomInt(100000, 1000000));
    await db.query(
      `INSERT INTO otp_codes (phone, otp_hash, expires_at)
       VALUES ($1, $2, NOW() + INTERVAL '5 minutes')`,
      [phone, otpHash(phone, otp)]
    );
    await sendOtpSms(phone, otp);
    res.json({ message: "OTP sent" });
  } catch (e) {
    console.error("OTP send error:", e.message);
    res.status(502).json({ error: "OTP delivery failed" });
  }
});

// Verify OTP and issue signed JWT.
app.post("/auth/verify-otp", verifyOtpLimiter, async (req, res) => {
  const client = await db.connect();
  try {
    const { phone, otp } = req.body || {};
    if (!phoneValid(phone) || !/^\d{6}$/.test(String(otp || ""))) {
      return res.status(400).json({ error: "Invalid phone or OTP" });
    }
    await client.query("BEGIN");
    const result = await client.query(
      `SELECT * FROM otp_codes
       WHERE phone = $1 AND used = FALSE AND expires_at > NOW()
       ORDER BY id DESC LIMIT 1 FOR UPDATE`,
      [phone]
    );
    if (!result.rowCount) {
      await client.query("ROLLBACK");
      return res.status(400).json({ error: "OTP expired or not found" });
    }
    const record = result.rows[0];
    if (record.attempts >= 5) {
      await client.query("ROLLBACK");
      return res.status(429).json({ error: "Too many attempts" });
    }
    const submittedHash = otpHash(phone, String(otp));
    if (!safeEqualHex(record.otp_hash, submittedHash)) {
      await client.query(
        "UPDATE otp_codes SET attempts = attempts + 1 WHERE id = $1",
        [record.id]
      );
      await client.query("COMMIT");
      return res.status(400).json({ error: "Incorrect OTP" });
    }
    await client.query("UPDATE otp_codes SET used = TRUE WHERE id = $1", [record.id]);
    const userResult = await client.query(
      `INSERT INTO users (phone) VALUES ($1)
       ON CONFLICT (phone) DO UPDATE SET phone = EXCLUDED.phone
       RETURNING id, phone, role`,
      [phone]
    );
    const user = userResult.rows[0];
    await client.query(
      `INSERT INTO wallets (user_id) VALUES ($1)
       ON CONFLICT (user_id) DO NOTHING`,
      [user.id]
    );
    await client.query("COMMIT");

    const token = jwt.sign(
      { sub: String(user.id), role: user.role },
      JWT_SECRET,
      { algorithm: "HS256", expiresIn: "7d", issuer: JWT_ISSUER }
    );
    res.json({ token, user });
  } catch (e) {
    await client.query("ROLLBACK");
    console.error("OTP verify error:", e.message);
    res.status(500).json({ error: "Login failed" });
  } finally {
    client.release();
  }
});

// Get active plans.
app.get("/plans", async (req, res) => {
  try {
    const result = await db.query(
      `SELECT id, name, plan_type, validity, price_paise, active
       FROM plans WHERE active = TRUE ORDER BY price_paise`
    );
    res.json(result.rows);
  } catch {
    res.status(500).json({ error: "Could not load plans" });
  }
});

// Get authenticated user's wallet balance.
app.get("/wallet", auth, async (req, res) => {
  try {
    const result = await db.query(
      "SELECT balance_paise FROM wallets WHERE user_id = $1",
      [req.user.id]
    );
    res.json(result.rows[0] || { balance_paise: 0 });
  } catch {
    res.status(500).json({ error: "Wallet unavailable" });
  }
});

// Create an order with server-authoritative pricing.
app.post("/orders", auth, async (req, res) => {
  try {
    const planId = parsePositiveInt(req.body?.planId);
    if (!planId) {
      return res.status(400).json({ error: "Valid planId required" });
    }
    const plan = await db.query(
      "SELECT id, price_paise FROM plans WHERE id = $1 AND active = TRUE",
      [planId]
    );
    if (!plan.rowCount) {
      return res.status(404).json({ error: "Plan not found" });
    }
    const p = plan.rows[0];
    const result = await db.query(
      `INSERT INTO orders (user_id, plan_id, amount_paise)
       VALUES ($1, $2, $3) RETURNING *`,
      [req.user.id, p.id, p.price_paise]
    );
    res.status(201).json(result.rows[0]);
  } catch {
    res.status(500).json({ error: "Order creation failed" });
  }
});

// Customer order history.
app.get("/orders", auth, async (req, res) => {
  try {
    const result = await db.query(
      `SELECT o.id, o.user_id, o.plan_id, o.amount_paise, o.status, o.created_at,
              p.name AS plan_name, p.plan_type
       FROM orders o
       JOIN plans p ON p.id = o.plan_id
       WHERE o.user_id = $1
       ORDER BY o.id DESC`,
      [req.user.id]
    );
    res.json(result.rows);
  } catch {
    res.status(500).json({ error: "Could not load orders" });
  }
});

// Create payment session via configured gateway.
app.post("/payments/create", auth, async (req, res) => {
  try {
    const orderId = parsePositiveInt(req.body?.orderId);
    if (!orderId) {
      return res.status(400).json({ error: "Valid orderId required" });
    }
    const order = await db.query(
      `SELECT * FROM orders
       WHERE id = $1 AND user_id = $2 AND status = 'PENDING'`,
      [orderId, req.user.id]
    );
    if (!order.rowCount) {
      return res.status(404).json({ error: "Pending order not found" });
    }
    const gateway = await createPayment(order.rows[0]);
    if (!gateway.payment_id || !gateway.checkout_url) {
      return res.status(502).json({ error: "Unexpected payment provider response" });
    }
    const saved = await db.query(
      `INSERT INTO payments (order_id, provider_payment_id, amount_paise)
       VALUES ($1, $2, $3) RETURNING id, status`,
      [order.rows[0].id, String(gateway.payment_id), order.rows[0].amount_paise]
    );
    res.json({
      payment: saved.rows[0],
      checkoutUrl: String(gateway.checkout_url)
    });
  } catch (e) {
    console.error("Payment create error:", e.message);
    res.status(502).json({ error: "Payment creation failed" });
  }
});

// Payment webhook with raw-body HMAC-SHA256 verification and replay protection.
app.post("/webhooks/payment", async (req, res) => {
  const secret = process.env.PAYMENT_WEBHOOK_SECRET;
  if (!secret) {
    return res.status(503).send("Webhook not configured");
  }
  if (!Buffer.isBuffer(req.body)) {
    return res.status(400).send("Invalid raw body");
  }
  const signature = String(req.headers["x-provider-signature"] || "");
  const expected = crypto
    .createHmac("sha256", secret)
    .update(req.body)
    .digest("hex");

  if (!safeEqualHex(expected, signature)) {
    return res.status(401).send("Invalid signature");
  }

  const client = await db.connect();
  try {
    const event = JSON.parse(req.body.toString("utf8"));
    const eventId = String(event.id || "").trim();
    const paymentId = String(event.payment_id || "").trim();
    const paid = event.status === "SUCCESS";
    if (!eventId || !paymentId) {
      return res.status(400).send("Invalid event");
    }

    await client.query("BEGIN");
    const inserted = await client.query(
      `INSERT INTO webhook_events (provider, event_id)
       VALUES ('PAYMENT', $1)
       ON CONFLICT DO NOTHING RETURNING id`,
      [eventId]
    );
    if (!inserted.rowCount) {
      await client.query("COMMIT");
      return res.json({ received: true, duplicate: true });
    }

    if (paid) {
      const payment = await client.query(
        `SELECT * FROM payments
         WHERE provider_payment_id = $1 FOR UPDATE`,
        [paymentId]
      );
      if (payment.rowCount) {
        const p = payment.rows[0];
        if (Number(event.amount) !== Number(p.amount_paise)) {
          await client.query("ROLLBACK");
          return res.status(400).send("Amount mismatch");
        }
        await client.query(
          "UPDATE payments SET status = 'SUCCESS' WHERE id = $1",
          [p.id]
        );
        await client.query(
          `UPDATE orders SET status = 'PAID'
           WHERE id = $1 AND status = 'PENDING'`,
          [p.order_id]
        );
      }
    }

    await client.query("COMMIT");
    res.json({ received: true });
  } catch (e) {
    await client.query("ROLLBACK");
    console.error("Webhook error:", e.message);
    res.status(500).send("Webhook processing failed");
  } finally {
    client.release();
  }
});

// Mobile recharge: verified paid order only.
app.post("/recharge", auth, async (req, res) => {
  try {
    const orderId = parsePositiveInt(req.body?.orderId);
    const mobileNumber = String(req.body?.mobileNumber || "").trim();
    const operatorCode = String(req.body?.operatorCode || "").trim().toUpperCase();
    if (!orderId || !phoneValid(mobileNumber) || !operatorCode) {
      return res.status(400).json({ error: "Invalid recharge details" });
    }
    const order = await db.query(
      `SELECT o.* FROM orders o
       JOIN plans p ON p.id = o.plan_id
       WHERE o.id = $1 AND o.user_id = $2 AND o.status = 'PAID' AND p.plan_type = 'MOBILE'`,
      [orderId, req.user.id]
    );
    if (!order.rowCount) {
      return res.status(400).json({ error: "Paid mobile order required" });
    }
    const saved = await db.query(
      `INSERT INTO recharge_requests (order_id, mobile_number, operator_code)
       VALUES ($1, $2, $3) RETURNING id`,
      [orderId, mobileNumber, operatorCode]
    );
    const result = await submitRecharge({
      orderId,
      mobileNumber,
      operatorCode,
      amountRupees: Number(order.rows[0].amount_paise) / 100
    });
    if (!result.reference || !result.status) {
      return res.status(502).json({
        error: "Unexpected recharge provider response",
        requestId: saved.rows[0].id
      });
    }
    await db.query(
      `UPDATE recharge_requests
       SET provider_reference = $1, status = $2 WHERE id = $3`,
      [String(result.reference), String(result.status), saved.rows[0].id]
    );
    res.json({
      requestId: saved.rows[0].id,
      providerStatus: String(result.status)
    });
  } catch (e) {
    console.error("Recharge error:", e.message);
    res.status(502).json({ error: "Recharge provider request failed" });
  }
});

// Active Wi-Fi plans.
app.get("/wifi/plans", async (req, res) => {
  try {
    const result = await db.query(
      `SELECT id, name, plan_type, validity, price_paise, active
       FROM plans WHERE plan_type = 'WIFI' AND active = TRUE ORDER BY price_paise`
    );
    res.json(result.rows);
  } catch {
    res.status(500).json({ error: "Could not load Wi-Fi plans" });
  }
});

// Wi-Fi access activation: verified paid Wi-Fi order only.
app.post("/wifi/access", auth, async (req, res) => {
  try {
    const orderId = parsePositiveInt(req.body?.orderId);
    if (!orderId) {
      return res.status(400).json({ error: "Valid paid orderId required" });
    }
    const order = await db.query(
      `SELECT o.id, o.plan_id FROM orders o
       JOIN plans p ON p.id = o.plan_id
       WHERE o.id = $1 AND o.user_id = $2 AND o.status = 'PAID' AND p.plan_type = 'WIFI'`,
      [orderId, req.user.id]
    );
    if (!order.rowCount) {
      return res.status(400).json({ error: "Paid Wi-Fi order required" });
    }
    const planId = order.rows[0].plan_id;
    const saved = await db.query(
      `INSERT INTO wifi_access_requests (user_id, order_id, plan_id)
       VALUES ($1, $2, $3) RETURNING id`,
      [req.user.id, orderId, planId]
    );
    const result = await activateWifi({
      userId: req.user.id,
      planId,
      orderId,
      requestId: saved.rows[0].id
    });
    if (!result.reference || !result.status) {
      return res.status(502).json({
        error: "Unexpected Wi-Fi partner response",
        requestId: saved.rows[0].id
      });
    }
    await db.query(
      `UPDATE wifi_access_requests
       SET provider_reference = $1, status = $2 WHERE id = $3`,
      [String(result.reference), String(result.status), saved.rows[0].id]
    );
    res.json({
      requestId: saved.rows[0].id,
      providerStatus: String(result.status)
    });
  } catch (e) {
    console.error("Wi-Fi access error:", e.message);
    res.status(502).json({ error: "Wi-Fi activation failed" });
  }
});

// Admin summary report.
app.get("/admin/report", auth, admin, async (req, res) => {
  try {
    const result = await db.query(`
      SELECT
        COUNT(*)::int AS total_orders,
        COUNT(*) FILTER (WHERE status = 'PAID')::int AS paid_orders,
        COUNT(*) FILTER (WHERE status = 'PENDING')::int AS pending_orders,
        COALESCE(SUM(amount_paise) FILTER (WHERE status = 'PAID'), 0)::bigint AS sales_paise
      FROM orders
    `);
    res.json(result.rows[0]);
  } catch {
    res.status(500).json({ error: "Report unavailable" });
  }
});

// Admin recent orders.
app.get("/admin/orders", auth, admin, async (req, res) => {
  try {
    const result = await db.query(`
      SELECT o.id, u.phone AS customer_phone, p.name AS plan_name,
             o.amount_paise, o.status, o.created_at
      FROM orders o
      JOIN users u ON u.id = o.user_id
      JOIN plans p ON p.id = o.plan_id
      ORDER BY o.id DESC
      LIMIT 100
    `);
    res.json(result.rows);
  } catch {
    res.status(500).json({ error: "Orders unavailable" });
  }
});

// Global error handler.
app.use((err, req, res, _next) => {
  console.error("Unhandled API error:", err.message);
  res.status(500).json({ error: "Internal server error" });
});

const port = Number(process.env.PORT) || 3000;
app.listen(port, () => {
  console.log(`Internet Seller Pro API listening on port ${port}`);
});
