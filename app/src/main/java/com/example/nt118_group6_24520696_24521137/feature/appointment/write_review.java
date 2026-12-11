package com.example.nt118_group6_24520696_24521137.feature.appointment;

import com.example.nt118_group6_24520696_24521137.R;
import android.app.Dialog;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.nt118_group6_24520696_24521137.data.remote.dto.CreateReviewRequest;
import com.example.nt118_group6_24520696_24521137.data.repository.AppointmentRepository;
import com.example.nt118_group6_24520696_24521137.data.repository.Resource;
import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;
import com.google.android.material.button.MaterialButton;

public class write_review extends BottomSheetDialogFragment {

    private final ImageView[] stars = new ImageView[5];
    private int selectedRating = 5;

    private TextView tvSheetTitle;
    private EditText etReview;
    private MaterialButton btnSubmitReview;

    private String appointmentId;
    private String clinicId;
    private String clinicName;

    @Override
    public void onStart() {
        super.onStart();
        Dialog dialog = getDialog();
        if (dialog instanceof BottomSheetDialog) {
            BottomSheetDialog bottomSheetDialog = (BottomSheetDialog) dialog;
            FrameLayout bottomSheet = bottomSheetDialog.findViewById(com.google.android.material.R.id.design_bottom_sheet);
            if (bottomSheet != null) {
                bottomSheet.setBackgroundResource(android.R.color.transparent);
                BottomSheetBehavior<FrameLayout> behavior = BottomSheetBehavior.from(bottomSheet);
                behavior.setState(BottomSheetBehavior.STATE_EXPANDED);
                behavior.setSkipCollapsed(true);
            }
        }
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_write_review, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        if (getArguments() != null) {
            appointmentId = getArguments().getString("appointmentId");
            clinicId = getArguments().getString("clinicId");
            clinicName = getArguments().getString("clinicName");
        }

        tvSheetTitle = view.findViewById(R.id.tv_sheet_title);
        etReview = view.findViewById(R.id.et_review);
        btnSubmitReview = view.findViewById(R.id.btn_submit_review);

        if (clinicName != null && !clinicName.trim().isEmpty()) {
            tvSheetTitle.setText("Rate " + clinicName);
        }

        stars[0] = view.findViewById(R.id.star_1);
        stars[1] = view.findViewById(R.id.star_2);
        stars[2] = view.findViewById(R.id.star_3);
        stars[3] = view.findViewById(R.id.star_4);
        stars[4] = view.findViewById(R.id.star_5);

        for (int i = 0; i < stars.length; i++) {
            final int starIndex = i;
            stars[i].setOnClickListener(v -> updateStarRating(starIndex + 1));
        }

        // Mặc định chọn 5 sao ban đầu
        updateStarRating(selectedRating);

        view.findViewById(R.id.card_close).setOnClickListener(v -> dismiss());

        btnSubmitReview.setOnClickListener(v -> submitReview());
    }

    private void updateStarRating(int rating) {
        selectedRating = rating;
        for (int i = 0; i < stars.length; i++) {
            if (i < rating) {
                stars[i].setImageResource(R.drawable.ic_star_coral_filled);
            } else {
                stars[i].setImageResource(R.drawable.ic_star_coral_outline);
            }
        }
    }

    private void submitReview() {
        if (selectedRating < 1 || selectedRating > 5) {
            Toast.makeText(requireContext(), "Please select a star rating (1-5)", Toast.LENGTH_SHORT).show();
            return;
        }

        if (appointmentId == null || appointmentId.trim().isEmpty()) {
            Toast.makeText(requireContext(), "Appointment details not found for review", Toast.LENGTH_SHORT).show();
            return;
        }

        String comment = etReview != null && etReview.getText() != null
                ? etReview.getText().toString().trim()
                : "";

        // Giữ nguyên nhãn gốc của nút (không đổi thành "Submitting..."), chỉ disable để tránh bấm đúp
        if (comment.isEmpty() || comment.length() > 2000) {
            etReview.setError("Enter a review of 1 to 2000 characters");
            return;
        }
        btnSubmitReview.setEnabled(false);

        CreateReviewRequest request = new CreateReviewRequest(appointmentId, selectedRating, comment, null);

        AppointmentRepository repository = AppointmentRepository.getInstance(requireContext());
        repository.createReview(request, result -> {
            if (!isAdded()) return;

            if (result.getStatus() == Resource.Status.SUCCESS) {
                Toast.makeText(requireContext(), "Review submitted successfully!", Toast.LENGTH_SHORT).show();

                Bundle resultBundle = new Bundle();
                resultBundle.putBoolean("reviewed", true);
                resultBundle.putString("appointmentId", appointmentId);
                resultBundle.putString("clinicId", clinicId);
                getParentFragmentManager().setFragmentResult("review_submitted_key", resultBundle);

                dismiss();
            } else if (result.getStatus() == Resource.Status.ERROR) {
                btnSubmitReview.setEnabled(true);
                String errorMsg = result.getMessage() != null ? result.getMessage() : "Unable to submit review";
                Toast.makeText(requireContext(), errorMsg, Toast.LENGTH_SHORT).show();
            }
        });
    }
}
