package com.example.nt118_group6_24520696_24521137;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.Pet.PetDto;
import com.google.android.material.card.MaterialCardView;

import java.util.ArrayList;
import java.util.List;

public class SelectPetAdapter extends RecyclerView.Adapter<SelectPetAdapter.PetViewHolder> {

    public interface OnPetSelectedListener {
        void onPetSelected(PetDto pet);
    }

    private final List<PetDto> petList = new ArrayList<>();
    private String selectedPetId;
    private final OnPetSelectedListener listener;

    public SelectPetAdapter(OnPetSelectedListener listener) {
        this.listener = listener;
    }

    public void setPets(List<PetDto> pets, String defaultSelectedId) {
        petList.clear();
        if (pets != null) {
            petList.addAll(pets);
        }
        if (defaultSelectedId != null) {
            this.selectedPetId = defaultSelectedId;
        }
        // Không tự động chọn item đầu tiên khi không có defaultSelectedId
        notifyDataSetChanged();
    }

    public List<PetDto> getPets() {
        return petList;
    }

    public void setSelectedPetId(String petId) {
        this.selectedPetId = petId;
        notifyDataSetChanged();
    }

    public String getSelectedPetId() {
        return selectedPetId;
    }

    @NonNull
    @Override
    public PetViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_select_pet, parent, false);
        return new PetViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull PetViewHolder holder, int position) {
        PetDto pet = petList.get(position);
        holder.bind(pet, pet.id != null && pet.id.equals(selectedPetId));
    }

    @Override
    public int getItemCount() {
        return petList.size();
    }

    class PetViewHolder extends RecyclerView.ViewHolder {
        private final MaterialCardView cardPet;
        private final ImageView imgPet;
        private final TextView tvPetName;

        public PetViewHolder(@NonNull View itemView) {
            super(itemView);
            cardPet = itemView.findViewById(R.id.card_pet);
            imgPet = itemView.findViewById(R.id.img_pet);
            tvPetName = itemView.findViewById(R.id.tv_pet_name);
        }

        public void bind(PetDto pet, boolean isSelected) {
            Context context = itemView.getContext();
            tvPetName.setText(pet.name != null ? pet.name : "");

            if (pet.avatar_url != null && !pet.avatar_url.trim().isEmpty()) {
                Glide.with(context)
                        .load(pet.avatar_url)
                        .centerCrop()
                        .placeholder(R.drawable.bg_track_schedule)
                        .into(imgPet);
            } else {
                imgPet.setImageResource(R.drawable.bg_track_schedule);
            }

            int brandPrimary = ContextCompat.getColor(context, R.color.brand_primary);
            int txtPrimary = ContextCompat.getColor(context, R.color.txt_primary);
            int brandTint = ContextCompat.getColor(context, R.color.brand_tint);
            int white = ContextCompat.getColor(context, R.color.white);
            int strokeMuted = ContextCompat.getColor(context, R.color.stroke_muted);

            if (isSelected) {
                cardPet.setCardBackgroundColor(brandTint);
                cardPet.setStrokeColor(brandPrimary);
                cardPet.setStrokeWidth(4);
                tvPetName.setTextColor(brandPrimary);
            } else {
                cardPet.setCardBackgroundColor(white);
                cardPet.setStrokeColor(strokeMuted);
                cardPet.setStrokeWidth(2);
                tvPetName.setTextColor(txtPrimary);
            }

            cardPet.setOnClickListener(v -> {
                selectedPetId = pet.id;
                notifyDataSetChanged();
                if (listener != null) {
                    listener.onPetSelected(pet);
                }
            });
        }
    }
}
