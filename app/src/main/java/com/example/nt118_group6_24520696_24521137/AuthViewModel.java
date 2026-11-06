package com.example.nt118_group6_24520696_24521137;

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

public class AuthViewModel extends AndroidViewModel {

    private final AuthRepository authRepository;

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
        if (sendOtpState.getValue() != null && sendOtpState.getValue().isLoading()) {
            return;
        }
        sendOtpState.setValue(Resource.loading());
        authRepository.sendOtp(email, result -> {
            sendOtpState.postValue(result);
            if (result.isSuccess() && result.getData() != null) {
                int expiresIn = result.getData().getOtpExpiresIn() > 0 ? result.getData().getOtpExpiresIn() : 300;
                int resendAfter = result.getData().getResendAfter() > 0 ? result.getData().getResendAfter() : 60;
                startOtpTimers(expiresIn, resendAfter);
            }
        });
    }

    public void verifyOtp(String email, String code) {
        if (verifyOtpState.getValue() != null && verifyOtpState.getValue().isLoading()) {
            return;
        }
        verifyOtpState.setValue(Resource.loading());
        authRepository.verifyOtp(email, code, verifyOtpState::postValue);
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

    public void startOtpTimers(int expiresInSeconds, int resendAfterSec) {
        stopOtpTimers();

        otpExpiresInSeconds.postValue(expiresInSeconds);
        resendAfterSeconds.postValue(resendAfterSec);
        isResendEnabled.postValue(resendAfterSec <= 0);

        otpTimer = new CountDownTimer(expiresInSeconds * 1000L, 1000L) {
            @Override
            public void onTick(long millisUntilFinished) {
                otpExpiresInSeconds.postValue((int) (millisUntilFinished / 1000));
            }

            @Override
            public void onFinish() {
                otpExpiresInSeconds.postValue(0);
            }
        }.start();

        if (resendAfterSec > 0) {
            resendTimer = new CountDownTimer(resendAfterSec * 1000L, 1000L) {
                @Override
                public void onTick(long millisUntilFinished) {
                    resendAfterSeconds.postValue((int) (millisUntilFinished / 1000));
                }

                @Override
                public void onFinish() {
                    resendAfterSeconds.postValue(0);
                    isResendEnabled.postValue(true);
                }
            }.start();
        } else {
            isResendEnabled.postValue(true);
        }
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