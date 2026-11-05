package com.example.nt118_group6_24520696_24521137;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;

import com.example.nt118_group6_24520696_24521137.R;
import com.google.android.material.button.MaterialButton;

public class auth_forgot_pwd extends Fragment {

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_auth_forgot_pwd, container, false);

        MaterialButton btnSendOtp = view.findViewById(R.id.btn_send_otp);
        MaterialButton btnBack = view.findViewById(R.id.btn_back);

        // Send OTP -> Sang OTP Verification
        btnSendOtp.setOnClickListener(v ->
                Navigation.findNavController(v).navigate(R.id.action_auth_forgot_pwd_to_auth_otp)
        );

        // Mũi tên Back -> Quay về Login
        btnBack.setOnClickListener(v -> Navigation.findNavController(v).popBackStack());

        return view;
    }
}