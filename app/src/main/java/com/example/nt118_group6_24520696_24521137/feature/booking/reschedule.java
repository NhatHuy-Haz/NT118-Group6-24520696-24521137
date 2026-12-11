package com.example.nt118_group6_24520696_24521137.feature.booking;

import com.example.nt118_group6_24520696_24521137.R;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/**
 * Màn hình Reschedule Appointment
 * Kế thừa toàn bộ logic và giao diện linh hoạt từ booking.java
 */
public class reschedule extends booking {

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_booking, container, false);
    }
}
