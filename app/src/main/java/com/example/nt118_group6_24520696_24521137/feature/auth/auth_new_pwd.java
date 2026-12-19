package com.example.nt118_group6_24520696_24521137.feature.auth;

import com.example.nt118_group6_24520696_24521137.R;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.Navigation;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

public class auth_new_pwd extends Fragment {

    private AuthViewModel authViewModel;

    private TextInputLayout tilNewPassword, tilConfirmNewPassword;
    private TextInputEditText etNewPassword, etConfirmNewPassword;
    private MaterialButton btnResetPassword, btnBack;

    private String resetToken = "";

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_auth_new_pwd, container, false);

        authViewModel = new ViewModelProvider(this).get(AuthViewModel.class);

        if (getArguments() != null) {
            resetToken = getArguments().getString("reset_token", "");
        }

        tilNewPassword = view.findViewById(R.id.til_new_password);
        etNewPassword = view.findViewById(R.id.et_new_password);
        tilConfirmNewPassword = view.findViewById(R.id.til_confirm_new_password);
        etConfirmNewPassword = view.findViewById(R.id.et_confirm_new_password);
        btnResetPassword = view.findViewById(R.id.btn_reset_password);
        btnBack = view.findViewById(R.id.btn_back);

        btnResetPassword.setOnClickListener(v -> performResetPassword(view));
        btnBack.setOnClickListener(v -> Navigation.findNavController(v).popBackStack());

        setupObservers(view);

        return view;
    }

    private void setupObservers(View view) {
        authViewModel.getResetPasswordState().observe(getViewLifecycleOwner(), resource -> {
            if (resource == null) return;

            if (resource.isLoading()) {
                setLoadingState(true);
            } else if (resource.isSuccess()) {
                setLoadingState(false);
                Toast.makeText(requireContext(), resource.getMessage(), Toast.LENGTH_SHORT).show();
                authViewModel.resetResetPasswordState();
                Navigation.findNavController(view).navigate(R.id.action_auth_new_pwd_to_auth_login);
            } else if (resource.isError()) {
                setLoadingState(false);
                Toast.makeText(requireContext(), resource.getMessage(), Toast.LENGTH_LONG).show();
            }
        });
    }

    private void performResetPassword(View view) {
        if (tilNewPassword != null) tilNewPassword.setError(null);
        if (tilConfirmNewPassword != null) tilConfirmNewPassword.setError(null);

        if (TextUtils.isEmpty(resetToken)) {
            Toast.makeText(requireContext(), "Error: Reset token is empty", Toast.LENGTH_LONG).show();
            Navigation.findNavController(view).navigate(R.id.action_auth_new_pwd_to_auth_login);
            return;
        }

        String newPassword = etNewPassword != null && etNewPassword.getText() != null
                ? etNewPassword.getText().toString() : "";
        String confirmPassword = etConfirmNewPassword != null && etConfirmNewPassword.getText() != null
                ? etConfirmNewPassword.getText().toString() : "";

        if (TextUtils.isEmpty(newPassword)) {
            if (tilNewPassword != null) tilNewPassword.setError("Please enter new password");
            if (etNewPassword != null) etNewPassword.requestFocus();
            return;
        }

        if (newPassword.length() < 8) {
            if (tilNewPassword != null) tilNewPassword.setError("The character must be at least 8 characters long");
            if (etNewPassword != null) etNewPassword.requestFocus();
            return;
        }

        if (!newPassword.equals(confirmPassword)) {
            if (tilConfirmNewPassword != null) tilConfirmNewPassword.setError("The confirmation password does not match");
            if (etConfirmNewPassword != null) etConfirmNewPassword.requestFocus();
            return;
        }

        authViewModel.resetPassword(resetToken, newPassword);
    }

    private void setLoadingState(boolean isLoading) {
        if (btnResetPassword != null) {
            btnResetPassword.setEnabled(!isLoading);
            btnResetPassword.setText(isLoading ? "Updating..." : "Reset Password");
        }
        if (etNewPassword != null) etNewPassword.setEnabled(!isLoading);
        if (etConfirmNewPassword != null) etConfirmNewPassword.setEnabled(!isLoading);
        if (btnBack != null) btnBack.setEnabled(!isLoading);
    }
}
