package com.example.nt118_group6_24520696_24521137.feature.pet;

import com.example.nt118_group6_24520696_24521137.R;
import com.example.nt118_group6_24520696_24521137.feature.appointment.AppointmentTimeline;
import android.app.DatePickerDialog;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.PickVisualMediaRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;

import com.example.nt118_group6_24520696_24521137.data.remote.dto.Pet.AllergyDto;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.Pet.PetDto;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.Pet.SpeciesDto;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.textfield.TextInputEditText;

import com.example.nt118_group6_24520696_24521137.data.DateUtils;
import com.example.nt118_group6_24520696_24521137.data.ImageUtils;
import com.example.nt118_group6_24520696_24521137.data.repository.*;

import java.io.File;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

public class profile_pet_edit_detail extends Fragment {

    private TextView tvGenderMale, tvGenderFemale;
    private String selectedGender = "Male";

    private ImageView imgAvatar;
    private String savedAvatarUrl;
    private File pickedAvatarFile; // null = chưa đổi ảnh

    private final ActivityResultLauncher<PickVisualMediaRequest> pickImage =
            registerForActivityResult(new ActivityResultContracts.PickVisualMedia(), uri -> {
                if (uri == null) return; // người dùng bấm hủy
                File f = ImageUtils.compressToJpeg(requireContext(), uri);
                if (f == null) {
                    Toast.makeText(requireContext(), "Cannot read this image", Toast.LENGTH_SHORT).show();
                    return;
                }
                pickedAvatarFile = f;
                com.bumptech.glide.Glide.with(this).clear(imgAvatar);
                imgAvatar.setImageURI(Uri.fromFile(f)); // xem trước
            });

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState
    ) {
        View view = inflater.inflate(
                R.layout.fragment_profile_pet_edit_detail,
                container,
                false
        );

        MaterialCardView cardBack = view.findViewById(R.id.card_back);
        MaterialButton btnSave = view.findViewById(R.id.btn_save);

        TextInputEditText etDob = view.findViewById(R.id.et_dob);
        TextInputEditText etLastVisit = view.findViewById(R.id.et_last_visit);

        TextInputEditText etName = view.findViewById(R.id.et_pet_name);
        TextInputEditText etSpecies = view.findViewById(R.id.et_pet_type);
        TextInputEditText etBreed = view.findViewById(R.id.et_breed);
        TextInputEditText etWeight = view.findViewById(R.id.et_weight);
        TextInputEditText etAllergies = view.findViewById(R.id.et_allergies);

        String petId = getArguments() == null
                ? null
                : getArguments().getString("pet_id");

        final int[] speciesId = {1};

        View layoutContent = view.findViewById(
                R.id.layout_profile_pet_edit_detail_content
        );

        tvGenderMale = view.findViewById(R.id.tv_gender_male);
        tvGenderFemale = view.findViewById(R.id.tv_gender_female);

// --- ẢNH ĐẠI DIỆN PET ---
        imgAvatar = view.findViewById(R.id.img_pet_avatar);
        View.OnClickListener openPicker = v -> pickImage.launch(
                new PickVisualMediaRequest.Builder()
                        .setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly.INSTANCE)
                        .build());
        View tvChangePhoto = view.findViewById(R.id.tv_change_photo);
        View cardAvatar = view.findViewById(R.id.card_pet_avatar);
        if (tvChangePhoto != null) tvChangePhoto.setOnClickListener(openPicker);
        if (cardAvatar != null) cardAvatar.setOnClickListener(openPicker);

        final List<SpeciesDto>[] species = new List[]{null};

        if (petId != null) {
            PetRepository repo = new PetRepository(requireContext());

            // Tải species trước, xong mới tải pet để đổi ID -> tên được
            repo.species(sx -> {
                if (!isAdded()) return;

                if (sx.isSuccess() && sx.getData() != null) {
                    species[0] = sx.getData();
                }

                repo.get(petId, x -> {
                    if (!isAdded() || !x.isSuccess() || x.getData() == null) {
                        return;
                    }

                    PetDto p = x.getData();
                    savedAvatarUrl = p.avatar_url;

                    speciesId[0] = p.speciesId;

                    etName.setText(p.name);
                    etSpecies.setText(speciesLabel(p.speciesId, species[0]));
                    etBreed.setText(p.breed);

                    etWeight.setText(
                            p.weight_kg == null
                                    ? ""
                                    : String.valueOf(p.weight_kg)
                    );

                    etDob.setText(DateUtils.api(p.date_of_birth));
                    etLastVisit.setText(DateUtils.api(p.last_vet_visit_date));

                    if ("FEMALE".equalsIgnoreCase(p.gender)) {
                        updateGenderSelection(false);
                    }

                    // Hiện ảnh hiện tại, nhưng không ghi đè ảnh người dùng vừa chọn
                    if (imgAvatar != null && pickedAvatarFile == null) {
                        ImageUtils.loadAvatar(this, imgAvatar, p.avatar_url);
                    }
                });

                repo.allergies(petId, x -> {
                    if (!isAdded() || !x.isSuccess() || x.getData() == null) {
                        return;
                    }

                    StringBuilder b = new StringBuilder();

                    for (AllergyDto a : x.getData()) {
                        if (b.length() > 0) {
                            b.append(", ");
                        }

                        b.append(a.allergen);
                    }

                    etAllergies.setText(b.toString());
                });
            });
        }

        // PADDING TỰ ĐỘNG THEO BÀN PHÍM
        ViewCompat.setOnApplyWindowInsetsListener(view, (v, insets) -> {
            Insets imeInsets = insets.getInsets(
                    WindowInsetsCompat.Type.ime()
            );

            int imeHeight = imeInsets.bottom;

            if (layoutContent != null) {
                int bottomPadding = imeHeight > 0
                        ? imeHeight + dpToPx(16)
                        : dpToPx(24);

                layoutContent.setPadding(
                        layoutContent.getPaddingLeft(),
                        layoutContent.getPaddingTop(),
                        layoutContent.getPaddingRight(),
                        bottomPadding
                );
            }

            return insets;
        });

        // Chuyển đổi giới tính Male/Female
        if (tvGenderMale != null) {
            tvGenderMale.setOnClickListener(v ->
                    updateGenderSelection(true)
            );
        }

        if (tvGenderFemale != null) {
            tvGenderFemale.setOnClickListener(v ->
                    updateGenderSelection(false)
            );
        }

        // Nút Back
        if (cardBack != null) {
            cardBack.setOnClickListener(v ->
                    Navigation.findNavController(v).popBackStack()
            );
        }

        // Nút Save
        if (btnSave != null) {
            btnSave.setOnClickListener(v -> {
                Integer sid = findSpeciesId(
                        etSpecies.getText() != null
                                ? etSpecies.getText().toString()
                                : "",
                        species[0]
                );

                if (sid == null) {
                    Toast.makeText(
                            requireContext(),
                            "Unknown pet type. Try Dog, Cat, Hamster, Rabbit, Bird, Fish or Other.",
                            Toast.LENGTH_SHORT
                    ).show();

                    return;
                }

                speciesId[0] = sid;

                List<String> values = new ArrayList<>();

                for (String a : etAllergies.getText().toString().split(",")) {
                    if (!a.trim().isEmpty()) {
                        values.add(a.trim());
                    }
                }

                PetRepository repo = new PetRepository(requireContext());

                btnSave.setEnabled(false);
                repo.update(
                        petId,
                        sid,
                        etName.getText().toString().trim(),
                        etBreed.getText().toString().trim(),
                        selectedGender.toUpperCase(),
                        DateUtils.api(etDob.getText().toString()),
                        etWeight.getText().toString(),
                        DateUtils.api(etLastVisit.getText().toString()),
                        pickedAvatarFile, values,
                        x -> {
                            if (getView() != view) return;
                            btnSave.setEnabled(true);
                            pickedAvatarFile = null;
                            if (!x.isSuccess()) {
                                ImageUtils.loadAvatar(this, imgAvatar, savedAvatarUrl);
                                Toast.makeText(requireContext(), x.getMessage(), Toast.LENGTH_LONG).show();
                                return;
                            }
                            savedAvatarUrl = x.getData().avatar_url;
                            Toast.makeText(requireContext(), "Pet profile updated successfully!", Toast.LENGTH_SHORT).show();
                            Navigation.findNavController(v).popBackStack();
                        }
                );
            });
        }

        // DatePicker cho Date of Birth
        if (etDob != null) {
            etDob.setShowSoftInputOnFocus(false);
            etDob.setFocusable(false);
            etDob.setClickable(true);

            etDob.setOnClickListener(v ->
                    showDatePicker(etDob)
            );
        }

        // DatePicker cho Last Pet Visit
        if (etLastVisit != null) {
            etLastVisit.setShowSoftInputOnFocus(false);
            etLastVisit.setFocusable(false);
            etLastVisit.setClickable(true);

            etLastVisit.setOnClickListener(v ->
                    showDatePicker(etLastVisit)
            );
        }

        return view;
    }

    private int dpToPx(int dp) {
        if (getContext() == null) return dp;

        float density = requireContext()
                .getResources()
                .getDisplayMetrics()
                .density;

        return Math.round((float) dp * density);
    }

    private void updateGenderSelection(boolean isMale) {
        if (getContext() == null) return;

        if (isMale) {
            selectedGender = "Male";

            tvGenderMale.setBackgroundResource(
                    R.drawable.bg_gender_selected
            );

            tvGenderMale.setTextColor(
                    ContextCompat.getColor(
                            requireContext(),
                            R.color.white
                    )
            );

            tvGenderFemale.setBackground(null);

            tvGenderFemale.setTextColor(
                    ContextCompat.getColor(
                            requireContext(),
                            R.color.txt_secondary
                    )
            );

        } else {
            selectedGender = "Female";

            tvGenderMale.setBackground(null);

            tvGenderMale.setTextColor(
                    ContextCompat.getColor(
                            requireContext(),
                            R.color.txt_secondary
                    )
            );

            tvGenderFemale.setBackgroundResource(
                    R.drawable.bg_gender_selected
            );

            tvGenderFemale.setTextColor(
                    ContextCompat.getColor(
                            requireContext(),
                            R.color.white
                    )
            );
        }
    }

    private void showDatePicker(TextInputEditText etTarget) {
        Calendar calendar = Calendar.getInstance();

        DatePickerDialog dialog = new DatePickerDialog(
                requireContext(),
                (view, year, month, dayOfMonth) -> {
                    String date = String.format(
                            Locale.US,
                            "%04d-%02d-%02d",
                            year,
                            month + 1,
                            dayOfMonth
                    );

                    etTarget.setText(date);
                },
                calendar.get(Calendar.YEAR),
                calendar.get(Calendar.MONTH),
                calendar.get(Calendar.DAY_OF_MONTH)
        );
        if (etTarget.getId() == R.id.et_dob) {
            java.time.LocalDate today = java.time.LocalDate.now(AppointmentTimeline.ZONE);
            long maxDate = today.atTime(12, 0).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli();
            dialog.getDatePicker().setMaxDate(maxDate);
        }
        dialog.show();
    }

    private String speciesLabel(int id, List<SpeciesDto> list) {
        if (list != null) {
            for (SpeciesDto s : list) {
                if (s.id == id) {
                    String c = s.code != null ? s.code : s.name;

                    return c.substring(0, 1).toUpperCase(Locale.ROOT)
                            + c.substring(1).toLowerCase(Locale.ROOT);
                }
            }
        }

        return String.valueOf(id);
    }

    private Integer findSpeciesId(String input, List<SpeciesDto> list) {
        if (input == null || list == null) return null;

        String key = input.trim().toLowerCase(Locale.ROOT);

        if (key.isEmpty()) return null;

        for (SpeciesDto s : list) {
            if (s.name != null
                    && s.name.trim().toLowerCase(Locale.ROOT).equals(key)) {
                return s.id;
            }

            if (s.code != null
                    && s.code.trim().toLowerCase(Locale.ROOT).equals(key)) {
                return s.id;
            }
        }

        return null;
    }
}