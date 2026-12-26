const axios = require("axios");

function assertHttpsUrl(rawUrl, label) {
  let parsed;
  try {
    parsed = new URL(rawUrl);
  } catch {
    throw new Error(`${label} URL is invalid`);
  }
  if (process.env.NODE_ENV === "production" && parsed.protocol !== "https:") {
    throw new Error(`${label} URL must use HTTPS in production`);
  }
  if (parsed.protocol !== "https:" && parsed.protocol !== "http:") {
    throw new Error(`${label} URL scheme is not allowed`);
  }
  return parsed.toString();
}

async function createPayment(order) {
  if (!process.env.PAYMENT_API_URL || !process.env.PAYMENT_API_KEY) {
    throw new Error("Payment gateway not configured");
  }
  const url = assertHttpsUrl(process.env.PAYMENT_API_URL, "PAYMENT_API_URL");
  // Replace with the exact request format of your approved payment gateway.
  const response = await axios.post(
    url,
    {
      order_id: String(order.id),
      amount: Number(order.amount_paise),
      currency: "INR"
    },
    {
      headers: {
        Authorization: `Bearer ${process.env.PAYMENT_API_KEY}`,
        "Content-Type": "application/json"
      },
      timeout: 15000
    }
  );
  return response.data;
}

module.exports = { createPayment };
