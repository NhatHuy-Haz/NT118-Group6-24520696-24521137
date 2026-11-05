package com.example.nt118_group6_24520696_24521137;

import android.os.Bundle;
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
import com.google.android.material.card.MaterialCardView;

public class profile_user extends Fragment {

    private AuthViewModel authViewModel;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_profile_user, container, false);

        authViewModel = new ViewModelProvider(this).get(AuthViewModel.class);

        MaterialButton btnEditProfile = view.findViewById(R.id.btn_edit_profile);
        MaterialButton btnLogout = view.findViewById(R.id.btn_logout);
        MaterialCardView cardMyPets = view.findViewById(R.id.card_menu_item_1);

        // 1. Chọn "Edit your profile" -> profile_user_edit
        if (btnEditProfile != null) {
            btnEditProfile.setOnClickListener(v ->
                    Navigation.findNavController(v).navigate(R.id.action_profile_user_to_profile_user_edit)
            );
        }

        // 2. Chọn "Logout" -> Gọi logout() qua ViewModel, xóa Session và chuyển về auth_login
        if (btnLogout != null) {
            btnLogout.setOnClickListener(v -> {
                btnLogout.setEnabled(false);
                authViewModel.logout();
                Toast.makeText(requireContext(), "Đã đăng xuất", Toast.LENGTH_SHORT).show();
                Navigation.findNavController(v).navigate(R.id.action_profile_user_to_auth_login);
            });
        }

        // 3. Chọn thẻ "My Pets" -> profile_pet
        if (cardMyPets != null) {
            cardMyPets.setOnClickListener(v ->
                    Navigation.findNavController(v).navigate(R.id.action_profile_user_to_profile_pet)
            );
        }

        return view;
    }
}
