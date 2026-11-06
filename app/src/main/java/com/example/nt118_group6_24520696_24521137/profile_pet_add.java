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
        final List<SpeciesDto>[] species=new List[]{null}; new PetRepository(requireContext()).species(x->{if(x.isSuccess())species[0]=x.getData();});
        TextView hint=new TextView(requireContext()); hint.setText("Enter the species ID from the available species list (for example, 1)."); hint.setTextColor(ContextCompat.getColor(requireContext(),R.color.txt_secondary)); ((ViewGroup)view.findViewById(R.id.layout_pet_type)).addView(hint);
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

        // Action Add Pet
        if (btnAdd != null) {
            btnAdd.setOnClickListener(v -> {try{int id=Integer.parseInt(etType.getText().toString().trim()); new PetRepository(requireContext()).create(id,etName.getText().toString().trim(),etBreed.getText().toString().trim(),selectedGender.toUpperCase(),etDob.getText().toString(),etWeight.getText().toString(),etLastVisit.getText().toString(),x->{if(x.isSuccess()){Toast.makeText(requireContext(),"Pet profile created successfully!",Toast.LENGTH_SHORT).show();Navigation.findNavController(v).popBackStack();}else Toast.makeText(requireContext(),x.getMessage(),Toast.LENGTH_LONG).show();});}catch(Exception e){Toast.makeText(requireContext(),"Enter a valid species ID",Toast.LENGTH_SHORT).show();}});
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

    private void showDatePicker(TextInputEditText etTarget) {
        Calendar calendar = Calendar.getInstance();
        new DatePickerDialog(requireContext(), (view, year, month, dayOfMonth) -> {
            String date = String.format(Locale.US, "%04d-%02d-%02d", year, month + 1, dayOfMonth);
            etTarget.setText(date);
        }, calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH), calendar.get(Calendar.DAY_OF_MONTH)).show();
    }
}
