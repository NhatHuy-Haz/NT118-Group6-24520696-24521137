package com.example.nt118_group6_24520696_24521137.feature.appointment;

import com.example.nt118_group6_24520696_24521137.R;
import com.example.nt118_group6_24520696_24521137.feature.clinic.ClinicReviewAdapter;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.nt118_group6_24520696_24521137.data.remote.dto.ReviewDto;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.ReviewSummaryDto;
import com.example.nt118_group6_24520696_24521137.data.repository.ClinicRepository;
import com.example.nt118_group6_24520696_24521137.data.repository.Resource;

import java.util.List;
import java.util.Locale;

public class review extends Fragment {

    private String clinicId;
    private String clinicName;

    private TextView tvReviewsTitle;
    private TextView tvScore;

    // Ngôi sao cụm tổng quan
    private final ImageView[] imgSummaryStars = new ImageView[5];

    // 5 Thanh ProgressBar & TextView phần trăm
    private ProgressBar pbStar5, pbStar4, pbStar3, pbStar2, pbStar1;
    private TextView tvPercent5, tvPercent4, tvPercent3, tvPercent2, tvPercent1;

    private RecyclerView rvClinicReviews;
    private TextView tvEmptyReviews;
    private ClinicReviewAdapter reviewAdapter;

    private ClinicRepository clinicRepository;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_review, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        clinicRepository = ClinicRepository.getInstance(requireContext());

        if (getArguments() != null) {
            clinicId = getArguments().getString("clinicId");
            clinicName = getArguments().getString("clinicName");
        }

        // Ánh xạ Header
        tvReviewsTitle = view.findViewById(R.id.tv_reviews_title);
        tvScore = view.findViewById(R.id.tv_score);

        if (clinicName != null && !clinicName.trim().isEmpty()) {
            tvReviewsTitle.setText(clinicName + " Reviews");
        }

        view.findViewById(R.id.card_back).setOnClickListener(v ->
                Navigation.findNavController(view).navigateUp());

        // Ánh xạ 5 sao tổng quan
        imgSummaryStars[0] = view.findViewById(R.id.img_summary_star_1);
        imgSummaryStars[1] = view.findViewById(R.id.img_summary_star_2);
        imgSummaryStars[2] = view.findViewById(R.id.img_summary_star_3);
        imgSummaryStars[3] = view.findViewById(R.id.img_summary_star_4);
        imgSummaryStars[4] = view.findViewById(R.id.img_summary_star_5);

        // Ánh xạ 5 ProgressBar & TextView %
        pbStar5 = view.findViewById(R.id.pb_star_5);
        pbStar4 = view.findViewById(R.id.pb_star_4);
        pbStar3 = view.findViewById(R.id.pb_star_3);
        pbStar2 = view.findViewById(R.id.pb_star_2);
        pbStar1 = view.findViewById(R.id.pb_star_1);

        tvPercent5 = view.findViewById(R.id.tv_percent_5);
        tvPercent4 = view.findViewById(R.id.tv_percent_4);
        tvPercent3 = view.findViewById(R.id.tv_percent_3);
        tvPercent2 = view.findViewById(R.id.tv_percent_2);
        tvPercent1 = view.findViewById(R.id.tv_percent_1);

        // Ánh xạ RecyclerView danh sách đánh giá
        rvClinicReviews = view.findViewById(R.id.rv_clinic_reviews);
        tvEmptyReviews = view.findViewById(R.id.tv_empty_reviews);
        reviewAdapter = new ClinicReviewAdapter();
        if (rvClinicReviews != null) {
            rvClinicReviews.setLayoutManager(new LinearLayoutManager(requireContext()));
            rvClinicReviews.setNestedScrollingEnabled(false);
            rvClinicReviews.setAdapter(reviewAdapter);
        }

