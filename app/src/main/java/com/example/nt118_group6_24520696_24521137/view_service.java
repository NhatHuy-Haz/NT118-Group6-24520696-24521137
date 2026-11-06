package com.example.nt118_group6_24520696_24521137;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.radiobutton.MaterialRadioButton;

public class view_service extends BottomSheetDialogFragment {

    private MaterialCardView card0, card1, card2, card3, card4;
    private MaterialRadioButton radio0, radio1, radio2, radio3, radio4;
    private TextView tvPrice0, tvPrice1, tvPrice2, tvPrice3, tvPrice4;
    private TextView tvTitle0, tvTitle1, tvTitle2, tvTitle3, tvTitle4;
    private EditText etSearchService;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_view_service, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        // Ánh xạ các CardView dịch vụ
        card0 = view.findViewById(R.id.card_service_0);
        card1 = view.findViewById(R.id.card_service_1);
        card2 = view.findViewById(R.id.card_service_2);
        card3 = view.findViewById(R.id.card_service_3);
        card4 = view.findViewById(R.id.card_service_4);

        // Ánh xạ RadioButton
        radio0 = view.findViewById(R.id.radio_service_0);
        radio1 = view.findViewById(R.id.radio_service_1);
        radio2 = view.findViewById(R.id.radio_service_2);
        radio3 = view.findViewById(R.id.radio_service_3);
        radio4 = view.findViewById(R.id.radio_service_4);

        // Ánh xạ Giá tiền
        tvPrice0 = view.findViewById(R.id.tv_service_price_0);
        tvPrice1 = view.findViewById(R.id.tv_service_price_1);
        tvPrice2 = view.findViewById(R.id.tv_service_price_2);
        tvPrice3 = view.findViewById(R.id.tv_service_price_3);
        tvPrice4 = view.findViewById(R.id.tv_service_price_4);

        // Ánh xạ Tên dịch vụ để lọc
        tvTitle0 = view.findViewById(R.id.tv_service_title_0);
        tvTitle1 = view.findViewById(R.id.tv_service_title_1);
        tvTitle2 = view.findViewById(R.id.tv_service_title_2);
        tvTitle3 = view.findViewById(R.id.tv_service_title_3);
        tvTitle4 = view.findViewById(R.id.tv_service_title_4);

        // Ánh xạ ô nhập tìm kiếm
        etSearchService = view.findViewById(R.id.et_search_service);

        // Lắng nghe sự kiện gõ từ khóa tìm kiếm
        if (etSearchService != null) {
            etSearchService.addTextChangedListener(new TextWatcher() {
                @Override
                public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

                @Override
                public void onTextChanged(CharSequence s, int start, int before, int count) {
                    filterServices(s.toString().trim());
                }

                @Override
                public void afterTextChanged(Editable s) {}
            });
        }

        // Gán listener chọn dịch vụ
        if (card0 != null) card0.setOnClickListener(v -> selectService(0));
        if (card1 != null) card1.setOnClickListener(v -> selectService(1));
        if (card2 != null) card2.setOnClickListener(v -> selectService(2));
        if (card3 != null) card3.setOnClickListener(v -> selectService(3));
        if (card4 != null) card4.setOnClickListener(v -> selectService(4));

        View btnClose = view.findViewById(R.id.card_close);
        if (btnClose != null) btnClose.setOnClickListener(v -> dismiss());

        View btnConfirm = view.findViewById(R.id.btn_confirm_service);
        if (btnConfirm != null) btnConfirm.setOnClickListener(v -> dismiss());
    }

    private void selectService(int selectedIndex) {
        int brandPrimary = ContextCompat.getColor(requireContext(), R.color.brand_primary);
        int brandTint = ContextCompat.getColor(requireContext(), R.color.brand_tint);
        int white = ContextCompat.getColor(requireContext(), R.color.white);
        int strokeMuted = ContextCompat.getColor(requireContext(), R.color.stroke_muted);
        int txtPrimary = ContextCompat.getColor(requireContext(), R.color.txt_primary);

        MaterialCardView[] cards = new MaterialCardView[]{card0, card1, card2, card3, card4};
        MaterialRadioButton[] radios = new MaterialRadioButton[]{radio0, radio1, radio2, radio3, radio4};
        TextView[] prices = new TextView[]{tvPrice0, tvPrice1, tvPrice2, tvPrice3, tvPrice4};

        for (int i = 0; i < cards.length; i++) {
            if (cards[i] == null) continue;
            boolean isSelected = (i == selectedIndex);

            cards[i].setCardBackgroundColor(isSelected ? brandTint : white);
            cards[i].setStrokeColor(isSelected ? brandPrimary : strokeMuted);
            cards[i].setStrokeWidth(isSelected ? 4 : 2);

            if (radios[i] != null) radios[i].setChecked(isSelected);
            if (prices[i] != null) prices[i].setTextColor(isSelected ? brandPrimary : txtPrimary);
        }
    }

    // Hàm hỗ trợ lọc và ẩn/hiện card dịch vụ theo từ khóa nhập vào
    private void filterServices(String query) {
        MaterialCardView[] cards = new MaterialCardView[]{card0, card1, card2, card3, card4};
        TextView[] titles = new TextView[]{tvTitle0, tvTitle1, tvTitle2, tvTitle3, tvTitle4};

        for (int i = 0; i < cards.length; i++) {
            if (cards[i] != null && titles[i] != null) {
                String title = titles[i].getText().toString().toLowerCase();
                if (title.contains(query.toLowerCase())) {
                    cards[i].setVisibility(View.VISIBLE);
                } else {
                    cards[i].setVisibility(View.GONE);
                }
            }
        }
    }
}