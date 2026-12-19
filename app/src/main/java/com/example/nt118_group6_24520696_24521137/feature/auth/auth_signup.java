package com.example.nt118_group6_24520696_24521137.feature.auth;

import com.example.nt118_group6_24520696_24521137.R;
import android.app.DatePickerDialog;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.Patterns;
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
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.Navigation;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.checkbox.MaterialCheckBox;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.util.Calendar;
import java.util.Locale;

public class auth_signup extends Fragment {

    private AuthViewModel authViewModel;

    private TextView tvGenderMale, tvGenderFemale;
    private String selectedGender = "male";
    private TextInputEditText etDob, etFullname, etEmail, etPhone, etPassword, etConfirmPassword;
    private TextInputLayout tilFullname, tilEmail, tilPhone, tilPassword, tilConfirmPassword, tilDob;
    private MaterialCheckBox cbTerms;
    private MaterialButton btnCreateAccount, btnBack;
    private TextView tvLogin;
    private View layoutSignupContent;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_auth_signup, container, false);

        authViewModel = new ViewModelProvider(this).get(AuthViewModel.class);

        layoutSignupContent = view.findViewById(R.id.layout_signup_content);

        btnCreateAccount = view.findViewById(R.id.btn_create_account);
        tvLogin = view.findViewById(R.id.tv_login);
        btnBack = view.findViewById(R.id.btn_back);

        tvGenderMale = view.findViewById(R.id.tv_gender_male);
        tvGenderFemale = view.findViewById(R.id.tv_gender_female);

        tilFullname = view.findViewById(R.id.til_fullname);
        etFullname = view.findViewById(R.id.et_fullname);

        tilEmail = view.findViewById(R.id.til_email);
        etEmail = view.findViewById(R.id.et_email);

        tilPhone = view.findViewById(R.id.til_phone);
        etPhone = view.findViewById(R.id.et_phone);

        tilPassword = view.findViewById(R.id.til_password);
        etPassword = view.findViewById(R.id.et_password);

        tilConfirmPassword = view.findViewById(R.id.til_confirm_password);
        etConfirmPassword = view.findViewById(R.id.et_confirm_password);

        tilDob = view.findViewById(R.id.til_dob);
        etDob = view.findViewById(R.id.et_dob);

        cbTerms = view.findViewById(R.id.cb_terms);

        // XỬ LÝ PADDING TỰ ĐỘNG DYNAMIC KHI BÀN PHÍM BẬT
        ViewCompat.setOnApplyWindowInsetsListener(view, (v, insets) -> {
            Insets imeInsets = insets.getInsets(WindowInsetsCompat.Type.ime());
            int imeHeight = imeInsets.bottom;

            if (layoutSignupContent != null) {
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
        if (tvGenderFemale != null)
            tvGenderFemale.setOnClickListener(v -> updateGenderSelection(false));

        // Date of Birth selection
        if (etDob != null) {
            etDob.setShowSoftInputOnFocus(false);
            etDob.setOnClickListener(v -> showDatePicker());
        }

        // Navigation
        View.OnClickListener backToLoginListener = v -> Navigation.findNavController(v).popBackStack();
        if (tvLogin != null) tvLogin.setOnClickListener(backToLoginListener);
        if (btnBack != null) btnBack.setOnClickListener(backToLoginListener);

        if (btnCreateAccount != null) {
            btnCreateAccount.setOnClickListener(v -> performRegistration(view));
        }

        setupObservers(view);

        return view;
    }

    private void setupObservers(View view) {
        authViewModel.getRegisterState().observe(getViewLifecycleOwner(), resource -> {
            if (resource == null) return;

            if (resource.isLoading()) {
                setLoadingState(true);
            } else if (resource.isSuccess()) {
                setLoadingState(false);
                Toast.makeText(requireContext(), resource.getMessage(), Toast.LENGTH_SHORT).show();
                authViewModel.resetRegisterState();
                Navigation.findNavController(view).navigate(R.id.action_auth_signup_to_home);
            } else if (resource.isError()) {
                setLoadingState(false);
                Toast.makeText(requireContext(), resource.getMessage(), Toast.LENGTH_LONG).show();
            }
        });
    }

    private void performRegistration(View view) {
        if (tilFullname != null) tilFullname.setError(null);
        if (tilEmail != null) tilEmail.setError(null);
        if (tilPhone != null) tilPhone.setError(null);
        if (tilPassword != null) tilPassword.setError(null);
        if (tilConfirmPassword != null) tilConfirmPassword.setError(null);

        String fullName = etFullname != null && etFullname.getText() != null
                ? etFullname.getText().toString().trim() : "";
        String email = etEmail != null && etEmail.getText() != null
                ? etEmail.getText().toString().trim() : "";
        String phone = etPhone != null && etPhone.getText() != null
                ? etPhone.getText().toString().trim() : "";
        String password = etPassword != null && etPassword.getText() != null
                ? etPassword.getText().toString() : "";
        String confirmPassword = etConfirmPassword != null && etConfirmPassword.getText() != null
                ? etConfirmPassword.getText().toString() : "";
        String dobText = etDob != null && etDob.getText() != null
                ? etDob.getText().toString().trim() : "";
        String dateOfBirth = TextUtils.isEmpty(dobText) ? null : dobText;

        if (TextUtils.isEmpty(fullName)) {
            if (tilFullname != null) tilFullname.setError("Please enter your full name");
            if (etFullname != null) etFullname.requestFocus();
            return;
        }

        if (fullName.length() > 100) {
            if (tilFullname != null) tilFullname.setError("Full name must not exceed 100 characters.");
            if (etFullname != null) etFullname.requestFocus();
            return;
        }

        if (TextUtils.isEmpty(email)) {
            if (tilEmail != null) tilEmail.setError("Please enter your email");
            if (etEmail != null) etEmail.requestFocus();
            return;
        }

        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            if (tilEmail != null) tilEmail.setError("Email is not valid");
            if (etEmail != null) etEmail.requestFocus();
            return;
        }

        if (TextUtils.isEmpty(phone)) {
            if (tilPhone != null) tilPhone.setError("Please enter your phone number");
            if (etPhone != null) etPhone.requestFocus();
            return;
        }

        if (!Patterns.PHONE.matcher(phone).matches() || phone.length() < 9 || phone.length() > 15) {
            if (tilPhone != null) tilPhone.setError("Phone number is not valid");
            if (etPhone != null) etPhone.requestFocus();
            return;
        }

        if (TextUtils.isEmpty(password)) {
            if (tilPassword != null) tilPassword.setError("Please enter your password.");
            if (etPassword != null) etPassword.requestFocus();
            return;
        }

        if (password.length() < 8) {
            if (tilPassword != null) tilPassword.setError("Password must be at least 8 characters long.");
            if (etPassword != null) etPassword.requestFocus();
            return;
        }

        if (!password.equals(confirmPassword)) {
            if (tilConfirmPassword != null)
                tilConfirmPassword.setError("Confirmation password does not match.");
            if (etConfirmPassword != null) etConfirmPassword.requestFocus();
            return;
        }

        if (cbTerms != null && !cbTerms.isChecked()) {
            Toast.makeText(requireContext(), "Please agree to the Terms of Service and Privacy Policy.", Toast.LENGTH_SHORT).show();
            return;
        }

        authViewModel.register(fullName, email, phone, password, dateOfBirth, selectedGender != null ? selectedGender.toUpperCase() : "MALE");
    }

    private void setLoadingState(boolean isLoading) {
        if (btnCreateAccount != null) {
            btnCreateAccount.setEnabled(!isLoading);
            btnCreateAccount.setText(isLoading ? "Creating..." : "Create Account");
        }
        if (etFullname != null) etFullname.setEnabled(!isLoading);
        if (etEmail != null) etEmail.setEnabled(!isLoading);
        if (etPhone != null) etPhone.setEnabled(!isLoading);
        if (etPassword != null) etPassword.setEnabled(!isLoading);
        if (etConfirmPassword != null) etConfirmPassword.setEnabled(!isLoading);
        if (btnBack != null) btnBack.setEnabled(!isLoading);
        if (tvLogin != null) tvLogin.setEnabled(!isLoading);
    }

    private int dpToPx(int dp) {
        if (getContext() == null) return dp;
        float density = requireContext().getResources().getDisplayMetrics().density;
        return Math.round((float) dp * density);
    }

    private void updateGenderSelection(boolean isMale) {
        if (getContext() == null) return;

        if (isMale) {
            selectedGender = "male";
            tvGenderMale.setBackgroundResource(R.drawable.bg_gender_selected);
            tvGenderMale.setTextColor(ContextCompat.getColor(requireContext(), R.color.white));

            tvGenderFemale.setBackground(null);
            tvGenderFemale.setTextColor(ContextCompat.getColor(requireContext(), R.color.txt_secondary));
        } else {
            selectedGender = "female";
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
                    String formattedDate = String.format(Locale.getDefault(), "%d-%02d-%02d", selectedYear, selectedMonth + 1, selectedDay);
                    if (etDob != null) {
                        etDob.setText(formattedDate);
                    }
                },
                year, month, day
        );
        datePickerDialog.show();
    }
}