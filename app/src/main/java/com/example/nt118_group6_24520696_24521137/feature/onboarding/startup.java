package com.example.nt118_group6_24520696_24521137.feature.onboarding;

import com.example.nt118_group6_24520696_24521137.R;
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
        SessionManager session = new SessionManager(requireContext());
        boolean signedIn = session.isLoggedIn();
        if (signedIn && !session.isOnboardingCompleted()) {
            session.setOnboardingCompleted();
        }
        if (signedIn || session.isOnboardingCompleted()) {
            // Keep the introduction layout out of the first frame for returning users.
            View entry = new View(requireContext());
            entry.post(() -> {
                if (!isAdded() || getView() != entry) return;
                Navigation.findNavController(entry).navigate(signedIn ? R.id.home : R.id.auth_login,
                        null, new androidx.navigation.NavOptions.Builder()
                                .setPopUpTo(R.id.startup, true).build());
            });
            return entry;
        }
        View view = inflater.inflate(R.layout.fragment_startup, container, false);
        view.setOnClickListener(v ->
                Navigation.findNavController(v).navigate(R.id.action_startup_to_onboarding_one));
        return view;
    }
}
