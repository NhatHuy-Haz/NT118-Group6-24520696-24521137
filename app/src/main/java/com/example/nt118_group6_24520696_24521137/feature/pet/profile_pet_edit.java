
package com.example.nt118_group6_24520696_24521137.feature.pet;

import com.example.nt118_group6_24520696_24521137.R;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;

import com.example.nt118_group6_24520696_24521137.data.remote.dto.Pet.AllergyDto;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.Pet.PetDto;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;

import com.example.nt118_group6_24520696_24521137.data.DateUtils;
import com.example.nt118_group6_24520696_24521137.data.repository.*;

import com.example.nt118_group6_24520696_24521137.data.ImageUtils;

public class profile_pet_edit extends Fragment {

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState
    ) {
        View view = inflater.inflate(
                R.layout.fragment_profile_pet_edit,
                container,
                false
        );

        String petId = getArguments() == null
                ? null
                : getArguments().getString("pet_id");

        MaterialCardView cardBack = view.findViewById(R.id.card_back);
        MaterialButton btnEdit = view.findViewById(R.id.btn_edit);
        MaterialButton btnDeletePet = view.findViewById(R.id.btn_delete_pet);

        // 1. Mũi tên Back -> Quay về profile_pet
        cardBack.setOnClickListener(v ->
                Navigation.findNavController(v).popBackStack()
        );

        // 2. Chọn Edit -> Chuyển sang profile_pet_edit_detail
        btnEdit.setOnClickListener(v -> {
            Bundle args = new Bundle();
            args.putString("pet_id", petId);

            Navigation.findNavController(v).navigate(
                    R.id.action_profile_pet_detail_to_profile_pet_edit_detail,
                    args
            );
        });

        // 3. Chọn Delete Pet -> Xóa và trở về screen profile_pet
        btnDeletePet.setOnClickListener(v -> {
            if (petId == null) return;

            new androidx.appcompat.app.AlertDialog.Builder(requireContext())
                    .setTitle("Delete pet")
                    .setMessage("Delete this pet profile?")
                    .setNegativeButton("Cancel", null)
                    .setPositiveButton("Delete", (dialog, which) -> {
                        btnDeletePet.setEnabled(false);

                        new PetRepository(requireContext()).delete(petId, x -> {
                            if (!isAdded()) return;

                            btnDeletePet.setEnabled(true);

                            if (x.isSuccess()) {
                                Toast.makeText(
                                        requireContext(),
                                        "Pet profile deleted!",
                                        Toast.LENGTH_SHORT
                                ).show();

                                Navigation.findNavController(v).popBackStack();

                            } else {
                                Toast.makeText(
                                        requireContext(),
                                        x.getMessage(),
                                        Toast.LENGTH_LONG
                                ).show();
                            }
                        });
                    })
                    .show();
        });

        return view;
    }

    @Override public void onResume() {
        super.onResume();
        View view = requireView();
        String petId = getArguments() == null ? null : getArguments().getString("pet_id");
        TextView n = view.findViewById(R.id.tv_pet_name);
        TextView s = view.findViewById(R.id.tv_pet_subtitle);
        TextView w = view.findViewById(R.id.tv_metric_weight_value);
        TextView age = view.findViewById(R.id.tv_metric_age_value);
        TextView visit = view.findViewById(R.id.tv_last_visit_value);
        TextView allergies = view.findViewById(R.id.tv_allergies_value);

        ImageView a = view.findViewById(R.id.img_pet_avatar);

        allergies.setText("Loading...");

        if (petId != null) {
            new PetRepository(requireContext()).get(petId, x -> {
                if (getView() != view || !x.isSuccess() || x.getData() == null) {
                    if (getView() == view) {
                        Toast.makeText(
                                requireContext(),
                                x.getMessage() == null
                                        ? "Unable to load pet"
                                        : x.getMessage(),
                                Toast.LENGTH_LONG
                        ).show();
                    }
                    return;
                }

                PetDto p = x.getData();

                n.setText(p.getName());

                s.setText(
                        (p.getBreed() == null ? "" : p.getBreed() + " - ")
                                + (p.getGender() == null ? "" : p.getGender())
                );

                w.setText(
                        p.weight_kg == null
                                ? "Not set"
                                : p.weight_kg + " kg"
                );

                age.setText(DateUtils.age(p.date_of_birth));
                visit.setText(DateUtils.display(p.effective_last_vet_visit_date));

                ImageUtils.loadAvatar(this, a, p.avatar_url);

                new PetRepository(requireContext()).allergies(petId, ar -> {
                    if (getView() != view) return;

                    if (ar.isSuccess()
                            && ar.getData() != null
                            && !ar.getData().isEmpty()) {

                        StringBuilder b = new StringBuilder();

                        for (AllergyDto allergy : ar.getData()) {
                            if (b.length() > 0) {
                                b.append(", ");
                            }

                            b.append(allergy.allergen);
                        }

                        allergies.setText(b.toString());

                    } else {
                        allergies.setText("None");

                        if (ar.isError()) {
                            Toast.makeText(
                                    requireContext(),
                                    ar.getMessage(),
                                    Toast.LENGTH_LONG
                            ).show();
                        }
                    }
                });
            });
        }

    }
}
