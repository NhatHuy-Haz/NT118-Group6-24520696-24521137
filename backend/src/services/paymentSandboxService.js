const crypto = require('crypto');
const { MOMO_SANDBOX_ORIGIN, ZALOPAY_SANDBOX_ORIGIN, PAYMENT_CALLBACK_ORIGIN } = require('../../network.json');

// MoMo Configuration
const MOMO_CONFIG = {
  partnerCode: process.env.MOMO_PARTNER_CODE || 'MOMOBKUN20180529',
  accessKey: process.env.MOMO_ACCESS_KEY || 'klm05TvNBzhg7h7j',
  secretKey: process.env.MOMO_SECRET_KEY || 'at67qH6mk8w5Y1nAyMoYKMWACiEi2bsa',
  endpoint: process.env.MOMO_ENDPOINT || `${MOMO_SANDBOX_ORIGIN}/v2/gateway/api/create`,
  queryEndpoint: process.env.MOMO_QUERY_ENDPOINT || `${MOMO_SANDBOX_ORIGIN}/v2/gateway/api/query`,
  redirectUrl: process.env.MOMO_REDIRECT_URL || `${PAYMENT_CALLBACK_ORIGIN}/momo-return`,
  ipnUrl: process.env.MOMO_IPN_URL || `${PAYMENT_CALLBACK_ORIGIN}/v1/payments/momo-ipn`
};

// ZaloPay Configuration
const ZALOPAY_CONFIG = {
  appId: parseInt(process.env.ZALOPAY_APP_ID || '553', 10),
  key1: process.env.ZALOPAY_KEY1 || '9phuAOYhan4urywHTh0ndEXiV3pKHr5Q',
  key2: process.env.ZALOPAY_KEY2 || 'Iyz2habzyr7AG8SgvoBCbKwKi3UzlLi3',
  endpoint: process.env.ZALOPAY_ENDPOINT || `${ZALOPAY_SANDBOX_ORIGIN}/v2/create`,
  queryEndpoint: process.env.ZALOPAY_QUERY_ENDPOINT || `${ZALOPAY_SANDBOX_ORIGIN}/v2/query`,
  callbackUrl: process.env.ZALOPAY_CALLBACK_URL || `${PAYMENT_CALLBACK_ORIGIN}/v1/payments/zalopay-callback`
};

/**
 * Tạo giao dịch MoMo Sandbox (Capture Wallet)
 */
async function createMomoPayment({ orderId, amount, orderInfo, extraData = '' }) {
  const requestId = orderId || `MM_${Date.now()}`;
  const orderIdStr = orderId || requestId;
  // Convert USD (< 1000) to VND for MoMo Sandbox (minimum 1,000 VND)
  const vndAmount = Number(amount) > 0 && Number(amount) < 1000 ? Math.round(Number(amount) * 25000) : Math.round(Number(amount));
  const amountStr = String(vndAmount);
  const requestType = 'captureWallet';

  const rawSignature = `accessKey=${MOMO_CONFIG.accessKey}&amount=${amountStr}&extraData=${extraData}&ipnUrl=${MOMO_CONFIG.ipnUrl}&orderId=${orderIdStr}&orderInfo=${orderInfo}&partnerCode=${MOMO_CONFIG.partnerCode}&redirectUrl=${MOMO_CONFIG.redirectUrl}&requestId=${requestId}&requestType=${requestType}`;
  const signature = crypto.createHmac('sha256', MOMO_CONFIG.secretKey).update(rawSignature).digest('hex');

  const payload = {
    partnerCode: MOMO_CONFIG.partnerCode,
    partnerName: 'Pettie Healthcare',
    storeId: 'PettieClinicStore',
    requestId,
    amount: parseInt(amountStr, 10),
    orderId: orderIdStr,
    orderInfo,
    redirectUrl: MOMO_CONFIG.redirectUrl,
    ipnUrl: MOMO_CONFIG.ipnUrl,
    lang: 'vi',
    extraData,
    requestType,
    signature
  };

  try {
    const res = await fetch(MOMO_CONFIG.endpoint, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(payload)
    });
    const data = await res.json();
    return {
      success: data.resultCode === 0,
      paymentUrl: data.payUrl,
      payUrl: data.payUrl,
      deeplink: data.deeplink,
      qrCodeUrl: data.qrCodeUrl,
      applink: data.applink,
      orderId: orderIdStr,
      requestId,
      resultCode: data.resultCode,
      message: data.message
    };
  } catch (error) {
    console.error('MoMo Create Payment Error:', error);
    return {
      success: false,
      message: error.message || 'Failed to connect to MoMo Sandbox'
    };
  }
}

