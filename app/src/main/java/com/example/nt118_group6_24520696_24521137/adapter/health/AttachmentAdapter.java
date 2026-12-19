package com.example.nt118_group6_24520696_24521137.adapter.health;

import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.nt118_group6_24520696_24521137.R;
import com.example.nt118_group6_24520696_24521137.model.health.HealthFileHelper;
import com.example.nt118_group6_24520696_24521137.model.health.HealthModels;

import java.util.ArrayList;
import java.util.List;

/** Attachment rows shared by examinations, diagnosis and medications. */
public class AttachmentAdapter extends RecyclerView.Adapter<AttachmentAdapter.AttachmentViewHolder> {

    public interface AttachmentActions {
        void onView(HealthModels.Attachment attachment);

        void onDownload(HealthModels.Attachment attachment);
    }

    private final List<HealthModels.Attachment> attachments = new ArrayList<>();
    private final AttachmentActions actions;

    public AttachmentAdapter(AttachmentActions actions) {
        this.actions = actions;
    }

    public void submit(List<HealthModels.Attachment> items) {
        attachments.clear();
        if (items != null) attachments.addAll(items);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public AttachmentViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_attachment, parent, false);
        return new AttachmentViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull AttachmentViewHolder holder, int position) {
        HealthModels.Attachment attachment = attachments.get(position);
        holder.fileName.setText(TextUtils.isEmpty(attachment.fileName) ? "file" : attachment.fileName);

        if (HealthFileHelper.isImage(attachment)) {
            holder.iconBackground.setBackgroundResource(R.drawable.bg_filetype_image);
            holder.icon.setImageResource(R.drawable.ic_file_image);
        } else {
            holder.iconBackground.setBackgroundResource(R.drawable.bg_filetype_pdf);
            holder.icon.setImageResource(R.drawable.ic_file_pdf);
        }

        holder.view.setOnClickListener(v -> {
            if (actions != null) actions.onView(attachment);
        });
        holder.download.setOnClickListener(v -> {
            if (actions != null) actions.onDownload(attachment);
        });
    }

    @Override
    public int getItemCount() {
        return attachments.size();
    }

    static class AttachmentViewHolder extends RecyclerView.ViewHolder {
        final FrameLayout iconBackground;
        final ImageView icon;
        final TextView fileName;
        final View view;
        final View download;

        AttachmentViewHolder(@NonNull View itemView) {
            super(itemView);
            iconBackground = itemView.findViewById(R.id.icon_file_background);
            icon = itemView.findViewById(R.id.iv_file_icon);
            fileName = itemView.findViewById(R.id.tv_file_name);
            view = itemView.findViewById(R.id.btn_view_file);
            download = itemView.findViewById(R.id.btn_download_file);
        }
    }
}
