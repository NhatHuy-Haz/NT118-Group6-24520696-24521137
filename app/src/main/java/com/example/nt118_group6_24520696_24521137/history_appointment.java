package com.example.nt118_group6_24520696_24521137;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;

public class history_appointment extends Fragment {

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_history_appointment, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        view.findViewById(R.id.card_back).setOnClickListener(v ->
                Navigation.findNavController(view).navigateUp());

        view.findViewById(R.id.tab_upcoming).setOnClickListener(v ->
                Navigation.findNavController(view).navigate(R.id.action_history_appointment_to_upcoming_appointment));

        View.OnClickListener toBookingListener = v ->
                Navigation.findNavController(view).navigate(R.id.action_history_appointment_to_booking);

        view.findViewById(R.id.btn_book_new).setOnClickListener(toBookingListener);
        view.findViewById(R.id.btn_rebook_completed).setOnClickListener(toBookingListener);
        view.findViewById(R.id.btn_rebook_cancelled).setOnClickListener(toBookingListener);

        view.findViewById(R.id.btn_review_completed).setOnClickListener(v ->
                Navigation.findNavController(view).navigate(R.id.action_history_appointment_to_review));
    }
}