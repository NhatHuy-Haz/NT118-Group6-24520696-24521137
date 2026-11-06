package com.example.nt118_group6_24520696_24521137;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.radiobutton.MaterialRadioButton;

public class payment extends Fragment {

    private MaterialCardView cardMomo, cardZaloPay;
    private MaterialRadioButton radioMomo, radioZaloPay;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_payment, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        cardMomo = view.findViewById(R.id.card_payment_momo);
        cardZaloPay = view.findViewById(R.id.card_payment_zalopay);
        radioMomo = view.findViewById(R.id.radio_payment_momo);
        radioZaloPay = view.findViewById(R.id.radio_payment_zalopay);

        view.findViewById(R.id.card_back).setOnClickListener(v ->
                Navigation.findNavController(view).navigateUp());

        view.findViewById(R.id.layout_payment_momo).setOnClickListener(v -> selectPayment(true));
        view.findViewById(R.id.layout_payment_zalopay).setOnClickListener(v -> selectPayment(false));

        view.findViewById(R.id.btn_pay_now).setOnClickListener(v ->
                Navigation.findNavController(view).navigate(R.id.action_payment_to_confirmation));
    }

    private void selectPayment(boolean isMomo) {
        int brandPrimary = ContextCompat.getColor(requireContext(), R.color.brand_primary);
        int strokeMuted = ContextCompat.getColor(requireContext(), R.color.stroke_muted);

        radioMomo.setChecked(isMomo);
        radioZaloPay.setChecked(!isMomo);

        cardMomo.setStrokeColor(isMomo ? brandPrimary : strokeMuted);
        cardMomo.setStrokeWidth(isMomo ? 4 : 2);

        cardZaloPay.setStrokeColor(isMomo ? strokeMuted : brandPrimary);
        cardZaloPay.setStrokeWidth(isMomo ? 2 : 4);
    }
}