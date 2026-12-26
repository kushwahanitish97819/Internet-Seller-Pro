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

async function sendOtpSms(phone, otp) {
  if (!process.env.SMS_API_URL || !process.env.SMS_API_KEY) {
    throw new Error("SMS provider credentials missing");
  }
  const url = assertHttpsUrl(process.env.SMS_API_URL, "SMS_API_URL");
  // Adapt request body and headers to your SMS provider's official API docs.
  const response = await axios.post(
    url,
    {
      to: phone,
      message: `Your Internet Seller Pro OTP is ${otp}`
    },
    {
      headers: {
        Authorization: `Bearer ${process.env.SMS_API_KEY}`,
        "Content-Type": "application/json"
      },
      timeout: 10000
    }
  );
  return response.data;
}

module.exports = { sendOtpSms };
