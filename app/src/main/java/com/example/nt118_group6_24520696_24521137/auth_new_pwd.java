package com.example.nt118_group6_24520696_24521137;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;
import com.google.android.material.button.MaterialButton;

public class auth_new_pwd extends Fragment {

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_auth_new_pwd, container, false);

        MaterialButton btnResetPassword = view.findViewById(R.id.btn_reset_password);
        MaterialButton btnBack = view.findViewById(R.id.btn_back);

        // Reset Password -> Quay về trang Login (Clear backstack của luồng quên MK)
        btnResetPassword.setOnClickListener(v ->
                Navigation.findNavController(v).navigate(R.id.action_auth_new_pwd_to_auth_login)
        );

        // Mũi tên Back -> Quay về OTP Verification
        btnBack.setOnClickListener(v -> Navigation.findNavController(v).popBackStack());

        return view;
    }
}