/**
 * Truy vấn trạng thái giao dịch MoMo Sandbox
 */
async function queryMomoPayment({ orderId, requestId }) {
  const reqId = requestId || orderId;
  const rawSignature = `accessKey=${MOMO_CONFIG.accessKey}&orderId=${orderId}&partnerCode=${MOMO_CONFIG.partnerCode}&requestId=${reqId}`;
  const signature = crypto.createHmac('sha256', MOMO_CONFIG.secretKey).update(rawSignature).digest('hex');

  const payload = {
    partnerCode: MOMO_CONFIG.partnerCode,
    requestId: reqId,
    orderId,
    lang: 'vi',
    signature
  };

  try {
    const res = await fetch(MOMO_CONFIG.queryEndpoint, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(payload)
    });
    const data = await res.json();
    // resultCode = 0: thành công, 1000: chờ thanh toán
    return {
      success: data.resultCode === 0,
      isPaid: data.resultCode === 0,
      isPending: data.resultCode === 1000,
      transId: data.transId,
      resultCode: data.resultCode,
      message: data.message,
      data
    };
  } catch (error) {
    console.error('MoMo Query Payment Error:', error);
    return { success: false, message: error.message };
  }
}

/**
 * Xác thực chữ ký IPN từ MoMo
 */
function verifyMomoIpn(body) {
  try {
    const {
      accessKey = MOMO_CONFIG.accessKey,
      amount,
      extraData = '',
      message,
      orderId,
      orderInfo,
      orderType,
      partnerCode = MOMO_CONFIG.partnerCode,
      payType,
      requestId,
      responseTime,
      resultCode,
      transId,
      signature
    } = body;

    const rawSignature = `accessKey=${accessKey}&amount=${amount}&extraData=${extraData}&message=${message}&orderId=${orderId}&orderInfo=${orderInfo}&orderType=${orderType}&partnerCode=${partnerCode}&payType=${payType}&requestId=${requestId}&responseTime=${responseTime}&resultCode=${resultCode}&transId=${transId}`;
    const calculatedSignature = crypto.createHmac('sha256', MOMO_CONFIG.secretKey).update(rawSignature).digest('hex');

    return signature === calculatedSignature;
  } catch (error) {
    console.error('MoMo IPN Verification Error:', error);
    return false;
  }
}

/**
 * Lấy chuỗi ngày hiện tại theo giờ Việt Nam (Asia/Ho_Chi_Minh) định dạng YYMMDD
 */
function getVietnamYYMMDD() {
  const d = new Date();
  const formatter = new Intl.DateTimeFormat('en-CA', {
    timeZone: 'Asia/Ho_Chi_Minh',
    year: '2-digit',
    month: '2-digit',
    day: '2-digit'
  });
  const parts = formatter.formatToParts(d);
  const yy = parts.find(p => p.type === 'year').value;
  const mm = parts.find(p => p.type === 'month').value;
  const dd = parts.find(p => p.type === 'day').value;
  return `${yy}${mm}${dd}`;
}

/**
 * Tạo giao dịch ZaloPay Sandbox
 */
