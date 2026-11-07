package com.example.nt118_group6_24520696_24521137;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;

import com.example.nt118_group6_24520696_24521137.data.local.SessionManager;

public class startup extends Fragment {

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_startup, container, false);

        SessionManager sessionManager = new SessionManager(requireContext());
        if (sessionManager.isLoggedIn()) {
            view.post(() -> {
                if (isAdded()) {
                    Navigation.findNavController(view).navigate(R.id.home);
                }
            });
        } else {
            // Bấm bất kỳ đâu trên màn hình Startup -> Chuyển sang Onboarding One
            view.setOnClickListener(v ->
                    Navigation.findNavController(v).navigate(R.id.action_startup_to_onboarding_one)
            );
        }

        return view;
    }
}
