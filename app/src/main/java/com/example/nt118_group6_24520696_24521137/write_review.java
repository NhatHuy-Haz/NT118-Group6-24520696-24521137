package com.example.nt118_group6_24520696_24521137;

import android.app.Dialog;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;

public class write_review extends BottomSheetDialogFragment {

    private final ImageView[] stars = new ImageView[5];

    @Override
    public void onStart() {
        super.onStart();
        Dialog dialog = getDialog();
        if (dialog instanceof BottomSheetDialog) {
            BottomSheetDialog bottomSheetDialog = (BottomSheetDialog) dialog;
            FrameLayout bottomSheet = bottomSheetDialog.findViewById(com.google.android.material.R.id.design_bottom_sheet);
            if (bottomSheet != null) {
                // Tắt nền mặc định của container dialog để không bị lộ dải khoảng trống bên dưới
                bottomSheet.setBackgroundResource(android.R.color.transparent);

                BottomSheetBehavior<FrameLayout> behavior = BottomSheetBehavior.from(bottomSheet);
                // Giữ trạng thái bám đáy vừa khít nội dung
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

        stars[0] = view.findViewById(R.id.star_1);
        stars[1] = view.findViewById(R.id.star_2);
        stars[2] = view.findViewById(R.id.star_3);
        stars[3] = view.findViewById(R.id.star_4);
        stars[4] = view.findViewById(R.id.star_5);

        for (int i = 0; i < stars.length; i++) {
            final int starIndex = i;
            stars[i].setOnClickListener(v -> updateStarRating(starIndex + 1));
        }

        view.findViewById(R.id.card_close).setOnClickListener(v -> dismiss());
        view.findViewById(R.id.btn_submit_review).setOnClickListener(v -> dismiss());
    }

    private void updateStarRating(int rating) {
        for (int i = 0; i < stars.length; i++) {
            if (i < rating) {
                stars[i].setImageResource(R.drawable.ic_star_coral_filled);
            } else {
                stars[i].setImageResource(R.drawable.ic_star_coral_outline);
            }
        }
    }
}