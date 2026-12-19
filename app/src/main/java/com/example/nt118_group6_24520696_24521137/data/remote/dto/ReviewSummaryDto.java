package com.example.nt118_group6_24520696_24521137.data.remote.dto;

import com.google.gson.annotations.SerializedName;
import java.io.Serializable;
import java.util.Map;

public class ReviewSummaryDto implements Serializable {

    @SerializedName("average_rating")
    public Double average_rating;
    @SerializedName("averageRating")
    public Double averageRating;

    @SerializedName("total_reviews")
    public Integer total_reviews;
    @SerializedName("totalReviews")
    public Integer totalReviews;

    @SerializedName("breakdown")
    public Map<String, StarStat> breakdown;

    public double getAverageRating() {
        if (averageRating != null) return averageRating;
        if (average_rating != null) return average_rating;
        return 0.0;
    }

    public int getTotalReviews() {
        if (totalReviews != null) return totalReviews;
        if (total_reviews != null) return total_reviews;
        return 0;
    }

    public int getPercentage(int star) {
        if (breakdown == null) return 0;
        StarStat stat = breakdown.get(String.valueOf(star));
        if (stat == null) {
            stat = breakdown.get("star" + star);
        }
        return stat != null ? stat.percentage : 0;
    }

    public int getCount(int star) {
        if (breakdown == null) return 0;
        StarStat stat = breakdown.get(String.valueOf(star));
        if (stat == null) {
            stat = breakdown.get("star" + star);
        }
        return stat != null ? stat.count : 0;
    }

    public static class StarStat implements Serializable {
        @SerializedName("count")
        public int count;
        @SerializedName("percentage")
        public int percentage;
    }
}
