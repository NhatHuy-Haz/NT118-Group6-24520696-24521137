package com.example.nt118_group6_24520696_24521137.feature.auth;

import com.example.nt118_group6_24520696_24521137.R;
import android.app.Application;
import android.os.CountDownTimer;
import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.example.nt118_group6_24520696_24521137.data.remote.dto.Authen.AuthResponse;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.Authen.SendOtpResponse;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.Authen.UserDto;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.Authen.VerifyOtpResponse;
import com.example.nt118_group6_24520696_24521137.data.repository.AuthRepository;
import com.example.nt118_group6_24520696_24521137.data.repository.Resource;
import com.example.nt118_group6_24520696_24521137.data.local.OtpSessionStore;

public class AuthViewModel extends AndroidViewModel {

    private final AuthRepository authRepository;
    private final OtpSessionStore otpSessionStore;

    private final MutableLiveData<Resource<AuthResponse>> registerState = new MutableLiveData<>(Resource.idle());
    private final MutableLiveData<Resource<AuthResponse>> loginState = new MutableLiveData<>(Resource.idle());
    private final MutableLiveData<Resource<AuthResponse>> firebaseLoginState = new MutableLiveData<>(Resource.idle());
    private final MutableLiveData<Resource<SendOtpResponse>> sendOtpState = new MutableLiveData<>(Resource.idle());
    private final MutableLiveData<Resource<VerifyOtpResponse>> verifyOtpState = new MutableLiveData<>(Resource.idle());
    private final MutableLiveData<Resource<Void>> resetPasswordState = new MutableLiveData<>(Resource.idle());
    private final MutableLiveData<Resource<Void>> logoutState = new MutableLiveData<>(Resource.idle());

    private final MutableLiveData<Integer> otpExpiresInSeconds = new MutableLiveData<>(0);
    private final MutableLiveData<Integer> resendAfterSeconds = new MutableLiveData<>(0);
    private final MutableLiveData<Boolean> isResendEnabled = new MutableLiveData<>(false);

    private CountDownTimer otpTimer;
    private CountDownTimer resendTimer;

    public AuthViewModel(@NonNull Application application) {
        super(application);
        this.authRepository = AuthRepository.getInstance(application);
        this.otpSessionStore = new OtpSessionStore(application);
    }

    public LiveData<Resource<AuthResponse>> getRegisterState() {
        return registerState;
    }

    public LiveData<Resource<AuthResponse>> getLoginState() {
        return loginState;
    }

    public LiveData<Resource<AuthResponse>> getFirebaseLoginState() {
        return firebaseLoginState;
    }

    public LiveData<Resource<SendOtpResponse>> getSendOtpState() {
        return sendOtpState;
    }

    public LiveData<Resource<VerifyOtpResponse>> getVerifyOtpState() {
        return verifyOtpState;
    }

    public LiveData<Resource<Void>> getResetPasswordState() {
        return resetPasswordState;
    }

    public LiveData<Resource<Void>> getLogoutState() {
        return logoutState;
    }

    public LiveData<Integer> getOtpExpiresInSeconds() {
        return otpExpiresInSeconds;
    }

    public LiveData<Integer> getResendAfterSeconds() {
        return resendAfterSeconds;
    }

    public LiveData<Boolean> getIsResendEnabled() {
        return isResendEnabled;
    }

    public boolean isLoggedIn() {
        return authRepository.isLoggedIn();
    }

    public UserDto getCurrentUser() {
        return authRepository.getCurrentUser();
    }

    // Phương thức register mới hỗ trợ phoneNumber
    public void register(String fullName, String email, String phoneNumber, String password, String dateOfBirth, String gender) {
        if (registerState.getValue() != null && registerState.getValue().isLoading()) {
            return;
        }
        registerState.setValue(Resource.loading());
        authRepository.register(fullName, email, phoneNumber, password, dateOfBirth, gender, registerState::postValue);
    }

    // Phương thức register cũ để duy trì tương thích (overload)
    public void register(String fullName, String email, String password, String dateOfBirth, String gender) {
        register(fullName, email, null, password, dateOfBirth, gender);
    }

    public void login(String email, String password) {
        if (loginState.getValue() != null && loginState.getValue().isLoading()) {
            return;
        }
        loginState.setValue(Resource.loading());
        authRepository.login(email, password, loginState::postValue);
    }

