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

async function submitRecharge(data) {
  if (!process.env.RECHARGE_API_URL || !process.env.RECHARGE_API_KEY) {
    throw new Error("Recharge partner not configured");
  }
  const url = assertHttpsUrl(process.env.RECHARGE_API_URL, "RECHARGE_API_URL");
  // Adapt fields to your authorized recharge partner API docs.
  const response = await axios.post(
    url,
    {
      mobile: data.mobileNumber,
      operator: data.operatorCode,
      amount: data.amountRupees,
      client_reference: String(data.orderId)
    },
    {
      headers: {
        Authorization: `Bearer ${process.env.RECHARGE_API_KEY}`,
        "Content-Type": "application/json"
      },
      timeout: 20000
    }
  );
  return response.data;
}

module.exports = { submitRecharge };
