package com.example.nt118_group6_24520696_24521137;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;
import com.google.android.material.button.MaterialButton;

public class auth_login extends Fragment {

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_auth_login, container, false);

        MaterialButton btnLogin = view.findViewById(R.id.btn_login);
        TextView tvSignup = view.findViewById(R.id.tv_signup);
        TextView tvForgotPassword = view.findViewById(R.id.tv_forgot_password);

        // Bấm Log In -> Chuyển sang màn hình Home
        btnLogin.setOnClickListener(v ->
                Navigation.findNavController(v).navigate(R.id.action_auth_login_to_home)
        );

        // Chưa có tài khoản -> Sang Sign Up
        tvSignup.setOnClickListener(v ->
                Navigation.findNavController(v).navigate(R.id.action_auth_login_to_auth_signup)
        );

        // Quên mật khẩu -> Sang Forgot Password
        tvForgotPassword.setOnClickListener(v ->
                Navigation.findNavController(v).navigate(R.id.action_auth_login_to_auth_forgot_pwd)
        );

        return view;
    }
}