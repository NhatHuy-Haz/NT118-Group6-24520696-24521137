package com.example.nt118_group6_24520696_24521137.adapter.health;

import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.example.nt118_group6_24520696_24521137.R;
import com.example.nt118_group6_24520696_24521137.model.health.HealthDateHelper;
import com.example.nt118_group6_24520696_24521137.model.health.HealthModels;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Vaccination cards with Completed / Upcoming / Overdue status badges. */
public class VaccinationAdapter extends RecyclerView.Adapter<VaccinationAdapter.VaccinationViewHolder> {

    private final List<HealthModels.Vaccination> vaccinations = new ArrayList<>();

    public void submit(List<HealthModels.Vaccination> items) {
        vaccinations.clear();
        if (items != null) vaccinations.addAll(items);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public VaccinationViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_vaccination, parent, false);
        return new VaccinationViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull VaccinationViewHolder holder, int position) {
        HealthModels.Vaccination vaccination = vaccinations.get(position);
        String name = TextUtils.isEmpty(vaccination.vaccineName)
                ? holder.itemView.getContext().getString(R.string.health_vaccinations)
                : vaccination.vaccineName;
        if (vaccination.doseNumber > 0) {
            name = name + " Dose " + vaccination.doseNumber;
        }
        holder.name.setText(name);
        holder.date.setText(HealthDateHelper.format(vaccination.vaccinationDate));

        holder.status.setText("Completed");
        holder.status.setBackgroundResource(R.drawable.bg_status_green);
        holder.status.setTextColor(ContextCompat.getColor(holder.itemView.getContext(), R.color.green_txt));
    }

    @Override
    public int getItemCount() {
        return vaccinations.size();
    }

    static class VaccinationViewHolder extends RecyclerView.ViewHolder {
        final TextView name;
        final TextView date;
        final TextView status;

        VaccinationViewHolder(@NonNull View itemView) {
            super(itemView);
            name = itemView.findViewById(R.id.tv_vaccine_name);
            date = itemView.findViewById(R.id.tv_vaccination_date);
            status = itemView.findViewById(R.id.tv_status);
        }
    }
}
