package com.example.nt118_group6_24520696_24521137.data.remote.dto;

import com.google.gson.annotations.SerializedName;
import java.io.Serializable;

public class OpeningHourDto implements Serializable {
    public String id;

    @SerializedName("day_of_week")
    public int dayOfWeek; // 0 = Sun, 1 = Mon, ..., 6 = Sat

    @SerializedName("open_time")
    public String openTime;

    @SerializedName("close_time")
    public String closeTime;

    @SerializedName("break_start")
    public String breakStart;

    @SerializedName("break_end")
    public String breakEnd;

    @SerializedName("is_closed")
    public boolean isClosed;

    public String getId() {
        return id;
    }

    public int getDayOfWeek() {
        return dayOfWeek;
    }

    public String getOpenTime() {
        return openTime;
    }

    public String getCloseTime() {
        return closeTime;
    }

    public String getBreakStart() {
        return breakStart;
    }

    public String getBreakEnd() {
        return breakEnd;
    }

    public boolean isClosed() {
        return isClosed;
    }
}
