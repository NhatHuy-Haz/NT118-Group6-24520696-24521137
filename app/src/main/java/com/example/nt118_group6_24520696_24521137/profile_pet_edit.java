package com.example.nt118_group6_24520696_24521137;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;

public class profile_pet_edit extends Fragment {

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_profile_pet_edit, container, false);

        MaterialCardView cardBack = view.findViewById(R.id.card_back);
        MaterialButton btnEdit = view.findViewById(R.id.btn_edit);
        MaterialButton btnDeletePet = view.findViewById(R.id.btn_delete_pet);

        // 1. Mũi tên Back -> Quay về profile_pet
        cardBack.setOnClickListener(v -> Navigation.findNavController(v).popBackStack());

        // 2. Chọn Edit -> Chuyển sang profile_pet_edit_detail
        btnEdit.setOnClickListener(v ->
                Navigation.findNavController(v).navigate(R.id.action_profile_pet_detail_to_profile_pet_edit_detail)
        );

        // 3. Chọn Delete Pet -> Xóa và trở về screen profile_pet
        btnDeletePet.setOnClickListener(v -> {
            Toast.makeText(requireContext(), "Pet profile deleted!", Toast.LENGTH_SHORT).show();
            Navigation.findNavController(v).popBackStack();
        });

        return view;
    }
}