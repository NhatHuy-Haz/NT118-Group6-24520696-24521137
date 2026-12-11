package com.example.nt118_group6_24520696_24521137.feature.auth;

import com.example.nt118_group6_24520696_24521137.R;
import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.Log;
import android.util.Patterns;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.Navigation;

import com.google.android.gms.auth.api.signin.GoogleSignIn;
import com.google.android.gms.auth.api.signin.GoogleSignInAccount;
import com.google.android.gms.auth.api.signin.GoogleSignInClient;
import com.google.android.gms.auth.api.signin.GoogleSignInOptions;
import com.google.android.gms.auth.api.signin.GoogleSignInStatusCodes;
import com.google.android.gms.common.api.ApiException;
import com.google.android.gms.tasks.Task;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.auth.AuthCredential;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.GoogleAuthProvider;
import com.google.firebase.auth.OAuthProvider;

import com.example.nt118_group6_24520696_24521137.data.repository.Resource;
import com.facebook.CallbackManager;
import com.facebook.FacebookCallback;
import com.facebook.FacebookException;
import com.facebook.login.LoginManager;
import com.facebook.login.LoginResult;
import com.google.firebase.auth.FacebookAuthProvider;
import java.util.Arrays;

public class auth_login extends Fragment {

    private static final String TAG = "AuthLogin";
    private static final String GOOGLE_WEB_CLIENT_ID =
            "1053287089502-qqv8rhbkedlhbooqj3f3uoc5r76uh4dd.apps.googleusercontent.com";
    private CallbackManager callbackManager;
    private AuthViewModel authViewModel;
    private GoogleSignInClient googleSignInClient;
    private ActivityResultLauncher<Intent> googleSignInLauncher;

    private TextInputLayout tilEmail, tilPassword;
    private TextInputEditText etEmail, etPassword;
    private MaterialButton btnLogin, btnGoogle, btnFacebook;
    private TextView tvForgotPassword, tvSignup;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // Khởi tạo Google Sign In Client
        GoogleSignInOptions gso = new GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
                .requestIdToken(GOOGLE_WEB_CLIENT_ID)
                .requestEmail()
                .build();
        googleSignInClient = GoogleSignIn.getClient(requireActivity(), gso);

