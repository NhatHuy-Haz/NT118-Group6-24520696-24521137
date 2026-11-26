package com.example.nt118_group6_24520696_24521137.adapter.health;

import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.nt118_group6_24520696_24521137.R;
import com.example.nt118_group6_24520696_24521137.model.health.HealthModels;

import java.util.ArrayList;
import java.util.List;

/** Medication cards on the Final Diagnosis tab, including prescription attachments. */
public class MedicationAdapter extends RecyclerView.Adapter<MedicationAdapter.MedicationViewHolder> {

    private final List<HealthModels.Medication> medications = new ArrayList<>();
    private final AttachmentAdapter.AttachmentActions attachmentActions;

    public MedicationAdapter(AttachmentAdapter.AttachmentActions attachmentActions) {
        this.attachmentActions = attachmentActions;
    }

    public void submit(List<HealthModels.Medication> items) {
        medications.clear();
        if (items != null) medications.addAll(items);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public MedicationViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_medication_card, parent, false);
        return new MedicationViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull MedicationViewHolder holder, int position) {
        HealthModels.Medication medication = medications.get(position);
        holder.name.setText(TextUtils.isEmpty(medication.medicationName)
                ? holder.itemView.getContext().getString(R.string.health_medications)
                : medication.medicationName);

        StringBuilder detail = new StringBuilder();
        if (!TextUtils.isEmpty(medication.dosage)) detail.append(medication.dosage);
        if (!TextUtils.isEmpty(medication.frequency)) {
            if (detail.length() > 0) detail.append(" \u2022 ");
            detail.append(medication.frequency);
        }
        if (medication.durationDays > 0) {
            if (detail.length() > 0) detail.append(" \u2022 ");
            detail.append(medication.durationDays).append(" days");
        }
        holder.detail.setText(detail.toString());
        holder.detail.setVisibility(detail.length() == 0 ? View.GONE : View.VISIBLE);
        holder.instructions.setText(medication.instructions);
        holder.instructions.setVisibility(
                TextUtils.isEmpty(medication.instructions) ? View.GONE : View.VISIBLE);

        AttachmentAdapter adapter = new AttachmentAdapter(attachmentActions);
        adapter.submit(medication.attachments);
        holder.attachments.setLayoutManager(new LinearLayoutManager(holder.itemView.getContext()));
        holder.attachments.setAdapter(adapter);
    }

    @Override
    public int getItemCount() {
        return medications.size();
    }

    static class MedicationViewHolder extends RecyclerView.ViewHolder {
        final TextView name;
        final TextView detail;
        final TextView instructions;
        final RecyclerView attachments;

        MedicationViewHolder(@NonNull View itemView) {
            super(itemView);
            name = itemView.findViewById(R.id.tv_medication_name);
            detail = itemView.findViewById(R.id.tv_medication_detail);
            instructions = itemView.findViewById(R.id.tv_instructions);
            attachments = itemView.findViewById(R.id.recycler_attachments);
        }
    }
}
