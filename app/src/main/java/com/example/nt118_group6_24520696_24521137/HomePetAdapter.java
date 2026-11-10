package com.example.nt118_group6_24520696_24521137;

import android.content.Context;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.example.nt118_group6_24520696_24521137.data.ImageUtils;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.PetDto;
import com.google.android.material.card.MaterialCardView;

import java.util.ArrayList;
import java.util.List;

public class HomePetAdapter extends RecyclerView.Adapter<HomePetAdapter.ViewHolder> {

    private List<PetDto> petList = new ArrayList<>();
    private String selectedPetId = null;
    private boolean includeAllOption = true; // Có hiển thị thẻ "All" đầu tiên không
    private final OnPetSelectListener listener;

    public interface OnPetSelectListener {
        void onPetSelected(String petId); // truyền null nếu chọn "All"
    }

    public HomePetAdapter(boolean includeAllOption, OnPetSelectListener listener) {
        this.includeAllOption = includeAllOption;
        this.listener = listener;
    }

    public void setData(List<PetDto> list, String selectedId) {
        this.petList = list != null ? list : new ArrayList<>();
        this.selectedPetId = selectedId;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_home_pet, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Context context = holder.itemView.getContext();
        int primaryColor = ContextCompat.getColor(context, R.color.brand_primary);
        int mutedColor = ContextCompat.getColor(context, R.color.stroke_muted);

        boolean isAllItem = includeAllOption && position == 0;

        if (isAllItem) {
            holder.tvName.setText("All");

            // Ẩn khung chứa avatar đối với thẻ "All" để chỉ hiện mỗi chữ
            if (holder.imgAvatar != null && holder.imgAvatar.getParent() instanceof View) {
                View avatarContainer = (View) holder.imgAvatar.getParent();
                avatarContainer.setVisibility(View.GONE);
            }

            boolean isSelected = (selectedPetId == null);
            holder.cardRoot.setStrokeColor(isSelected ? primaryColor : mutedColor);
            holder.cardRoot.setStrokeWidth(isSelected ? 4 : 1);

            holder.itemView.setOnClickListener(v -> {
                selectedPetId = null;
                notifyDataSetChanged();
                if (listener != null) listener.onPetSelected(null);
            });
        } else {
            int petIndex = includeAllOption ? position - 1 : position;
            PetDto pet = petList.get(petIndex);

            holder.tvName.setText(pet.name);

            // Hiện lại khung chứa avatar cho các thẻ pet thật bên dưới
            if (holder.imgAvatar != null && holder.imgAvatar.getParent() instanceof View) {
                View avatarContainer = (View) holder.imgAvatar.getParent();
                avatarContainer.setVisibility(View.VISIBLE);
            }
            holder.imgAvatar.setScaleType(ImageView.ScaleType.CENTER_CROP);

            String avatarUrl = pet.avatar_url;
            if (avatarUrl != null && !avatarUrl.startsWith("http")) {
                avatarUrl = "http://48.193.45.184" + avatarUrl;
            }
            ImageUtils.loadAvatar(context, holder.imgAvatar, avatarUrl, R.drawable.avatar_default);

            boolean isSelected = (pet.id != null && pet.id.equals(selectedPetId));
            holder.cardRoot.setStrokeColor(isSelected ? primaryColor : mutedColor);
            holder.cardRoot.setStrokeWidth(isSelected ? 4 : 1);

            holder.itemView.setOnClickListener(v -> {
                selectedPetId = pet.id;
                notifyDataSetChanged();
                if (listener != null) listener.onPetSelected(pet.id);
            });
        }
    }

    @Override
    public int getItemCount() {
        return includeAllOption ? petList.size() + 1 : petList.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        MaterialCardView cardRoot;
        ImageView imgAvatar;
        TextView tvName;

        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            cardRoot = (MaterialCardView) itemView;
            imgAvatar = itemView.findViewById(R.id.img_pet_avatar);
            tvName = itemView.findViewById(R.id.tv_pet_name);
        }
    }
}