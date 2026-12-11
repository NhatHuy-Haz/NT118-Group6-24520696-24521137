/**
 * Pettie Clinic Admin Portal - Auth & session helper
 * Handles: clinic admin login/register/forgot-password, session guard, topbar identity, logout.
 */
(function () {
  'use strict';

  var API_BASE = window.PETTIE_API_BASE || localStorage.getItem('pettie_api_base') || 'http://localhost:3000/v1';
  var STORAGE_KEYS = {
    token: 'pettie_admin_token',
    role: 'pettie_admin_role',
    clinicId: 'pettie_admin_clinic_id',
    clinicName: 'pettie_admin_clinic_name',
    userId: 'pettie_admin_user_id'
  };

  var AUTH_PAGES = ['login.html', 'register.html', 'forgot-password.html'];

  function currentPage() {
    var path = window.location.pathname || '';
    var name = path.split('/').pop();
    return name || 'index.html';
  }

  function isAuthPage() {
    return AUTH_PAGES.indexOf(currentPage().toLowerCase()) !== -1;
  }

  function getStore(remember) {
    return remember ? window.localStorage : window.sessionStorage;
  }

  function otherStore(remember) {
    return remember ? window.sessionStorage : window.localStorage;
  }

  function saveSession(data, remember) {
    var store = getStore(remember);
    var other = otherStore(remember);
    Object.keys(STORAGE_KEYS).forEach(function (k) { other.removeItem(STORAGE_KEYS[k]); });
    store.setItem(STORAGE_KEYS.token, data.token || '');
    store.setItem(STORAGE_KEYS.role, data.role || '');
    store.setItem(STORAGE_KEYS.clinicId, data.clinicId || '');
    store.setItem(STORAGE_KEYS.clinicName, data.clinicName || '');
    store.setItem(STORAGE_KEYS.userId, data.userId || '');
  }

  function readSession() {
    function read(store) {
      return {
        token: store.getItem(STORAGE_KEYS.token) || '',
        role: store.getItem(STORAGE_KEYS.role) || '',
        clinicId: store.getItem(STORAGE_KEYS.clinicId) || '',
        clinicName: store.getItem(STORAGE_KEYS.clinicName) || '',
        userId: store.getItem(STORAGE_KEYS.userId) || ''
      };
    }
    var local = read(window.localStorage);
    if (local.token) return local;
    return read(window.sessionStorage);
  }

  function clearSession() {
    [window.localStorage, window.sessionStorage].forEach(function (store) {
      Object.keys(STORAGE_KEYS).forEach(function (k) { store.removeItem(STORAGE_KEYS[k]); });
    });
  }

  function isLoggedIn() {
    var s = readSession();
    return !!(s.token && s.role === 'clinic_admin');
  }

  function redirect(to) {
    window.location.href = to;
  }

  function showMessage(type, text) {
    var el = document.getElementById('authMessage');
    if (!el) return;
    el.className = 'alert small py-2 px-3 alert-' + type;
    el.textContent = text;
    el.classList.remove('d-none');
  }

  function hideMessage() {
    var el = document.getElementById('authMessage');
    if (!el) return;
    el.className = 'alert small py-2 px-3 d-none';
    el.textContent = '';
  }

  function setLoading(btn, loading, loadingText) {
    if (!btn) return;
    if (!btn.dataset.originalText) btn.dataset.originalText = btn.textContent.trim();
    btn.disabled = !!loading;
    btn.textContent = loading ? loadingText : btn.dataset.originalText;
  }

  async function apiFetch(path, options) {
    var opts = options || {};
    var isFormData = typeof FormData !== 'undefined' && opts.body instanceof FormData;
    var headers = Object.assign({}, opts.headers || {});
    // Let the browser set the multipart boundary for FormData bodies.
    if (isFormData) {
      delete headers['Content-Type'];
      delete headers['content-type'];
    } else if (!headers['Content-Type'] && !headers['content-type']) {
      headers['Content-Type'] = 'application/json';
    }
    var session = readSession();
    if (session.token && !headers.Authorization) {
      headers.Authorization = 'Bearer ' + session.token;
    }
    var res;
    try {
      res = await fetch(API_BASE + path, {
        method: opts.method || 'GET',
        headers: headers,
        body:
          opts.body === undefined || opts.body === null
            ? undefined
            : isFormData
              ? opts.body
              : JSON.stringify(opts.body)
      });
    } catch (err) {
      throw new Error('Cannot connect to server. Please make sure the backend is running.');
    }

    var payload = null;
    var text = await res.text();
    try { payload = text ? JSON.parse(text) : null; } catch (e) { payload = null; }

    // Centralized session-expiry handling: drop the stale token and go back to login.
    // Auth pages are exempt so a wrong password can still show its inline message.
    if (res.status === 401) {
      clearSession();
      if (!isAuthPage()) {
        redirect('login.html');
      }
    }

    if (!res.ok) {
      var msg = (payload && payload.error && payload.error.message) ||
                (payload && payload.message) ||
                'Request failed. Please try again.';
      var err = new Error(msg);
      err.status = res.status;
      err.payload = payload;
      throw err;
    }
    return payload;
  }

  function getVal(id) {
    var el = document.getElementById(id);
    return el ? String(el.value || '').trim() : '';
  }

  // ---------- Login ----------
  function initLogin() {
    var form = document.getElementById('loginForm');
    if (!form) return;
    form.addEventListener('submit', async function (e) {
      e.preventDefault();
      hideMessage();
      var email = getVal('loginEmail');
      var password = getVal('loginPassword');
      var remember = !!(document.getElementById('rememberMe') && document.getElementById('rememberMe').checked);
      if (!email || !password) {
        showMessage('danger', 'Please enter your email and password.');
        return;
      }
      var btn = document.getElementById('loginBtn');
      setLoading(btn, true, 'Logging in...');
      try {
        var res = await apiFetch('/auth/clinic/login', {
          method: 'POST',
          body: { email: email, password: password }
        });
        var data = (res && res.data) || {};
        saveSession({
          token: data.token,
          role: data.role || (data.user && data.user.role) || 'clinic_admin',
          clinicId: data.clinicId || (data.clinic && data.clinic.id) || '',
          clinicName: data.clinicName || (data.clinic && data.clinic.name) || '',
          userId: data.userId || (data.user && data.user.id) || ''
        }, remember);
        redirect('index.html');
      } catch (err) {
        showMessage('danger', err.message || 'Login failed.');
      } finally {
        setLoading(btn, false);
      }
    });
  }

  // ---------- Register ----------
  function initRegister() {
    var form = document.getElementById('registerForm');
    if (!form) return;
    form.addEventListener('submit', async function (e) {
      e.preventDefault();
      hideMessage();
      var clinicName = getVal('clinicName');
      var email = getVal('registerEmail');
      var password = getVal('registerPassword');
      var confirmPassword = getVal('registerConfirmPassword');

      if (!clinicName || !email || !password || !confirmPassword) {
        showMessage('danger', 'Please fill in all fields.');
        return;
      }
      if (password.length < 8) {
        showMessage('danger', 'Password must be at least 8 characters.');
        return;
      }
      if (password !== confirmPassword) {
        showMessage('danger', 'Password and Confirm Password do not match.');
        return;
      }

      var btn = document.getElementById('registerBtn');
      setLoading(btn, true, 'Creating account...');
      try {
        await apiFetch('/auth/clinic/register', {
          method: 'POST',
          body: { clinicName: clinicName, email: email, password: password }
        });
        showMessage('success', 'Registration successful! Redirecting to login...');
        form.reset();
        setTimeout(function () { redirect('login.html'); }, 1200);
      } catch (err) {
        showMessage('danger', err.message || 'Registration failed.');
      } finally {
        setLoading(btn, false);
      }
    });
  }

  // ---------- Forgot password (2-step) ----------
  function initForgotPassword() {
    var emailForm = document.getElementById('forgotEmailForm');
    var resetForm = document.getElementById('forgotResetForm');
    if (!emailForm || !resetForm) return;

    var currentEmail = '';

    emailForm.addEventListener('submit', async function (e) {
      e.preventDefault();
      hideMessage();
      var email = getVal('forgotEmail');
      if (!email) {
        showMessage('danger', 'Please enter your email address.');
        return;
      }
      var btn = document.getElementById('sendOtpBtn');
      setLoading(btn, true, 'Sending OTP...');
      try {
        await apiFetch('/auth/otp/send', {
          method: 'POST',
          body: { email: email }
        });
        currentEmail = email;
        emailForm.classList.add('d-none');
        resetForm.classList.remove('d-none');
        var subtitle = document.getElementById('forgotSubtitle');
        if (subtitle) subtitle.textContent = 'We sent a 6-digit OTP code to your email. Enter the code and your new password below.';
        showMessage('success', 'OTP sent. Please check your email (and spam folder).');
      } catch (err) {
        showMessage('danger', err.message || 'Could not send OTP.');
      } finally {
        setLoading(btn, false);
      }
    });

    resetForm.addEventListener('submit', async function (e) {
      e.preventDefault();
      hideMessage();
      var code = getVal('otpCode');
      var newPassword = getVal('newPassword');
      var confirm = getVal('confirmNewPassword');

      if (!code || !newPassword || !confirm) {
        showMessage('danger', 'Please fill in OTP code and new password.');
        return;
      }
      if (!/^\d{6}$/.test(code)) {
        showMessage('danger', 'OTP code must be 6 digits.');
        return;
      }
      if (newPassword.length < 8) {
        showMessage('danger', 'Password must be at least 8 characters.');
        return;
      }
      if (newPassword !== confirm) {
        showMessage('danger', 'New password and confirmation do not match.');
        return;
      }

      var btn = document.getElementById('resetPasswordBtn');
      setLoading(btn, true, 'Resetting...');
      try {
        var verifyRes = await apiFetch('/auth/otp/verify', {
          method: 'POST',
          body: { email: currentEmail, code: code }
        });
        var resetToken = verifyRes && verifyRes.data && verifyRes.data.reset_token;
        if (!resetToken) throw new Error('Could not verify OTP. Please try again.');

        await apiFetch('/auth/password/reset', {
          method: 'POST',
          body: { reset_token: resetToken, new_password: newPassword }
        });

        showMessage('success', 'Password reset successful! Redirecting to login...');
        resetForm.reset();
        setTimeout(function () { redirect('login.html'); }, 1200);
      } catch (err) {
        showMessage('danger', err.message || 'Password reset failed.');
      } finally {
        setLoading(btn, false);
      }
    });

    var resendBtn = document.getElementById('resendOtpBtn');
    if (resendBtn) {
      resendBtn.addEventListener('click', async function () {
        hideMessage();
        if (!currentEmail) {
          showMessage('danger', 'Please enter your email first.');
          return;
        }
        setLoading(resendBtn, true, 'Resending...');
        try {
          await apiFetch('/auth/otp/send', { method: 'POST', body: { email: currentEmail } });
          showMessage('success', 'A new OTP has been sent to your email.');
        } catch (err) {
          showMessage('danger', err.message || 'Could not resend OTP.');
        } finally {
          setLoading(resendBtn, false);
        }
      });
    }
  }

  // ---------- Admin pages (guard + topbar + logout) ----------
  function initAdminPage() {
    var session = readSession();
    if (!session.token || session.role !== 'clinic_admin') {
      clearSession();
      redirect('login.html');
      return;
    }

    // Topbar clinic name
    var nameEl = document.querySelector('#userDropdown span.small') ||
                 document.querySelector('#userDropdown span');
    if (nameEl && session.clinicName) {
      nameEl.textContent = session.clinicName;
    }

    // Logout: clear session and go to login.
    // Handles the default SB Admin 2 logout modal confirm button (a.btn.btn-primary[href="login.html"])
    // and any element marked with data-admin-logout.
    function doLogout(e) {
      if (e) e.preventDefault();
      clearSession();
      redirect('login.html');
    }

    var logoutConfirm = document.querySelector('#logoutModal .modal-footer a.btn-primary');
    if (logoutConfirm) {
      logoutConfirm.addEventListener('click', doLogout);
    }

    document.querySelectorAll('[data-admin-logout]').forEach(function (el) {
      el.addEventListener('click', doLogout);
    });
  }

  // ---------- Boot ----------
  document.addEventListener('DOMContentLoaded', function () {
    var page = currentPage().toLowerCase();

    if (isAuthPage()) {
      // Already logged in -> go to dashboard
      if (isLoggedIn() && page !== 'forgot-password.html') {
        // Allow forgot-password to stay accessible; but login/register redirect.
        redirect('index.html');
        return;
      }
      if (isLoggedIn() && page === 'forgot-password.html') {
        // keep accessible
      }

      initLogin();
      initRegister();
      initForgotPassword();
      return;
    }

    // Non-auth pages inside webadmin: protect
    initAdminPage();
  });

  // Expose helpers for page-level scripts (dashboard / appointments / services / medical records).
  window.PettieAdminApi = {
    apiFetch: apiFetch,
    clearSession: clearSession,
    readSession: readSession,
    isLoggedIn: isLoggedIn,
    getVal: getVal,
    redirect: redirect,
    API_BASE: API_BASE
  };
})();
