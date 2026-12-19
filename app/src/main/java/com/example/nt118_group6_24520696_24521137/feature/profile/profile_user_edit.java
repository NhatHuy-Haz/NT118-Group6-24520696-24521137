package com.example.nt118_group6_24520696_24521137.feature.profile;

import com.example.nt118_group6_24520696_24521137.R;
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
import com.google.android.material.textfield.TextInputLayout;
import java.util.Calendar;
import java.util.Locale;
import com.example.nt118_group6_24520696_24521137.data.repository.*;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.*;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.Authen.UserDto;
import com.example.nt118_group6_24520696_24521137.data.DateUtils;
import com.example.nt118_group6_24520696_24521137.data.ImageUtils;
// Import cho xử lý File và I/O
import java.io.File;
import java.io.FileOutputStream;

// Import cho xử lý Uri, Bitmap và Media
import android.net.Uri;
import android.graphics.Bitmap;
import android.graphics.ImageDecoder;
import android.os.Build;
import android.provider.MediaStore;
import android.widget.ImageView;

// Import cho Activity Result (chọn ảnh)
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.activity.result.PickVisualMediaRequest;
public class profile_user_edit extends Fragment {

    private TextView tvGenderMale, tvGenderFemale;
    private String selectedGender = "Male";
    private ImageView imgAvatar;
    private String savedAvatarUrl;
    private File pickedAvatarFile; // null = chưa đổi ảnh

    private final ActivityResultLauncher<PickVisualMediaRequest> pickImage =
            registerForActivityResult(new ActivityResultContracts.PickVisualMedia(), uri -> {
                if (uri == null) return; // người dùng bấm hủy
                File f = compressToJpeg(uri);
                if (f == null) {
                    Toast.makeText(requireContext(), "Cannot read this image", Toast.LENGTH_SHORT).show();
                    return;
                }
                pickedAvatarFile = f; // <-- THÊM DÒNG NÀY
                com.bumptech.glide.Glide.with(this).clear(imgAvatar);
                imgAvatar.setImageBitmap(android.graphics.BitmapFactory.decodeFile(f.getAbsolutePath()));
                // xem trước
            });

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
        imgAvatar = view.findViewById(R.id.img_avatar);
        TextView tvChangePhoto = view.findViewById(R.id.tv_change_photo);

        View.OnClickListener openPicker = v -> pickImage.launch(
                new PickVisualMediaRequest.Builder()
                        .setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly.INSTANCE)
                        .build());
        tvChangePhoto.setOnClickListener(openPicker);
        view.findViewById(R.id.card_avatar).setOnClickListener(openPicker); // bấm vào ảnh cũng chọn được
        UserDto current = new com.example.nt118_group6_24520696_24521137.data.local.SessionManager(requireContext()).getUser();
        if (current != null) {
            etName.setText(current.getFullName());
            etEmail.setText(current.getEmail());
            TextInputLayout tilEmail = view.findViewById(R.id.til_email);
tilEmail.setEnabled(false); // viền + label chuyển sang màu disabled
tilEmail.setBoxBackgroundColor(ContextCompat.getColor(requireContext(), R.color.disabled_bg));
etEmail.setEnabled(false);
etEmail.setTextColor(ContextCompat.getColor(requireContext(), R.color.txt_secondary));
            etPhone.setText(current.getPhoneNumber());
            etDob.setText(DateUtils.api(current.getDateOfBirth()));
            if ("female".equals(current.getGender())) {
                updateGenderSelection(false);
            }
            savedAvatarUrl = current.getAvatarUrl();
            ImageUtils.loadAvatar(this, imgAvatar, savedAvatarUrl);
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
                String phone = etPhone.getText() != null ? etPhone.getText().toString().trim() : "";
                if (!phone.matches("^\\d{10}$")) {
                    etPhone.setError("Phone number must be 10 digits");
                    etPhone.requestFocus();
                    return;
                }
                btnSave.setEnabled(false);
                new ProfileRepository(requireContext()).update(
                        new ProfileUpdate(
                                etName.getText().toString().trim(),
                                etPhone.getText().toString().trim(),
                                selectedGender.toLowerCase(),
                                etDob.getText().toString()
                        ),
                        pickedAvatarFile,
                        x -> {
                            if (getView() != view) return;
                            btnSave.setEnabled(true);
                            pickedAvatarFile = null;
                            if (x.isSuccess()) {
                                savedAvatarUrl = x.getData().getAvatarUrl();
                                Toast.makeText(requireContext(), "User profile updated successfully!", Toast.LENGTH_SHORT).show();
                            } else {
                                Toast.makeText(requireContext(), x.getMessage(), Toast.LENGTH_LONG).show();
                            }
                            ImageUtils.loadAvatar(this, imgAvatar, savedAvatarUrl);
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
    private File compressToJpeg(Uri uri) {
        try {
            Bitmap bmp;
            if (Build.VERSION.SDK_INT >= 28) {
                ImageDecoder.Source src = ImageDecoder.createSource(requireContext().getContentResolver(), uri);
                bmp = ImageDecoder.decodeBitmap(src, (decoder, info, s) -> {
                    int w = info.getSize().getWidth(), h = info.getSize().getHeight();
                    float scale = Math.min(1f, 1024f / Math.max(w, h));
                    decoder.setTargetSize(Math.round(w * scale), Math.round(h * scale));
                    decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
                });
            } else {
                Bitmap raw = MediaStore.Images.Media.getBitmap(requireContext().getContentResolver(), uri);
                float scale = Math.min(1f, 1024f / Math.max(raw.getWidth(), raw.getHeight()));
                bmp = Bitmap.createScaledBitmap(raw, Math.round(raw.getWidth() * scale),
                        Math.round(raw.getHeight() * scale), true);
            }
            File out = new File(requireContext().getCacheDir(), "avatar_upload.jpg");
            try (FileOutputStream fos = new FileOutputStream(out)) {
                bmp.compress(Bitmap.CompressFormat.JPEG, 85, fos);
            }
            return out;
        } catch (Exception e) {
            return null;
        }
    }

}