async function createZalopayPayment({ appTransId, amount, description, embedData = {}, item = [], appUser = 'pettie_user' }) {
  const datePrefix = `${getVietnamYYMMDD()}_`;
  let finalAppTransId = appTransId;
  if (!finalAppTransId || !finalAppTransId.startsWith(datePrefix)) {
    const randomCode = Math.floor(100000 + Math.random() * 900000);
    finalAppTransId = `${datePrefix}${randomCode}`;
  }

  const appTime = Date.now();
  const embedDataStr = typeof embedData === 'string' ? embedData : JSON.stringify(embedData);
  const itemStr = typeof item === 'string' ? item : JSON.stringify(item);
  // Convert USD (< 1000) to VND for ZaloPay Sandbox
  const amountNum = Number(amount) > 0 && Number(amount) < 1000 ? Math.round(Number(amount) * 25000) : Math.round(Number(amount));

  const data = `${ZALOPAY_CONFIG.appId}|${finalAppTransId}|${appUser}|${amountNum}|${appTime}|${embedDataStr}|${itemStr}`;
  const mac = crypto.createHmac('sha256', ZALOPAY_CONFIG.key1).update(data).digest('hex');

  const order = {
    app_id: ZALOPAY_CONFIG.appId,
    app_user: appUser,
    app_time: appTime,
    amount: amountNum,
    app_trans_id: finalAppTransId,
    embed_data: embedDataStr,
    item: itemStr,
    description: description || `Pettie - Payment for order #${finalAppTransId}`,
    bank_code: '',
    callback_url: ZALOPAY_CONFIG.callbackUrl,
    mac
  };

  try {
    const params = new URLSearchParams(order).toString();
    const res = await fetch(`${ZALOPAY_CONFIG.endpoint}?${params}`, {
      method: 'POST'
    });
    const resData = await res.json();

    let validOrderUrl = null;
    if (resData.return_code === 1 && typeof resData.order_url === 'string') {
      const trimmed = resData.order_url.trim();
      if (trimmed.startsWith('http://') || trimmed.startsWith('https://')) {
        validOrderUrl = trimmed;
      }
    }

    const isSuccess = resData.return_code === 1 && Boolean(validOrderUrl);

    return {
      success: isSuccess,
      paymentUrl: validOrderUrl,
      orderUrl: validOrderUrl,
      zpTransToken: resData.zp_trans_token,
      orderToken: resData.order_token,
      qrCode: resData.qr_code,
      appTransId: finalAppTransId,
      returnCode: resData.return_code,
      subReturnCode: resData.sub_return_code,
      subReturnMessage: resData.sub_return_message,
      message: resData.sub_return_message || resData.return_message || 'ZaloPay Sandbox payment initialized',
      data: resData
    };
  } catch (error) {
    console.error('ZaloPay Create Payment Error:', error);
    return {
      success: false,
      appTransId: finalAppTransId,
      message: error.message || 'Failed to connect to ZaloPay Sandbox'
    };
  }
}

/**
 * Truy vấn trạng thái giao dịch ZaloPay Sandbox
 */
async function queryZalopayPayment({ appTransId }) {
  const data = `${ZALOPAY_CONFIG.appId}|${appTransId}|${ZALOPAY_CONFIG.key1}`;
  const mac = crypto.createHmac('sha256', ZALOPAY_CONFIG.key1).update(data).digest('hex');

  const params = new URLSearchParams({
    app_id: ZALOPAY_CONFIG.appId,
    app_trans_id: appTransId,
    mac
  });

  try {
    const res = await fetch(`${ZALOPAY_CONFIG.queryEndpoint}?${params.toString()}`, {
      method: 'POST'
    });
    const data = await res.json();
    // return_code = 1: thành công, 3: đang xử lý / chưa thanh toán
    return {
      success: data.return_code === 1,
      isPaid: data.return_code === 1,
      isProcessing: data.return_code === 3,
      zpTransId: data.zp_trans_id,
      returnCode: data.return_code,
      message: data.return_message,
      data
    };
  } catch (error) {
    console.error('ZaloPay Query Payment Error:', error);
    return { success: false, message: error.message };
  }
}

/**
 * Xác thực chữ ký Callback từ ZaloPay
 */
function verifyZalopayCallback(body) {
  try {
    const { data: dataStr, mac: reqMac } = body;
    if (!dataStr || !reqMac) return { isValid: false };

    const calculatedMac = crypto.createHmac('sha256', ZALOPAY_CONFIG.key2).update(dataStr).digest('hex');
    const isValid = reqMac === calculatedMac;
    const parsedData = JSON.parse(dataStr);

    return {
      isValid,
      data: parsedData
    };
  } catch (error) {
    console.error('ZaloPay Callback Verification Error:', error);
    return { isValid: false, error: error.message };
  }
}

module.exports = {
  getVietnamYYMMDD,
  MOMO_CONFIG,
  ZALOPAY_CONFIG,
  createMomoPayment,
  queryMomoPayment,
  verifyMomoIpn,
  createZalopayPayment,
  queryZalopayPayment,
  verifyZalopayCallback
};
