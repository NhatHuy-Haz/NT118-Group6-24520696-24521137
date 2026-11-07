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
import com.example.nt118_group6_24520696_24521137.data.repository.*; import com.example.nt118_group6_24520696_24521137.data.remote.dto.*; import java.util.List;
import com.example.nt118_group6_24520696_24521137.data.DateUtils;
public class profile_pet_add extends Fragment {

    private TextView tvGenderMale, tvGenderFemale;
    private String selectedGender = "Male";

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_profile_pet_add, container, false);

        MaterialCardView cardBack = view.findViewById(R.id.card_back);
        MaterialButton btnAdd = view.findViewById(R.id.btn_add);
        TextInputEditText etDob = view.findViewById(R.id.et_dob);
        TextInputEditText etLastVisit = view.findViewById(R.id.et_last_visit);
        TextInputEditText etName=view.findViewById(R.id.et_pet_name), etType=view.findViewById(R.id.et_pet_type), etBreed=view.findViewById(R.id.et_breed), etWeight=view.findViewById(R.id.et_weight);
        final List<SpeciesDto>[] species = new List[]{null};

        TextView hint = new TextView(requireContext());
        hint.setText("Enter the pet type (for example: Dog, Cat).");
        hint.setTextColor(ContextCompat.getColor(requireContext(), R.color.txt_secondary));
        ((ViewGroup) view.findViewById(R.id.layout_pet_type)).addView(hint);

        new PetRepository(requireContext()).species(x -> {
            if (x.isSuccess() && x.getData() != null) {
                species[0] = x.getData();
                StringBuilder names = new StringBuilder();
                for (SpeciesDto s : x.getData()) {
                    if (names.length() > 0) names.append(", ");
                    String c = s.code != null ? s.code : s.name;
                    names.append(c.substring(0, 1).toUpperCase(Locale.ROOT)
                            + c.substring(1).toLowerCase(Locale.ROOT));   // dog -> Dog
                }
                hint.setText("Available types: " + names);
            }
        });

        View layoutContent = view.findViewById(R.id.layout_profile_pet_add_detail_content);

        tvGenderMale = view.findViewById(R.id.tv_gender_male);
        tvGenderFemale = view.findViewById(R.id.tv_gender_female);

        // TỰ ĐỘNG CỘNG PADDING THEO BÀN PHÍM IME
        ViewCompat.setOnApplyWindowInsetsListener(view, (v, insets) -> {
            Insets imeInsets = insets.getInsets(WindowInsetsCompat.Type.ime());
            int imeHeight = imeInsets.bottom;

            if (layoutContent != null) {
                int bottomPadding = imeHeight > 0 ? imeHeight + dpToPx(16) : dpToPx(24);
                layoutContent.setPadding(
                        layoutContent.getPaddingLeft(),
                        layoutContent.getPaddingTop(),
                        layoutContent.getPaddingRight(),
                        bottomPadding
                );
            }
            return insets;
        });

        // Toggle Giới tính Male/Female
        if (tvGenderMale != null) tvGenderMale.setOnClickListener(v -> updateGenderSelection(true));
        if (tvGenderFemale != null) tvGenderFemale.setOnClickListener(v -> updateGenderSelection(false));

        // Navigation Back
        if (cardBack != null) cardBack.setOnClickListener(v -> Navigation.findNavController(v).popBackStack());

        TextInputEditText etAllergies = view.findViewById(R.id.et_allergies); // nếu layout có
        // Action Add Pet
        if (btnAdd != null) {
            btnAdd.setOnClickListener(v -> {
                String typeText = etType.getText() != null ? etType.getText().toString().trim() : "";

                if (species[0] == null) {
                    Toast.makeText(requireContext(), "Species list is not loaded yet, please try again.", Toast.LENGTH_SHORT).show();
                    return;
                }
                Integer speciesId = findSpeciesId(typeText, species[0]);
                if (speciesId == null) {
                    Toast.makeText(requireContext(), "Unknown pet type. Please enter one of the listed types.", Toast.LENGTH_SHORT).show();
                    return;
                }

                // Đọc allergy trước khi gọi API
                List<String> allergyValues = new java.util.ArrayList<>();
                if (etAllergies != null && etAllergies.getText() != null) {
                    for (String a : etAllergies.getText().toString().split(",")) {
                        if (!a.trim().isEmpty()) allergyValues.add(a.trim());
                    }
                }

                btnAdd.setEnabled(false);
                PetRepository repo = new PetRepository(requireContext());
                repo.create(
                        speciesId,
                        etName.getText().toString().trim(),
                        etBreed.getText().toString().trim(),
                        selectedGender.toUpperCase(),
                        DateUtils.api(etDob.getText() != null ? etDob.getText().toString() : null),
                        etWeight.getText().toString(),
                        DateUtils.api(etLastVisit.getText() != null ? etLastVisit.getText().toString() : null),
                        x -> {
                            if (!isAdded()) return;
                            if (!x.isSuccess()) {
                                btnAdd.setEnabled(true);
                                Toast.makeText(requireContext(), x.getMessage(), Toast.LENGTH_LONG).show();
                                return;
                            }
                            String newId = x.getData() != null ? x.getData().getId() : null; // chỉnh theo PetDto/create thật
                            if (allergyValues.isEmpty() || newId == null) {
                                finishAdd(v);
                                return;
                            }
                            repo.replaceAllergies(newId, allergyValues, ar -> {
                                if (!isAdded()) return;
                                if (!ar.isSuccess()) {
                                    Toast.makeText(requireContext(), "Pet created, but saving allergies failed: " + ar.getMessage(), Toast.LENGTH_LONG).show();
                                }
                                finishAdd(v);
                            });
                        });
            });
        }

        // DatePicker cho Date of Birth
        if (etDob != null) {
            etDob.setShowSoftInputOnFocus(false);
            etDob.setFocusable(false);
            etDob.setClickable(true);
            etDob.setOnClickListener(v -> showDatePicker(etDob));
        }

        // DatePicker cho Last Pet Visit
        if (etLastVisit != null) {
            etLastVisit.setShowSoftInputOnFocus(false);
            etLastVisit.setFocusable(false);
            etLastVisit.setClickable(true);
            etLastVisit.setOnClickListener(v -> showDatePicker(etLastVisit));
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

    private Integer findSpeciesId(String input, List<SpeciesDto> list) {
        if (input == null || list == null) return null;
        String key = input.trim().toLowerCase(Locale.ROOT);
        if (key.isEmpty()) return null;
        for (SpeciesDto s : list) {
            if (s.name != null && s.name.trim().toLowerCase(Locale.ROOT).equals(key)) {
                return s.id;
            }
            // Khớp thêm theo code (ví dụ "dog") nếu có
            if (s.code != null && s.code.trim().toLowerCase(Locale.ROOT).equals(key)) {
                return s.id;
            }
        }
        return null;
    }
    private void finishAdd(View v) {
        if (!isAdded()) return;
        Toast.makeText(requireContext(), "Pet profile created successfully!", Toast.LENGTH_SHORT).show();
        Navigation.findNavController(v).popBackStack();
    }
    private void showDatePicker(TextInputEditText etTarget) {
        Calendar calendar = Calendar.getInstance();
        new DatePickerDialog(requireContext(), (view, year, month, dayOfMonth) -> {
            String date = String.format(Locale.US, "%04d-%02d-%02d", year, month + 1, dayOfMonth);
            etTarget.setText(date);
        }, calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH), calendar.get(Calendar.DAY_OF_MONTH)).show();
    }

}
