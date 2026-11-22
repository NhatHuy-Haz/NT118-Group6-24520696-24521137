package com.example.nt118_group6_24520696_24521137;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.nt118_group6_24520696_24521137.data.ImageUtils;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.Pet.PetDto;

import java.util.ArrayList;
import java.util.List;

public class PetAdapter extends RecyclerView.Adapter<PetAdapter.PetViewHolder> {

    private List<PetDto> petList = new ArrayList<>();
    private final OnPetClickListener listener;

    public interface OnPetClickListener {
        void onPetClick(String petId);
    }

    public PetAdapter(OnPetClickListener listener) {
        this.listener = listener;
    }

    public void setPetList(List<PetDto> list) {
        this.petList = list != null ? list : new ArrayList<>();
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public PetViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_pet, parent, false);
        return new PetViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull PetViewHolder holder, int position) {
        PetDto pet = petList.get(position);
        holder.tvName.setText(pet.getName());
        holder.tvBreed.setText(pet.getBreed());

        // Xử lý chuẩn hóa URL ảnh
        String avatarUrl = pet.avatar_url;
        if (avatarUrl != null && !avatarUrl.trim().isEmpty()) {
            if (!avatarUrl.startsWith("http")) {
                avatarUrl = "http://48.193.45.184" + avatarUrl;
            }
        }


        ImageUtils.loadAvatar(holder.itemView.getContext(), holder.imgAvatar, avatarUrl);

        // Bấm vào thẻ pet để xem chi tiết
        holder.itemView.setOnClickListener(v -> {
            if (listener != null) {
                listener.onPetClick(pet.getId());
            }
        });
    }

    @Override
    public int getItemCount() {
        return petList.size();
    }

    static class PetViewHolder extends RecyclerView.ViewHolder {
        ImageView imgAvatar;
        TextView tvName, tvBreed;

        public PetViewHolder(@NonNull View itemView) {
            super(itemView);
            imgAvatar = itemView.findViewById(R.id.img_pet_avatar);
            tvName = itemView.findViewById(R.id.tv_pet_name);
            tvBreed = itemView.findViewById(R.id.tv_pet_breed);
        }
    }
}