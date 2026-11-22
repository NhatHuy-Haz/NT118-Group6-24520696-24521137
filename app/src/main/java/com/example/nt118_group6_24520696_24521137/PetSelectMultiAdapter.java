package com.example.nt118_group6_24520696_24521137;

import android.content.Context;
import android.graphics.Typeface;
import android.util.TypedValue;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.example.nt118_group6_24520696_24521137.data.ImageUtils;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.Pet.PetDto;
import com.google.android.material.card.MaterialCardView;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public class PetSelectMultiAdapter extends RecyclerView.Adapter<PetSelectMultiAdapter.ViewHolder> {

    public interface OnSelectionChangedListener {
        void onSelectionChanged(Set<String> selectedPetIds);
    }

    private List<PetDto> petList = new ArrayList<>();
    private final Set<String> selectedPetIds = new LinkedHashSet<>();
    private final OnSelectionChangedListener listener;

    public PetSelectMultiAdapter(OnSelectionChangedListener listener) {
        this.listener = listener;
    }

    public void setData(List<PetDto> list, Collection<String> initialSelectedIds) {
        this.petList = list != null ? list : new ArrayList<>();
        this.selectedPetIds.clear();
        if (initialSelectedIds != null) {
            this.selectedPetIds.addAll(initialSelectedIds);
        }
        notifyDataSetChanged();
    }

    public Set<String> getSelectedPetIds() {
        return new LinkedHashSet<>(selectedPetIds);
    }

    public void selectPet(String petId) {
        if (petId != null) {
            selectedPetIds.add(petId);
            notifyDataSetChanged();
            if (listener != null) listener.onSelectionChanged(getSelectedPetIds());
        }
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
        PetDto pet = petList.get(position);

        holder.tvName.setText(pet.name == null ? "" : pet.name);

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

        boolean isSelected = pet.id != null && selectedPetIds.contains(pet.id);

        int strokeWidth = (int) TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP,
                isSelected ? 2.5f : 1f,
                context.getResources().getDisplayMetrics()
        );

        holder.cardRoot.setStrokeColor(ContextCompat.getColor(context,
                isSelected ? R.color.brand_primary : R.color.stroke_muted));
        holder.cardRoot.setStrokeWidth(strokeWidth);
        holder.cardRoot.setCardBackgroundColor(ContextCompat.getColor(context,
                isSelected ? R.color.bg_button : R.color.white));

        holder.tvName.setTextColor(ContextCompat.getColor(context,
                isSelected ? R.color.brand_primary : R.color.txt_secondary));
        holder.tvName.setTypeface(null, isSelected ? Typeface.BOLD : Typeface.NORMAL);

        holder.itemView.setOnClickListener(v -> {
            if (pet.id == null) return;
            if (selectedPetIds.contains(pet.id)) {
                selectedPetIds.remove(pet.id);
            } else {
                selectedPetIds.add(pet.id);
            }
            notifyItemChanged(holder.getBindingAdapterPosition());
            if (listener != null) {
                listener.onSelectionChanged(getSelectedPetIds());
            }
        });
    }

    @Override
    public int getItemCount() {
        return petList.size();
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

