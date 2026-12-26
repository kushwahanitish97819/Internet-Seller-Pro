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

async function activateWifi(data) {
  if (!process.env.WIFI_API_URL || !process.env.WIFI_API_KEY) {
    throw new Error("Wi-Fi partner not configured");
  }
  const url = assertHttpsUrl(process.env.WIFI_API_URL, "WIFI_API_URL");
  // Use only the API fields specified by your authorized PDOA / Wi-Fi partner.
  const response = await axios.post(
    url,
    {
      customer_id: String(data.userId),
      plan_id: String(data.planId),
      order_id: String(data.orderId),
      client_reference: String(data.requestId)
    },
    {
      headers: {
        Authorization: `Bearer ${process.env.WIFI_API_KEY}`,
        "Content-Type": "application/json"
      },
      timeout: 20000
    }
  );
  return response.data;
}

module.exports = { activateWifi };
