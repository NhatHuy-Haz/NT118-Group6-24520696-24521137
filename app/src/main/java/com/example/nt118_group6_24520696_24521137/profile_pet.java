package com.example.nt118_group6_24520696_24521137;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;

public class profile_pet extends Fragment {

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_profile_pet, container, false);

        MaterialButton btnAddPet = view.findViewById(R.id.btn_add_pet);
        MaterialCardView cardPetMochi = view.findViewById(R.id.card_pet_mochi);
        MaterialCardView cardPetLuna = view.findViewById(R.id.card_pet_luna);

        // 1. Bấm Add Pet -> profile_pet_add
        btnAddPet.setOnClickListener(v ->
                Navigation.findNavController(v).navigate(R.id.action_profile_pet_to_profile_pet_add)
        );

        // 2. Chọn 1 thẻ thú cưng (hoặc nút mũi tên) -> Mở profile_pet_detail
        View.OnClickListener openDetailListener = v ->
                Navigation.findNavController(v).navigate(R.id.action_profile_pet_to_profile_pet_detail);

        if (cardPetMochi != null) cardPetMochi.setOnClickListener(openDetailListener);
        if (cardPetLuna != null) cardPetLuna.setOnClickListener(openDetailListener);

        return view;
    }
}