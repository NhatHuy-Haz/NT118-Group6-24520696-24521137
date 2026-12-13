package com.example.nt118_group6_24520696_24521137.feature.profile;

import com.example.nt118_group6_24520696_24521137.R;
import com.example.nt118_group6_24520696_24521137.feature.auth.AuthViewModel;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.Navigation;

import com.example.nt118_group6_24520696_24521137.data.ImageUtils;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.Authen.UserDto;
import com.example.nt118_group6_24520696_24521137.data.repository.ProfileRepository;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;

public class profile_user extends Fragment {

    private AuthViewModel authViewModel;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_profile_user, container, false);

        authViewModel = new ViewModelProvider(this).get(AuthViewModel.class);
        ImageView avatar = view.findViewById(R.id.img_avatar_user);
        TextView name = view.findViewById(R.id.tv_user_name);

        // Lấy thông tin user đã lưu trong Session (Cache)
        UserDto cached = authViewModel.getCurrentUser();
        if (cached != null) {
            bindUser(name, avatar, cached);
            showReminder(view, cached);
        }

        // Lấy thông tin user mới nhất từ Server qua API
        new ProfileRepository(requireContext()).get(x -> {
            if (x.isSuccess() && x.getData() != null) {
                UserDto u = x.getData();
                bindUser(name, avatar, u);
                showReminder(view, u);
            }
        });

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
                Toast.makeText(requireContext(), "Logout successfully", Toast.LENGTH_SHORT).show();
                Navigation.findNavController(v).navigate(R.id.action_profile_user_to_auth_login);
            });
        }

        // 3. Chọn thẻ "My Pets" -> profile_pet
        if (cardMyPets != null) {
            cardMyPets.setOnClickListener(v ->
                    Navigation.findNavController(v).navigate(R.id.action_profile_user_to_profile_pet)
            );
        }

        // 4. Chọn "Help & Support" -> mở trang privacy bên ngoài
        MaterialCardView cardHelpSupport = view.findViewById(R.id.card_menu_item_3);
        if (cardHelpSupport != null) {
            cardHelpSupport.setOnClickListener(v -> {
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW,
                            Uri.parse("https://thnhngaan.github.io/pettie-legal/privacy.html")));
                } catch (ActivityNotFoundException e) {
                    Toast.makeText(requireContext(), "No browser app found", Toast.LENGTH_SHORT).show();
                }
            });
        }

        return view;
    }

    private void bindUser(TextView name, ImageView avatar, UserDto u) {
        if (u == null) return;
        if (name != null) {
            String fullName = u.getFullName();
            name.setText(fullName != null && !fullName.trim().isEmpty() ? fullName : "Pet Owner");
        }
        if (avatar != null && isAdded()) {
            ImageUtils.loadAvatar(this, avatar, u.getAvatarUrl());
        }
    }

    private void showReminder(View root, UserDto u) {
        String p = u.getAuthProvider();

        boolean social = "google".equalsIgnoreCase(p) || "facebook".equalsIgnoreCase(p);

        boolean incomplete = u.getPhoneNumber() == null
                || u.getPhoneNumber().trim().isEmpty()
                || u.getGender() == null
                || u.getDateOfBirth() == null;

        ViewGroup content = root.findViewById(R.id.layout_profile_card_content);

        if (content == null) return;

        // Chỉ hiển thị reminder cho tài khoản social chưa hoàn thiện profile
        if (social && incomplete) {
            // Tránh thêm thông báo nhiều lần
            if (content.findViewWithTag("profile_reminder") != null) {
                return;
            }

            TextView t = new TextView(requireContext());
            t.setTag("profile_reminder");
            t.setText("Please complete your profile");
            t.setTextColor(requireContext().getResources().getColor(R.color.brand_primary));
            t.setGravity(Gravity.CENTER);
            t.setTextAlignment(View.TEXT_ALIGNMENT_CENTER);
            t.setPadding(0, 12, 0, 4);
            content.addView(t, Math.min(1, content.getChildCount()));
        }
    }
}
