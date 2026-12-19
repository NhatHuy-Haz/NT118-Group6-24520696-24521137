package com.example.nt118_group6_24520696_24521137.feature.clinic;

import com.example.nt118_group6_24520696_24521137.R;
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
import com.example.nt118_group6_24520696_24521137.data.ImageUtils;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.ClinicDto;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class ClinicAdapter extends RecyclerView.Adapter<ClinicAdapter.ClinicViewHolder> {

    public interface OnClinicClickListener {
        void onClinicClick(ClinicDto clinic);
    }

    private List<ClinicDto> clinicList = new ArrayList<>();
    private final OnClinicClickListener listener;

    public ClinicAdapter(OnClinicClickListener listener) {
        this.listener = listener;
    }

    public void setClinics(List<ClinicDto> list) {
        this.clinicList = list != null ? list : new ArrayList<>();
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ClinicViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_clinic, parent, false);
        return new ClinicViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ClinicViewHolder holder, int position) {
        ClinicDto clinic = clinicList.get(position);
        Context context = holder.itemView.getContext();

        holder.tvName.setText(clinic.getName() != null ? clinic.getName() : "");

        if (clinic.getRating() != null) {
            holder.tvRating.setText(String.format(Locale.getDefault(), "%.1f", clinic.getRating()));
        } else {
            holder.tvRating.setText("5.0");
        }

        if (clinic.getDistanceKm() != null) {
            holder.tvDistance.setText(String.format(Locale.getDefault(), "%.1f km away", clinic.getDistanceKm()));
        } else if (clinic.getAddress() != null && !clinic.getAddress().isEmpty()) {
            holder.tvDistance.setText(clinic.getAddress());
        } else {
            holder.tvDistance.setText("");
        }

        if (clinic.isOpen()) {
            holder.tvStatus.setText("OPEN");
            holder.tvStatus.setBackgroundResource(R.drawable.bg_status_green);
            holder.tvStatus.setTextColor(ContextCompat.getColor(context, R.color.green_txt));
        } else {
            holder.tvStatus.setText("CLOSED");
            holder.tvStatus.setBackgroundResource(R.drawable.bg_status_red);
            holder.tvStatus.setTextColor(ContextCompat.getColor(context, R.color.red_txt));
        }

        if (clinic.getAvatarUrl() != null && !clinic.getAvatarUrl().trim().isEmpty()) {
            Glide.with(context)
                    .load(ImageUtils.fullUrl(clinic.getAvatarUrl().trim()))
                    .centerCrop()
                    .into(holder.imgClinic);
        } else {
            holder.imgClinic.setBackgroundColor(ContextCompat.getColor(context, R.color.bg_main));
        }

        holder.itemView.setOnClickListener(v -> {
            if (listener != null) {
                listener.onClinicClick(clinic);
            }
        });
    }

    @Override
    public int getItemCount() {
        return clinicList.size();
    }

    static class ClinicViewHolder extends RecyclerView.ViewHolder {
        ImageView imgClinic;
        TextView tvName, tvRating, tvDistance, tvStatus;

        public ClinicViewHolder(@NonNull View itemView) {
            super(itemView);
            imgClinic = itemView.findViewById(R.id.img_clinic);
            tvName = itemView.findViewById(R.id.tv_clinic_name);
            tvRating = itemView.findViewById(R.id.tv_rating);
            tvDistance = itemView.findViewById(R.id.tv_distance);
            tvStatus = itemView.findViewById(R.id.tv_status);
        }
    }
}
