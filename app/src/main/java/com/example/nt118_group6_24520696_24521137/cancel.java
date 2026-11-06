package com.example.nt118_group6_24520696_24521137;

import android.app.Dialog;
import android.os.Bundle;
import android.util.DisplayMetrics;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.navigation.fragment.NavHostFragment;

import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;
import com.google.android.material.radiobutton.MaterialRadioButton;

public class cancel extends BottomSheetDialogFragment {

    private MaterialRadioButton r1, r2, r3, r4;
    private View opt1, opt2, opt3, opt4;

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

                // Giới hạn chiều cao tối đa của Bottom Sheet Hủy lịch ở mức 70% màn hình
                DisplayMetrics displayMetrics = new DisplayMetrics();
                requireActivity().getWindowManager().getDefaultDisplay().getMetrics(displayMetrics);
                int maxHeight = (int) (displayMetrics.heightPixels * 0.70);

                ViewGroup.LayoutParams layoutParams = bottomSheet.getLayoutParams();
                layoutParams.height = ViewGroup.LayoutParams.WRAP_CONTENT;
                bottomSheet.setLayoutParams(layoutParams);

                behavior.setMaxHeight(maxHeight);
                behavior.setState(BottomSheetBehavior.STATE_EXPANDED);
                behavior.setSkipCollapsed(true);
            }
        }
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_cancel, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        r1 = view.findViewById(R.id.radio_reason_1);
        r2 = view.findViewById(R.id.radio_reason_2);
        r3 = view.findViewById(R.id.radio_reason_3);
        r4 = view.findViewById(R.id.radio_reason_4);

        opt1 = view.findViewById(R.id.option_reason_1);
        opt2 = view.findViewById(R.id.option_reason_2);
        opt3 = view.findViewById(R.id.option_reason_3);
        opt4 = view.findViewById(R.id.option_reason_4);

        opt1.setOnClickListener(v -> selectReason(1));
        opt2.setOnClickListener(v -> selectReason(2));
        opt3.setOnClickListener(v -> selectReason(3));
        opt4.setOnClickListener(v -> selectReason(4));

        view.findViewById(R.id.btn_keep_appointment).setOnClickListener(v -> dismiss());

        view.findViewById(R.id.btn_confirm_cancellation).setOnClickListener(v -> {
            dismiss();
            NavHostFragment.findNavController(this).navigate(R.id.action_cancel_to_history_appointment);
        });
    }

    private void selectReason(int option) {
        r1.setChecked(option == 1);
        r2.setChecked(option == 2);
        r3.setChecked(option == 3);
        r4.setChecked(option == 4);

        opt1.setBackgroundResource(option == 1 ? R.drawable.bg_status_blue : 0);
        opt2.setBackgroundResource(option == 2 ? R.drawable.bg_status_blue : 0);
        opt3.setBackgroundResource(option == 3 ? R.drawable.bg_status_blue : 0);
        opt4.setBackgroundResource(option == 4 ? R.drawable.bg_status_blue : 0);
    }
}