package com.example.nt118_group6_24520696_24521137.feature.clinic;

import com.example.nt118_group6_24520696_24521137.R;
import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.example.nt118_group6_24520696_24521137.data.remote.dto.ClinicServiceDto;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.radiobutton.MaterialRadioButton;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class ClinicServiceAdapter extends RecyclerView.Adapter<ClinicServiceAdapter.ServiceViewHolder> {

    public interface OnServiceSelectListener {
        void onServiceSelected(ClinicServiceDto service);
    }

    private List<ClinicServiceDto> serviceList = new ArrayList<>();
    private int selectedPosition = -1;
    private final OnServiceSelectListener listener;

    public ClinicServiceAdapter(OnServiceSelectListener listener) {
        this.listener = listener;
    }

    public void setServices(List<ClinicServiceDto> list) {
        setServicesWithSelection(list, null);
    }

    public void setServicesWithSelection(List<ClinicServiceDto> list, String selectedServiceId) {
        this.serviceList = list != null ? list : new ArrayList<>();
        this.selectedPosition = -1; // Không tự chọn item đầu tiên
        if (selectedServiceId != null) {
            for (int i = 0; i < this.serviceList.size(); i++) {
                if (selectedServiceId.equals(this.serviceList.get(i).getId())) {
                    this.selectedPosition = i;
                    break;
                }
            }
        }
        notifyDataSetChanged();
        if (selectedPosition != -1 && listener != null) {
            listener.onServiceSelected(serviceList.get(selectedPosition));
        }
    }

    public ClinicServiceDto getSelectedService() {
        if (selectedPosition >= 0 && selectedPosition < serviceList.size()) {
            return serviceList.get(selectedPosition);
        }
        return null;
    }

    @NonNull
    @Override
    public ServiceViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_clinic_service, parent, false);
        return new ServiceViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ServiceViewHolder holder, int position) {
        ClinicServiceDto item = serviceList.get(position);
        Context ctx = holder.itemView.getContext();
        boolean isSelected = (position == selectedPosition);

        holder.tvTitle.setText(item.getName());

        if (item.getPrice() != null) {
            holder.tvPrice.setText(String.format(java.util.Locale.US, "$%.2f", item.getPrice()));
        } else {
            holder.tvPrice.setText("$0.00");
        }

        int brandPrimary = ContextCompat.getColor(ctx, R.color.brand_primary);
        int brandTint = ContextCompat.getColor(ctx, R.color.brand_tint);
        int white = ContextCompat.getColor(ctx, R.color.white);
        int strokeMuted = ContextCompat.getColor(ctx, R.color.stroke_muted);
        int txtPrimary = ContextCompat.getColor(ctx, R.color.txt_primary);

        holder.card.setCardBackgroundColor(isSelected ? brandTint : white);
        holder.card.setStrokeColor(isSelected ? brandPrimary : strokeMuted);
        holder.card.setStrokeWidth(isSelected ? 4 : 2);
        holder.tvPrice.setTextColor(isSelected ? brandPrimary : txtPrimary);
        holder.radio.setChecked(isSelected);

        holder.card.setOnClickListener(v -> {
            int prev = selectedPosition;
            selectedPosition = holder.getBindingAdapterPosition();
            if (prev != -1) notifyItemChanged(prev);
            notifyItemChanged(selectedPosition);
            if (listener != null && selectedPosition >= 0 && selectedPosition < serviceList.size()) {
                listener.onServiceSelected(serviceList.get(selectedPosition));
            }
        });
    }

    @Override
    public int getItemCount() {
        return serviceList.size();
    }

    static class ServiceViewHolder extends RecyclerView.ViewHolder {
        MaterialCardView card;
        TextView tvTitle, tvPrice;
        MaterialRadioButton radio;

        public ServiceViewHolder(@NonNull View itemView) {
            super(itemView);
            card = itemView.findViewById(R.id.card_service_item);
            tvTitle = itemView.findViewById(R.id.tv_service_title);
            tvPrice = itemView.findViewById(R.id.tv_service_price);
            radio = itemView.findViewById(R.id.radio_service);
        }
    }
}