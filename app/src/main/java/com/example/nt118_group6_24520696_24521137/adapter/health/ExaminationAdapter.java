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
import com.example.nt118_group6_24520696_24521137.model.health.HealthDateHelper;
import com.example.nt118_group6_24520696_24521137.model.health.HealthModels;

import java.util.ArrayList;
import java.util.List;

/** Examination cards on the Test tab, each with its own test-result attachments. */
public class ExaminationAdapter extends RecyclerView.Adapter<ExaminationAdapter.ExaminationViewHolder> {

    private final List<HealthModels.Examination> examinations = new ArrayList<>();
    private final AttachmentAdapter.AttachmentActions attachmentActions;

    public ExaminationAdapter(AttachmentAdapter.AttachmentActions attachmentActions) {
        this.attachmentActions = attachmentActions;
    }

    public void submit(List<HealthModels.Examination> items) {
        examinations.clear();
        if (items != null) examinations.addAll(items);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ExaminationViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_examination_card, parent, false);
        return new ExaminationViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ExaminationViewHolder holder, int position) {
        HealthModels.Examination examination = examinations.get(position);
        holder.date.setText(HealthDateHelper.format(examination.testDate));
        String condition = TextUtils.isEmpty(examination.resultSummary)
                ? examination.testName : examination.resultSummary;
        holder.condition.setText(TextUtils.isEmpty(condition) ? "-" : condition);

        AttachmentAdapter adapter = new AttachmentAdapter(attachmentActions);
        adapter.submit(examination.attachments);
        holder.attachments.setLayoutManager(new LinearLayoutManager(holder.itemView.getContext()));
        holder.attachments.setAdapter(adapter);
    }

    @Override
    public int getItemCount() {
        return examinations.size();
    }

    static class ExaminationViewHolder extends RecyclerView.ViewHolder {
        final TextView date;
        final TextView condition;
        final RecyclerView attachments;

        ExaminationViewHolder(@NonNull View itemView) {
            super(itemView);
            date = itemView.findViewById(R.id.tv_exam_date);
            condition = itemView.findViewById(R.id.tv_condition);
            attachments = itemView.findViewById(R.id.recycler_attachments);
        }
    }
}
