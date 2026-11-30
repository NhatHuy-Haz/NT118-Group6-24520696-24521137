package com.example.nt118_group6_24520696_24521137;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.nt118_group6_24520696_24521137.data.remote.dto.ClinicDto;
import com.example.nt118_group6_24520696_24521137.data.repository.ClinicRepository;
import com.example.nt118_group6_24520696_24521137.data.repository.Resource;

import java.util.ArrayList;
import java.util.List;

public class finding_clinic extends Fragment {

    private EditText etSearchClinic;
    private RecyclerView rvClinics;
    private ProgressBar progressBar;
    private TextView tvEmpty;
    private View btnMap;
    private View cardApptFab;

    private ClinicAdapter adapter;
    private ClinicRepository repository;
    private final Handler searchHandler = new Handler(Looper.getMainLooper());
    private Runnable searchRunnable;

    private final List<ClinicDto> currentClinics = new ArrayList<>();

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_finding_clinic, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        repository = ClinicRepository.getInstance(requireContext());

        etSearchClinic = view.findViewById(R.id.et_search_clinic);
        rvClinics = view.findViewById(R.id.rv_clinics);
        progressBar = view.findViewById(R.id.progress_clinics);
        tvEmpty = view.findViewById(R.id.tv_empty_clinics);
        btnMap = view.findViewById(R.id.btn_map);
        cardApptFab = view.findViewById(R.id.card_appt_fab);

        adapter = new ClinicAdapter(clinic -> {
            Bundle bundle = new Bundle();
            bundle.putString("clinicId", clinic.getId());
            Navigation.findNavController(view).navigate(R.id.action_finding_clinic_to_clinic_detail, bundle);
        });

        if (rvClinics != null) {
            rvClinics.setLayoutManager(new LinearLayoutManager(requireContext()));
            rvClinics.setAdapter(adapter);
        }

        // Search text change listener (debounced 300ms)
        if (etSearchClinic != null) {
            etSearchClinic.addTextChangedListener(new TextWatcher() {
                @Override
                public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

                @Override
                public void onTextChanged(CharSequence s, int start, int before, int count) {
                    if (searchRunnable != null) {
                        searchHandler.removeCallbacks(searchRunnable);
                    }
                    searchRunnable = () -> fetchClinics(s.toString().trim());
                    searchHandler.postDelayed(searchRunnable, 300);
                }

                @Override
                public void afterTextChanged(Editable s) {}
            });
        }

        if (btnMap != null) {
            btnMap.setOnClickListener(v -> {
                ArrayList<ClinicDto> markerList = new ArrayList<>(currentClinics);
                Bundle mapBundle = new Bundle();
                mapBundle.putSerializable("clinic_list", markerList);
                Navigation.findNavController(v).navigate(R.id.action_finding_clinic_to_map, mapBundle);
            });
        }

        // Tải danh sách phòng khám ban đầu
        fetchClinics(null);

        // FAB "Appt" - điều hướng thẳng đến màn hình My Appointments (Upcoming)
        if (cardApptFab != null) {
            cardApptFab.setOnClickListener(v -> {
                try {
                    Navigation.findNavController(view).navigate(R.id.action_finding_clinic_to_upcoming_appointment);
                } catch (Exception e) {
                    try {
                        Navigation.findNavController(view).navigate(R.id.upcoming_appointment);
                    } catch (Exception ignored) {}
                }
            });
        }
    }

    private void fetchClinics(String query) {
        if (!isAdded()) return;

        repository.listClinics(query, null, null, null, null, result -> {
            if (!isAdded()) return;

            if (result.getStatus() == Resource.Status.LOADING) {
                if (progressBar != null) progressBar.setVisibility(View.VISIBLE);
                if (tvEmpty != null) tvEmpty.setVisibility(View.GONE);
            } else if (result.getStatus() == Resource.Status.SUCCESS) {
                if (progressBar != null) progressBar.setVisibility(View.GONE);
                List<ClinicDto> clinics = result.getData();
                currentClinics.clear();
                if (clinics != null && !clinics.isEmpty()) {
                    currentClinics.addAll(clinics);
                    adapter.setClinics(clinics);
                    if (tvEmpty != null) tvEmpty.setVisibility(View.GONE);
                    if (rvClinics != null) rvClinics.setVisibility(View.VISIBLE);
                } else {
                    adapter.setClinics(new ArrayList<>());
                    if (tvEmpty != null) tvEmpty.setVisibility(View.VISIBLE);
                }
            } else if (result.getStatus() == Resource.Status.ERROR) {
                if (progressBar != null) progressBar.setVisibility(View.GONE);
                Toast.makeText(requireContext(), result.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (searchRunnable != null) {
            searchHandler.removeCallbacks(searchRunnable);
        }
    }
}
