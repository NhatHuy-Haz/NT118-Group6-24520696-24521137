package com.example.nt118_group6_24520696_24521137.feature.appointment;

import com.example.nt118_group6_24520696_24521137.R;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;
import androidx.recyclerview.widget.RecyclerView;

import com.example.nt118_group6_24520696_24521137.data.remote.dto.AppointmentDto;
import com.example.nt118_group6_24520696_24521137.data.repository.AppointmentRepository;

public class history_appointment extends Fragment implements AppointmentAdapter.OnAppointmentActionListener {

    private final AppointmentTimeline clock = new AppointmentTimeline();
    private int generation;
    private RecyclerView rvAppointments;
    private AppointmentAdapter adapter;
    private ProgressBar progressBar;
    private TextView tvEmpty;
    private AppointmentRepository appointmentRepository;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_history_appointment, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        appointmentRepository = AppointmentRepository.getInstance(requireContext());

        // Ánh xạ View
        rvAppointments = view.findViewById(R.id.rv_appointments);
        progressBar = view.findViewById(R.id.progress_bar);
        tvEmpty = view.findViewById(R.id.tv_empty_appointments);

        // Setup RecyclerView & Adapter
        adapter = new AppointmentAdapter(this);
        if (rvAppointments != null) {
            rvAppointments.setAdapter(adapter);
        }

        // Listener reload sau khi đánh giá thành công
        getParentFragmentManager().setFragmentResultListener("review_submitted_key", getViewLifecycleOwner(), (requestKey, result) -> {
            loadHistoryAppointments();
        });

        // Navigation Header & Tabs
        View cardBack = view.findViewById(R.id.card_back);
        if (cardBack != null) {
            cardBack.setOnClickListener(v -> Navigation.findNavController(view).navigateUp());
        }

        View tabUpcoming = view.findViewById(R.id.tab_upcoming);
        if (tabUpcoming != null) {
            tabUpcoming.setOnClickListener(v ->
                    Navigation.findNavController(view).navigate(R.id.action_history_appointment_to_upcoming_appointment));
        }

        // Nút Book an appointment điều hướng về Tìm kiếm phòng khám (Finding Clinic)
        View btnBookNew = view.findViewById(R.id.btn_book_new);
        if (btnBookNew != null) {
            btnBookNew.setOnClickListener(v -> {
                try {
                    Navigation.findNavController(view).navigate(R.id.finding_clinic);
                } catch (Exception e) {
                    Navigation.findNavController(view).navigate(R.id.action_history_appointment_to_booking);
                }
            });
        }

    }

    @Override
    public void onResume() {
        super.onResume();
        loadHistoryAppointments();
    }

    private void loadHistoryAppointments() {
        if (progressBar != null) progressBar.setVisibility(View.VISIBLE);
        if (tvEmpty != null) tvEmpty.setVisibility(View.GONE);

        int request = ++generation;
        appointmentRepository.listAppointments("timeline", null, res -> {
            if (getView() == null || request != generation) return;
            if (progressBar != null) progressBar.setVisibility(View.GONE);

            if (res != null && res.isSuccess() && res.getData() != null) {
                render(res.getData());
            } else {
                String msg = res != null && res.getMessage() != null ? res.getMessage() : "Unable to load appointment history";
                Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show();
                if (tvEmpty != null) tvEmpty.setVisibility(View.VISIBLE);
            }
        });
    }

    private void render(java.util.List<AppointmentDto> rows) {
        long now = System.currentTimeMillis();
        java.util.List<AppointmentDto> visible = AppointmentTimeline.forTab(rows, now, true);
        adapter.setAppointments(visible);
        tvEmpty.setVisibility(visible.isEmpty() ? View.VISIBLE : View.GONE);
        clock.at(AppointmentTimeline.nextStart(rows, now), () -> render(rows));
    }

    @Override public void onPause() {
        generation++;
        clock.clear();
        super.onPause();
    }

    @Override
    public void onRebook(AppointmentDto appointment) {
        Bundle bundle = new Bundle();
        bundle.putString("clinicId", appointment.getClinicId());
        bundle.putString("petId", appointment.getPetId());
        bundle.putString("serviceId", appointment.getServiceId());
        bundle.putBoolean("isRebook", true);

        try {
            Navigation.findNavController(requireView()).navigate(R.id.action_history_appointment_to_booking, bundle);
        } catch (Exception e) {
            Navigation.findNavController(requireView()).navigate(R.id.booking, bundle);
        }
    }

    @Override
    public void onReview(AppointmentDto appointment) {
        Bundle bundle = new Bundle();
        bundle.putString("appointmentId", appointment.getId());
        bundle.putString("clinicId", appointment.getClinicId());
        bundle.putString("clinicName", appointment.getClinicName());
        bundle.putString("serviceName", appointment.getServiceName());
        bundle.putString("petName", appointment.getPetName());
        bundle.putString("appointmentDate", appointment.getAppointmentDate());

        try {
            Navigation.findNavController(requireView()).navigate(R.id.action_history_appointment_to_write_review, bundle);
        } catch (Exception e) {
            try {
                Navigation.findNavController(requireView()).navigate(R.id.action_history_appointment_to_review, bundle);
            } catch (Exception ignored) {}
        }
    }

    @Override
    public void onReschedule(AppointmentDto appointment) {
        // Not used in history tab
    }

    @Override
    public void onCancel(AppointmentDto appointment) {
        // Not used in history tab
    }
}