        if (clinicId != null && !clinicId.isEmpty()) {
            loadClinicReviews(clinicId);
        }
    }

    private void loadClinicReviews(String id) {
        clinicRepository.listClinicReviews(id, result -> {
            if (!isAdded()) return;

            if (result.getStatus() == Resource.Status.SUCCESS) {
                List<ReviewDto> reviews = result.getData();
                ReviewSummaryDto summary = result.getSummary();
                bindReviewsAndSummary(summary, reviews);
            } else if (result.getStatus() == Resource.Status.ERROR) {
                Toast.makeText(requireContext(), result.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void bindReviewsAndSummary(@Nullable ReviewSummaryDto summary, @Nullable List<ReviewDto> reviews) {
        double avgRating = 0.0;
        int listSize = reviews != null ? reviews.size() : 0;

        if (summary != null && summary.getTotalReviews() == listSize && listSize > 0) {
            avgRating = summary.getAverageRating();

            // Cập nhật 5 ProgressBar và nhãn % từ summary đồng bộ
            updateProgressBar(pbStar5, tvPercent5, summary.getPercentage(5));
            updateProgressBar(pbStar4, tvPercent4, summary.getPercentage(4));
            updateProgressBar(pbStar3, tvPercent3, summary.getPercentage(3));
            updateProgressBar(pbStar2, tvPercent2, summary.getPercentage(2));
            updateProgressBar(pbStar1, tvPercent1, summary.getPercentage(1));
        } else if (reviews != null && !reviews.isEmpty()) {
            // Tính trực tiếp từ toàn bộ danh sách hiển thị để đảm bảo khớp 100%
            int[] counts = new int[6];
            double sum = 0;
            for (ReviewDto r : reviews) {
                int s = Math.min(5, Math.max(1, r.getRating()));
                counts[s]++;
                sum += r.getRating();
            }
            avgRating = Math.round((sum / reviews.size()) * 10.0) / 10.0;
            for (int s = 5; s >= 1; s--) {
                int pct = Math.round(((float) counts[s] / reviews.size()) * 100);
                if (s == 5) updateProgressBar(pbStar5, tvPercent5, pct);
                else if (s == 4) updateProgressBar(pbStar4, tvPercent4, pct);
                else if (s == 3) updateProgressBar(pbStar3, tvPercent3, pct);
                else if (s == 2) updateProgressBar(pbStar2, tvPercent2, pct);
                else updateProgressBar(pbStar1, tvPercent1, pct);
            }
        } else {
            updateProgressBar(pbStar5, tvPercent5, 0);
            updateProgressBar(pbStar4, tvPercent4, 0);
            updateProgressBar(pbStar3, tvPercent3, 0);
            updateProgressBar(pbStar2, tvPercent2, 0);
            updateProgressBar(pbStar1, tvPercent1, 0);
        }

        // Cập nhật điểm số trung bình (ví dụ: 4.7)
        if (tvScore != null) {
            tvScore.setText(String.format(Locale.US, "%.1f", avgRating));
        }

        // Cập nhật cụm sao tổng quan dưới điểm số
        updateStarsDisplay(imgSummaryStars, avgRating);

        // Hiển thị toàn bộ danh sách đánh giá (sắp xếp mới nhất lên trên)
        if (reviews == null || reviews.isEmpty()) {
            if (rvClinicReviews != null) rvClinicReviews.setVisibility(View.GONE);
            if (tvEmptyReviews != null) tvEmptyReviews.setVisibility(View.VISIBLE);
        } else {
            if (tvEmptyReviews != null) tvEmptyReviews.setVisibility(View.GONE);
            if (rvClinicReviews != null) rvClinicReviews.setVisibility(View.VISIBLE);
            reviewAdapter.setReviews(reviews);
        }
    }

    private void updateProgressBar(@Nullable ProgressBar pb, @Nullable TextView tv, int percent) {
        if (pb != null) {
            pb.setProgress(percent);
        }
        if (tv != null) {
            tv.setText(percent + "%");
        }
    }

    private void updateStarsDisplay(ImageView[] starViews, double rating) {
        int filledCount = (int) Math.round(rating);
        for (int i = 0; i < starViews.length; i++) {
            if (starViews[i] == null) continue;
            if (i < filledCount) {
                starViews[i].setImageResource(R.drawable.ic_star_coral_filled);
            } else {
                starViews[i].setImageResource(R.drawable.ic_star_gray_filled);
            }
        }
    }
}
