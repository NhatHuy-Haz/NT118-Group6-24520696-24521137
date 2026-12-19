package com.example.nt118_group6_24520696_24521137.feature.pet;

import com.example.nt118_group6_24520696_24521137.R;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;
import androidx.recyclerview.widget.RecyclerView;

import com.example.nt118_group6_24520696_24521137.data.remote.dto.Pet.PetDto;
import com.google.android.material.button.MaterialButton;

import com.example.nt118_group6_24520696_24521137.data.repository.*;

import java.util.*;

public class profile_pet extends Fragment {

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState
    ) {
        View view = inflater.inflate(
                R.layout.fragment_profile_pet,
                container,
                false
        );

        MaterialButton btnAddPet = view.findViewById(R.id.btn_add_pet);
        RecyclerView recyclerView = view.findViewById(R.id.recycler_pets);

        // 1. Khởi tạo Adapter và xử lý sự kiện bấm vào 1 con pet bất kỳ trong danh sách
        PetAdapter adapter = new PetAdapter(petId -> {
            Bundle args = new Bundle();
            args.putString("pet_id", petId);

            Navigation.findNavController(view).navigate(
                    R.id.action_profile_pet_to_profile_pet_detail,
                    args
            );
        });

        // Gắn adapter vào RecyclerView
        recyclerView.setAdapter(adapter);

        // 2. Gọi API lấy danh sách thú cưng từ server (Dù có 1, 3 hay bao nhiêu con cũng cân hết)
        new PetRepository(requireContext()).list(x -> {
            if (!isAdded()) return;

            if (x.isSuccess() && x.getData() != null) {
                List<PetDto> petList = x.getData();
                adapter.setPetList(petList);
            }
        });

        // 3. Bấm nút Add Pet -> profile_pet_add
        if (btnAddPet != null) {
            btnAddPet.setOnClickListener(v ->
                    Navigation.findNavController(v).navigate(
                            R.id.action_profile_pet_to_profile_pet_add
                    )
            );
        }

        return view;
    }
}