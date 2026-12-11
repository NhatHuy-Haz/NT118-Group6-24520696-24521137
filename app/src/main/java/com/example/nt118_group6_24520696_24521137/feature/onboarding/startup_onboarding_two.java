package com.example.nt118_group6_24520696_24521137.feature.onboarding;

import com.example.nt118_group6_24520696_24521137.R;
import com.example.nt118_group6_24520696_24521137.data.local.SessionManager;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;
import com.google.android.material.button.MaterialButton;

public class startup_onboarding_two extends Fragment {

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_startup_onboarding_two, container, false);

        MaterialButton btnNext = view.findViewById(R.id.btn_next);
        MaterialButton btnSkip = view.findViewById(R.id.btn_skip);

        // Bấm Next -> Chuyển sang Onboarding Three
        if (btnNext != null) {
            btnNext.setOnClickListener(v ->
                    Navigation.findNavController(v).navigate(R.id.action_onboarding_two_to_three)
            );
        }

        // Bấm Skip -> Chuyển thẳng sang Login
        if (btnSkip != null) {
            btnSkip.setOnClickListener(v -> {
                new SessionManager(requireContext()).setOnboardingCompleted();
                Navigation.findNavController(v).navigate(R.id.action_onboarding_two_to_login);
            });
        }

        return view;
    }
}