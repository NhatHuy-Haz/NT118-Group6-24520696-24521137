package com.example.nt118_group6_24520696_24521137;

import android.app.DatePickerDialog;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.textfield.TextInputEditText;

import java.util.Calendar;
import java.util.Locale;
import com.example.nt118_group6_24520696_24521137.data.repository.*;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.*;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.Authen.UserDto;
import com.example.nt118_group6_24520696_24521137.data.DateUtils;

public class profile_user_edit extends Fragment {

    private TextView tvGenderMale, tvGenderFemale;
    private String selectedGender = "Male";

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_profile_user_edit, container, false);

        MaterialCardView cardBack = view.findViewById(R.id.card_back);
        MaterialButton btnSave = view.findViewById(R.id.btn_save);
        TextInputEditText etDob = view.findViewById(R.id.et_dob);
        TextInputEditText etEmail = view.findViewById(R.id.et_email);
        TextInputEditText etName = view.findViewById(R.id.et_name);
        TextInputEditText etPhone = view.findViewById(R.id.et_phone);
        View layoutEditUserContent = view.findViewById(R.id.layout_edit_user_content);

        tvGenderMale = view.findViewById(R.id.tv_gender_male);
        tvGenderFemale = view.findViewById(R.id.tv_gender_female);

        UserDto current = new com.example.nt118_group6_24520696_24521137.data.local.SessionManager(requireContext()).getUser();
        if (current != null) {
            etName.setText(current.getFullName());
            etEmail.setText(current.getEmail());
            etEmail.setEnabled(false);
            etPhone.setText(current.getPhoneNumber());
            etDob.setText(DateUtils.api(current.getDateOfBirth()));
            if ("female".equals(current.getGender())) {
                updateGenderSelection(false);
            }
        }

        // --- XỬ LÝ PADDING TỰ ĐỘNG THEO BÀN PHÍM ---
        ViewCompat.setOnApplyWindowInsetsListener(view, (v, insets) -> {
            Insets imeInsets = insets.getInsets(WindowInsetsCompat.Type.ime());
            int imeHeight = imeInsets.bottom; // Chiều cao bàn phím

            if (layoutEditUserContent != null) {
                // Nếu mở bàn phím -> paddingBottom = chiều cao bàn phím + 16dp
                // Nếu đóng bàn phím -> paddingBottom = 24dp (gọn gàng, không bị trống đáy)
                int bottomPadding = imeHeight > 0 ? imeHeight + dpToPx(16) : dpToPx(24);

                layoutEditUserContent.setPadding(
                        layoutEditUserContent.getPaddingLeft(),
                        layoutEditUserContent.getPaddingTop(),
                        layoutEditUserContent.getPaddingRight(),
                        bottomPadding
                );
            }
            return insets;
        });

        // Chuyển đổi giới tính Male/Female
        if (tvGenderMale != null) tvGenderMale.setOnClickListener(v -> updateGenderSelection(true));
        if (tvGenderFemale != null) tvGenderFemale.setOnClickListener(v -> updateGenderSelection(false));

        // Mũi tên Quay về -> Trở lại profile_user
        if (cardBack != null) cardBack.setOnClickListener(v -> Navigation.findNavController(v).popBackStack());

        // Bấm Save -> Cập nhật dữ liệu
        if (btnSave != null) {
            btnSave.setOnClickListener(v -> {
                btnSave.setEnabled(false);
                new ProfileRepository(requireContext()).update(
                        new ProfileUpdate(
                                etName.getText().toString().trim(),
                                etPhone.getText().toString().trim(),
                                selectedGender.toLowerCase(),
                                etDob.getText().toString()
                        ),
                        x -> {
                            btnSave.setEnabled(true);
                            if (x.isSuccess()) {
                                Toast.makeText(requireContext(), "User profile updated successfully!", Toast.LENGTH_SHORT).show();
                                // Đã xóa Navigation.findNavController(v).popBackStack() để giữ nguyên màn hình
                            } else {
                                Toast.makeText(requireContext(), x.getMessage(), Toast.LENGTH_LONG).show();
                            }
                        }
                );
            });
        }

        // DatePicker cho Date of Birth (Tắt bàn phím ảo)
        if (etDob != null) {
            etDob.setShowSoftInputOnFocus(false);
            etDob.setFocusable(false);
            etDob.setClickable(true);
            etDob.setOnClickListener(v -> showDatePicker(etDob));
        }

        return view;
    }

    private int dpToPx(int dp) {
        if (getContext() == null) return dp;
        float density = requireContext().getResources().getDisplayMetrics().density;
        return Math.round((float) dp * density);
    }

    private void updateGenderSelection(boolean isMale) {
        if (getContext() == null) return;
        if (isMale) {
            selectedGender = "Male";
            tvGenderMale.setBackgroundResource(R.drawable.bg_gender_selected);
            tvGenderMale.setTextColor(ContextCompat.getColor(requireContext(), R.color.white));
            tvGenderFemale.setBackground(null);
            tvGenderFemale.setTextColor(ContextCompat.getColor(requireContext(), R.color.txt_secondary));
        } else {
            selectedGender = "Female";
            tvGenderMale.setBackground(null);
            tvGenderMale.setTextColor(ContextCompat.getColor(requireContext(), R.color.txt_secondary));
            tvGenderFemale.setBackgroundResource(R.drawable.bg_gender_selected);
            tvGenderFemale.setTextColor(ContextCompat.getColor(requireContext(), R.color.white));
        }
    }

    private void showDatePicker(TextInputEditText etTarget) {
        Calendar calendar = Calendar.getInstance();
        new DatePickerDialog(requireContext(), (view, year, month, dayOfMonth) -> {
            String date = String.format(Locale.US, "%04d-%02d-%02d", year, month + 1, dayOfMonth);
            etTarget.setText(date);
        }, calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH), calendar.get(Calendar.DAY_OF_MONTH)).show();
    }
}