    public void loginWithFirebase(String idToken) {
        if (firebaseLoginState.getValue() != null && firebaseLoginState.getValue().isLoading()) {
            return;
        }
        firebaseLoginState.setValue(Resource.loading());
        authRepository.loginWithFirebase(idToken, firebaseLoginState::postValue);
    }

    public void sendOtp(String email) {
        if (verifyOtpState.getValue() != null && verifyOtpState.getValue().isLoading()) return;
        if (sendOtpState.getValue() != null && sendOtpState.getValue().isLoading()) {
            return;
        }
        sendOtpState.setValue(Resource.loading());
        authRepository.sendOtp(email, result -> {
            if (result.isSuccess()) {
                if (!otpSessionStore.save(result.getData())) {
                    sendOtpState.setValue(Resource.error(getApplication().getString(R.string.otp_response_invalid), "OTP_RESPONSE_INVALID"));
                    return;
                }
                restoreOtpTimers(result.getData().getEmail());
            }
            sendOtpState.setValue(result);
        });
    }

    public void verifyOtp(String email, String code) {
        if (sendOtpState.getValue() != null && sendOtpState.getValue().isLoading()) return;
        if (verifyOtpState.getValue() != null && verifyOtpState.getValue().isLoading()) {
            return;
        }
        verifyOtpState.setValue(Resource.loading());
        authRepository.verifyOtp(email, code, result -> {
            if (result.isSuccess()) {
                otpSessionStore.clear(email);
                stopOtpTimers();
            }
            verifyOtpState.setValue(result);
        });
    }

    public void resetPassword(String resetToken, String newPassword) {
        if (resetPasswordState.getValue() != null && resetPasswordState.getValue().isLoading()) {
            return;
        }
        resetPasswordState.setValue(Resource.loading());
        authRepository.resetPassword(resetToken, newPassword, resetPasswordState::postValue);
    }

    public void logout() {
        if (logoutState.getValue() != null && logoutState.getValue().isLoading()) {
            return;
        }
        logoutState.setValue(Resource.loading());
        authRepository.logout(logoutState::postValue);
    }

    public void restoreOtpTimers(String email) {
        stopOtpTimers();
        long expiresAt = otpSessionStore.getExpiresAt(email);
        long resendAt = otpSessionStore.getResendAt(email);
        otpExpiresInSeconds.setValue(remainingSeconds(expiresAt));
        resendAfterSeconds.setValue(remainingSeconds(resendAt));
        isResendEnabled.setValue(remainingSeconds(resendAt) == 0);
        long validity = Math.max(0, expiresAt - System.currentTimeMillis());
        if (validity > 0) {
            otpTimer = new CountDownTimer(validity, 1000L) {
                @Override public void onTick(long remaining) {
                    otpExpiresInSeconds.setValue(remainingSeconds(expiresAt));
                }
                @Override public void onFinish() { otpExpiresInSeconds.setValue(0); }
            }.start();
        }
        long cooldown = Math.max(0, resendAt - System.currentTimeMillis());
        if (cooldown > 0) {
            resendTimer = new CountDownTimer(cooldown, 1000L) {
                @Override public void onTick(long remaining) {
                    resendAfterSeconds.setValue(remainingSeconds(resendAt));
                }
                @Override public void onFinish() {
                    resendAfterSeconds.setValue(0);
                    isResendEnabled.setValue(true);
                }
            }.start();
        }
    }

    private int remainingSeconds(long deadline) {
        return (int) Math.max(0, Math.min(120, (deadline - System.currentTimeMillis() + 999) / 1000));
    }

    public void stopOtpTimers() {
        if (otpTimer != null) {
            otpTimer.cancel();
            otpTimer = null;
        }
        if (resendTimer != null) {
            resendTimer.cancel();
            resendTimer = null;
        }
    }

    public void resetRegisterState() {
        registerState.setValue(Resource.idle());
    }

    public void resetLoginState() {
        loginState.setValue(Resource.idle());
    }

    public void resetFirebaseLoginState() {
        firebaseLoginState.setValue(Resource.idle());
    }

    public void resetSendOtpState() {
        sendOtpState.setValue(Resource.idle());
    }

    public void resetVerifyOtpState() {
        verifyOtpState.setValue(Resource.idle());
    }

    public void resetResetPasswordState() {
        resetPasswordState.setValue(Resource.idle());
    }

    public void resetLogoutState() {
        logoutState.setValue(Resource.idle());
    }

    @Override
    protected void onCleared() {
        super.onCleared();
        stopOtpTimers();
    }
}