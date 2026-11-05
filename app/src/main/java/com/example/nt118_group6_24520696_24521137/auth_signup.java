package com.example.nt118_group6_24520696_24521137;

import android.app.DatePickerDialog;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;

import java.util.Calendar;
import java.util.Locale;

public class auth_signup extends Fragment {

    private TextView tvGenderMale, tvGenderFemale;
    private String selectedGender = "Male";
    private TextInputEditText etDob;
    private View layoutSignupContent;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_auth_signup, container, false);

        layoutSignupContent = view.findViewById(R.id.layout_signup_content);

        MaterialButton btnCreateAccount = view.findViewById(R.id.btn_create_account);
        TextView tvLogin = view.findViewById(R.id.tv_login);
        MaterialButton btnBack = view.findViewById(R.id.btn_back);

        tvGenderMale = view.findViewById(R.id.tv_gender_male);
        tvGenderFemale = view.findViewById(R.id.tv_gender_female);
        etDob = view.findViewById(R.id.et_dob);

        // XỬ LÝ PADDING TỰ ĐỘNG DYNAMIC
        ViewCompat.setOnApplyWindowInsetsListener(view, (v, insets) -> {
            Insets imeInsets = insets.getInsets(WindowInsetsCompat.Type.ime());
            int imeHeight = imeInsets.bottom; // Chiều cao bàn phím

            if (layoutSignupContent != null) {
                // Bàn phím mở -> paddingBottom = imeHeight + 16dp
                // Bàn phím đóng -> paddingBottom = 24dp (mặc định gọn gàng)
                int bottomPadding = imeHeight > 0 ? imeHeight + dpToPx(16) : dpToPx(24);

                layoutSignupContent.setPadding(
                        layoutSignupContent.getPaddingLeft(),
                        layoutSignupContent.getPaddingTop(),
                        layoutSignupContent.getPaddingRight(),
                        bottomPadding
                );
            }
            return insets;
        });

        // Gender selection
        if (tvGenderMale != null) tvGenderMale.setOnClickListener(v -> updateGenderSelection(true));
        if (tvGenderFemale != null) tvGenderFemale.setOnClickListener(v -> updateGenderSelection(false));

        // Date of Birth selection (Chặn hiện bàn phím ảo)
        if (etDob != null) {
            etDob.setShowSoftInputOnFocus(false);
            etDob.setOnClickListener(v -> showDatePicker());
        }

        // Navigation
        View.OnClickListener backToLoginListener = v -> Navigation.findNavController(v).popBackStack();
        if (btnCreateAccount != null) btnCreateAccount.setOnClickListener(backToLoginListener);
        if (tvLogin != null) tvLogin.setOnClickListener(backToLoginListener);
        if (btnBack != null) btnBack.setOnClickListener(backToLoginListener);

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

    private void showDatePicker() {
        Calendar calendar = Calendar.getInstance();
        int year = calendar.get(Calendar.YEAR);
        int month = calendar.get(Calendar.MONTH);
        int day = calendar.get(Calendar.DAY_OF_MONTH);

        DatePickerDialog datePickerDialog = new DatePickerDialog(
                requireContext(),
                (datePicker, selectedYear, selectedMonth, selectedDay) -> {
                    String formattedDate = String.format(Locale.getDefault(), "%02d/%02d/%d", selectedDay, selectedMonth + 1, selectedYear);
                    if (etDob != null) {
                        etDob.setText(formattedDate);
                    }
                },
                year, month, day
        );
        datePickerDialog.show();
    }
}