        // Đăng ký Activity Result Launcher cho Google Sign In
        googleSignInLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                result -> {
                    Log.d(TAG, "Google Sign In result code: " + result.getResultCode());
                    Intent data = result.getData();
                    if (data == null) {
                        setLoadingState(false);
                        Log.w(TAG, "Google Sign In returned no data, resultCode=" + result.getResultCode());
                        return;
                    }
                    Task<GoogleSignInAccount> task = GoogleSignIn.getSignedInAccountFromIntent(data);
                    try {
                        GoogleSignInAccount account = task.getResult(ApiException.class);
                        if (account != null && account.getIdToken() != null) {
                            firebaseAuthWithGoogle(account.getIdToken());
                        } else {
                            setLoadingState(false);
                            Toast.makeText(requireContext(), "Unable to retrieve information from Google", Toast.LENGTH_SHORT).show();
                        }
                    } catch (ApiException e) {
                        setLoadingState(false);
                        int statusCode = e.getStatusCode();
                        Log.e(TAG, "Google Sign In failed. Code: " + statusCode
                                + " (" + GoogleSignInStatusCodes.getStatusCodeString(statusCode) + ")", e);
                        Toast.makeText(requireContext(), "Google Sign In failed, code " + statusCode, Toast.LENGTH_LONG).show();
                    }
                }
        );

        callbackManager = CallbackManager.Factory.create();
        LoginManager.getInstance().registerCallback(callbackManager, new FacebookCallback<LoginResult>() {
            @Override
            public void onSuccess(LoginResult loginResult) {
                firebaseAuthWithFacebook(loginResult.getAccessToken().getToken());
            }

            @Override
            public void onCancel() {
                setLoadingState(false);
            }

            @Override
            public void onError(@NonNull FacebookException error) {
                setLoadingState(false);
                Toast.makeText(requireContext(), "Facebook login failed: " + error.getMessage(), Toast.LENGTH_LONG).show();
            }
        });
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_auth_login, container, false);

        authViewModel = new ViewModelProvider(this).get(AuthViewModel.class);

        // Ánh xạ View
        tilEmail = view.findViewById(R.id.til_email);
        etEmail = view.findViewById(R.id.et_email);
        tilPassword = view.findViewById(R.id.til_password);
        etPassword = view.findViewById(R.id.et_password);
        btnLogin = view.findViewById(R.id.btn_login);
        btnGoogle = view.findViewById(R.id.btn_google);
        btnFacebook = view.findViewById(R.id.btn_facebook);
        tvForgotPassword = view.findViewById(R.id.tv_forgot_password);
        tvSignup = view.findViewById(R.id.tv_signup);

        setupObservers(view);
        setupListeners(view);

        return view;
    }

    private void setupListeners(View view) {
        // Đăng nhập Email/Password
        btnLogin.setOnClickListener(v -> performEmailLogin());

        // Đăng nhập Google
        btnGoogle.setOnClickListener(v -> {
            setLoadingState(true);
            Log.d(TAG, "Starting Google Sign In flow...");
            googleSignInClient.signOut().addOnCompleteListener(task -> {
                Intent signInIntent = googleSignInClient.getSignInIntent();
                googleSignInLauncher.launch(signInIntent);
            });
        });

        // Đăng nhập Facebook
        btnFacebook.setOnClickListener(v -> performFacebookLogin());

        // Quên mật khẩu
        tvForgotPassword.setOnClickListener(v ->
                Navigation.findNavController(v).navigate(R.id.action_auth_login_to_auth_forgot_pwd)
        );

        // Chưa có tài khoản -> Sang Sign Up
        tvSignup.setOnClickListener(v ->
                Navigation.findNavController(v).navigate(R.id.action_auth_login_to_auth_signup)
        );
    }

    private void setupObservers(View view) {
        // Observer cho Email Login
        authViewModel.getLoginState().observe(getViewLifecycleOwner(), resource -> {
            if (resource == null) return;

            if (resource.isLoading()) {
                setLoadingState(true);
            } else if (resource.isSuccess()) {
                setLoadingState(false);
                Toast.makeText(requireContext(), resource.getMessage(), Toast.LENGTH_SHORT).show();
                authViewModel.resetLoginState();
                Navigation.findNavController(view).navigate(R.id.action_auth_login_to_home);
            } else if (resource.isError()) {
                setLoadingState(false);
                Toast.makeText(requireContext(), resource.getMessage(), Toast.LENGTH_LONG).show();
            }
        });

        // Observer cho Firebase Login (Google / Facebook)
        authViewModel.getFirebaseLoginState().observe(getViewLifecycleOwner(), resource -> {
            if (resource == null) return;

            if (resource.isLoading()) {
                setLoadingState(true);
            } else if (resource.isSuccess()) {
                setLoadingState(false);
                Toast.makeText(requireContext(), resource.getMessage(), Toast.LENGTH_SHORT).show();
                authViewModel.resetFirebaseLoginState();
                Navigation.findNavController(view).navigate(R.id.action_auth_login_to_home);
            } else if (resource.isError()) {
                setLoadingState(false);
                Toast.makeText(requireContext(), resource.getMessage(), Toast.LENGTH_LONG).show();
            }
        });
    }

    private void performEmailLogin() {
        tilEmail.setError(null);
        tilPassword.setError(null);

        String email = etEmail.getText() != null ? etEmail.getText().toString().trim() : "";
        String password = etPassword.getText() != null ? etPassword.getText().toString().trim() : "";

        if (TextUtils.isEmpty(email)) {
            tilEmail.setError("Please enter your email");
            etEmail.requestFocus();
            return;
        }

        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            tilEmail.setError("Email is not valid");
            etEmail.requestFocus();
            return;
        }

        if (TextUtils.isEmpty(password)) {
            tilPassword.setError("Please enter your password");
            etPassword.requestFocus();
            return;
        }

        authViewModel.login(email, password);
    }

    private void firebaseAuthWithGoogle(String googleIdToken) {
        setLoadingState(true);
        Log.d(TAG, "firebaseAuthWithGoogle: authenticating credential with Firebase...");
        AuthCredential credential = GoogleAuthProvider.getCredential(googleIdToken, null);
        FirebaseAuth.getInstance().signInWithCredential(credential)
                .addOnSuccessListener(authResult -> {
                    if (authResult.getUser() != null) {
                        Log.d(TAG, "Firebase Auth success for user UID: " + authResult.getUser().getUid());
                        authResult.getUser().getIdToken(false)
                                .addOnSuccessListener(getTokenResult -> {
                                    String idToken = getTokenResult.getToken();
                                    Log.d(TAG, "Firebase ID Token retrieved successfully. Submitting to backend...");
                                    authViewModel.loginWithFirebase(idToken);
                                })
                                .addOnFailureListener(e -> {
                                    setLoadingState(false);
                                    Log.e(TAG, "Lấy token Firebase thất bại", e);
                                    Toast.makeText(requireContext(), "Lấy token Firebase thất bại: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                                });
                    } else {
                        setLoadingState(false);
                        Log.e(TAG, "FirebaseUser is null after successful credential sign-in");
                        Toast.makeText(requireContext(), "Người dùng Firebase không hợp lệ", Toast.LENGTH_SHORT).show();
                    }
                })
                .addOnFailureListener(e -> {
                    setLoadingState(false);
                    Log.e(TAG, "Xác thực Firebase với Google thất bại", e);
                    Toast.makeText(requireContext(), "Xác thực Firebase với Google thất bại: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
    }

    private void performFacebookLogin() {
        setLoadingState(true);
        LoginManager.getInstance().logIn(requireActivity(), callbackManager,
                Arrays.asList("email", "public_profile"));
    }

    private void firebaseAuthWithFacebook(String facebookAccessToken) {
        AuthCredential credential = FacebookAuthProvider.getCredential(facebookAccessToken);
        FirebaseAuth.getInstance().signInWithCredential(credential)
                .addOnSuccessListener(authResult -> {
                    if (authResult.getUser() != null) {
                        authResult.getUser().getIdToken(false)
                                .addOnSuccessListener(r -> authViewModel.loginWithFirebase(r.getToken()))
                                .addOnFailureListener(e -> {
                                    setLoadingState(false);
                                    Toast.makeText(requireContext(), "Lấy token Firebase thất bại: " + e.getMessage(), Toast.LENGTH_LONG).show();
                                });
                    } else {
                        setLoadingState(false);
                        Toast.makeText(requireContext(), "Người dùng Firebase không hợp lệ", Toast.LENGTH_SHORT).show();
                    }
                })
                .addOnFailureListener(e -> {
                    setLoadingState(false);
                    Toast.makeText(requireContext(), "Xác thực Firebase với Facebook thất bại: " + e.getMessage(), Toast.LENGTH_LONG).show();
                });
    }

    private void setLoadingState(boolean isLoading) {
        if (btnLogin != null) {
            btnLogin.setEnabled(!isLoading);
            btnLogin.setText(isLoading ? "Logging..." : getString(R.string.login));
        }
        if (btnGoogle != null) btnGoogle.setEnabled(!isLoading);
        if (btnFacebook != null) btnFacebook.setEnabled(!isLoading);
        if (etEmail != null) etEmail.setEnabled(!isLoading);
        if (etPassword != null) etPassword.setEnabled(!isLoading);
        if (tvForgotPassword != null) tvForgotPassword.setEnabled(!isLoading);
        if (tvSignup != null) tvSignup.setEnabled(!isLoading);
    }
}