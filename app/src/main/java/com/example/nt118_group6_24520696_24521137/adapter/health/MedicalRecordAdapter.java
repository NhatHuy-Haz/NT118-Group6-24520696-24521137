package com.example.nt118_group6_24520696_24521137.adapter.health;

import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.nt118_group6_24520696_24521137.R;
import com.example.nt118_group6_24520696_24521137.model.health.HealthDateHelper;
import com.example.nt118_group6_24520696_24521137.model.health.HealthModels;

import java.util.ArrayList;
import java.util.List;

/** Dynamic medical-history cards used by the Medical History screen. */
public class MedicalRecordAdapter
        extends RecyclerView.Adapter<MedicalRecordAdapter.RecordViewHolder> {

    public interface OnRecordClickListener {
        void onRecordClick(HealthModels.MedicalRecord record);
    }

    private final List<HealthModels.MedicalRecord> records = new ArrayList<>();
    private final OnRecordClickListener listener;

    public MedicalRecordAdapter(OnRecordClickListener listener) {
        this.listener = listener;
    }

    public void submit(List<HealthModels.MedicalRecord> items) {
        records.clear();
        if (items != null) records.addAll(items);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public RecordViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_medical_record, parent, false);
        return new RecordViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull RecordViewHolder holder, int position) {
        HealthModels.MedicalRecord record = records.get(position);
        holder.date.setText(HealthDateHelper.format(record.visitDate));
        holder.clinic.setText(TextUtils.isEmpty(record.clinicName)
                ? holder.itemView.getContext().getString(R.string.health_records_title)
                : record.clinicName);
        holder.address.setText(record.clinicAddress);
        holder.address.setVisibility(TextUtils.isEmpty(record.clinicAddress) ? View.GONE : View.VISIBLE);
        String treatment = TextUtils.isEmpty(record.treatment) ? record.notes : record.treatment;
        holder.treatment.setText(TextUtils.isEmpty(treatment) ? "-" : treatment);

        View.OnClickListener click = v -> {
            if (listener != null) listener.onRecordClick(record);
        };
        holder.itemView.setOnClickListener(click);
        holder.openRecord.setOnClickListener(click);
    }

    @Override
    public int getItemCount() {
        return records.size();
    }

    static class RecordViewHolder extends RecyclerView.ViewHolder {
        final TextView date;
        final TextView clinic;
        final TextView address;
        final TextView treatment;
        final View openRecord;

        RecordViewHolder(@NonNull View itemView) {
            super(itemView);
            date = itemView.findViewById(R.id.tv_record_date);
            clinic = itemView.findViewById(R.id.tv_clinic_name);
            address = itemView.findViewById(R.id.tv_clinic_address);
            treatment = itemView.findViewById(R.id.tv_treatment);
            openRecord = itemView.findViewById(R.id.btn_open_record);
        }
    }
}
