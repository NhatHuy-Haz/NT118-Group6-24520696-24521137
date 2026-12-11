package com.example.nt118_group6_24520696_24521137.feature.clinic;

import com.example.nt118_group6_24520696_24521137.R;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.example.nt118_group6_24520696_24521137.data.ImageUtils;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.ReviewDto;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class ClinicReviewAdapter extends RecyclerView.Adapter<ClinicReviewAdapter.ReviewViewHolder> {

    private final List<ReviewDto> reviews = new ArrayList<>();

    public void setReviews(List<ReviewDto> list) {
        reviews.clear();
        if (list != null) {
            reviews.addAll(list);
            // Sắp xếp đánh giá mới nhất lên trên cùng
            Collections.sort(reviews, (a, b) -> {
                Date da = parseDate(a != null ? a.getCreatedAt() : null);
                Date db = parseDate(b != null ? b.getCreatedAt() : null);
                if (da != null && db != null) {
                    return db.compareTo(da);
                }
                String sa = a != null && a.getCreatedAt() != null ? a.getCreatedAt() : "";
                String sb = b != null && b.getCreatedAt() != null ? b.getCreatedAt() : "";
                return sb.compareTo(sa);
            });
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ReviewViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_clinic_review, parent, false);
        return new ReviewViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ReviewViewHolder holder, int position) {
        ReviewDto item = reviews.get(position);
        holder.tvReviewerName.setText(item.getUserName());
        holder.tvReviewTime.setText(formatRelativeTime(item.getCreatedAt()));
        holder.tvReviewComment.setText(item.getComment() != null ? item.getComment() : "");

        int filled = Math.min(5, Math.max(0, item.getRating()));
        for (int i = 0; i < holder.stars.length; i++) {
            if (holder.stars[i] != null) {
                holder.stars[i].setImageResource(
                        i < filled ? R.drawable.ic_star_coral_filled : R.drawable.ic_star_gray_filled
                );
            }
        }

        String avatar = item.getUserAvatarUrl();
        if (avatar != null && !avatar.trim().isEmpty()) {
            Glide.with(holder.itemView.getContext())
                    .load(ImageUtils.fullUrl(avatar.trim()))
                    .circleCrop()
                    .placeholder(R.drawable.bg_track_schedule)
                    .error(R.drawable.bg_track_schedule)
                    .into(holder.imgAvatar);
        } else {
            Glide.with(holder.imgAvatar).clear(holder.imgAvatar);
            holder.imgAvatar.setImageResource(R.drawable.bg_track_schedule);
        }
    }

    @Override
    public int getItemCount() {
        return reviews.size();
    }

    static class ReviewViewHolder extends RecyclerView.ViewHolder {
        final ImageView imgAvatar;
        final TextView tvReviewerName;
        final TextView tvReviewTime;
        final TextView tvReviewComment;
        final ImageView[] stars = new ImageView[5];

        ReviewViewHolder(@NonNull View itemView) {
            super(itemView);
            imgAvatar = itemView.findViewById(R.id.img_reviewer_avatar);
            tvReviewerName = itemView.findViewById(R.id.tv_reviewer_name);
            tvReviewTime = itemView.findViewById(R.id.tv_review_time);
            tvReviewComment = itemView.findViewById(R.id.tv_review_comment);
            stars[0] = itemView.findViewById(R.id.img_star_1);
            stars[1] = itemView.findViewById(R.id.img_star_2);
            stars[2] = itemView.findViewById(R.id.img_star_3);
            stars[3] = itemView.findViewById(R.id.img_star_4);
            stars[4] = itemView.findViewById(R.id.img_star_5);
        }
    }

    private static Date parseDate(String dateStr) {
        if (dateStr == null || dateStr.trim().isEmpty()) return null;
        try {
            SimpleDateFormat sdf;
            if (dateStr.contains("T")) {
                sdf = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US);
            } else {
                sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US);
            }
            return sdf.parse(dateStr);
        } catch (Exception ignored) {
            return null;
        }
    }

    private static String formatRelativeTime(String dateStr) {
        Date date = parseDate(dateStr);
        if (date != null) {
            long diff = System.currentTimeMillis() - date.getTime();
            long minutes = diff / (60 * 1000);
            long hours = diff / (60 * 60 * 1000);
            long days = diff / (24 * 60 * 60 * 1000);

            if (minutes < 5) return "Just now";
            if (hours < 1) return minutes + "m ago";
            if (hours < 24) return hours + "h ago";
            if (days < 7) return days + "d ago";
            return new SimpleDateFormat("MMM d, yyyy", Locale.US).format(date);
        }
        return "Recently";
    }
}
