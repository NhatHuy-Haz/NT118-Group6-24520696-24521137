package com.example.nt118_group6_24520696_24521137.ui.health;

import android.content.Context;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.nt118_group6_24520696_24521137.R;
import com.example.nt118_group6_24520696_24521137.adapter.health.MedicalRecordAdapter;
import com.example.nt118_group6_24520696_24521137.adapter.health.PetSelectorBinder;
import com.example.nt118_group6_24520696_24521137.adapter.health.VaccinationAdapter;
import com.example.nt118_group6_24520696_24521137.model.health.HealthApiClient;
import com.example.nt118_group6_24520696_24521137.model.health.HealthApiException;
import com.example.nt118_group6_24520696_24521137.model.health.HealthModels;
import com.example.nt118_group6_24520696_24521137.model.health.HealthSession;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Medical History screen with dynamic pet chips, records and vaccinations. */
public class HealthFragment extends Fragment {

    private ExecutorService executor;
    private final List<HealthModels.Pet> pets = new ArrayList<>();
    private Context appContext;

    private MedicalRecordAdapter medicalRecordAdapter;
    private VaccinationAdapter vaccinationAdapter;
    private LinearLayout petContainer;
    private RecyclerView medicalRecordsRecycler;
    private RecyclerView vaccinationsRecycler;
    private TextView petEmpty;
    private MaterialCardView cardEmptyRecords;
    private MaterialCardView cardEmptyVaccinations;
    private ProgressBar progress;
    private String selectedPetId;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_health, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        appContext = requireContext().getApplicationContext();

        petContainer = view.findViewById(R.id.layout_pets);
        medicalRecordsRecycler = view.findViewById(R.id.rv_medical_records);
        vaccinationsRecycler = view.findViewById(R.id.rv_vaccinations);
        petEmpty = view.findViewById(R.id.tv_pet_empty);
        cardEmptyRecords = view.findViewById(R.id.card_empty_medical_records);
        cardEmptyVaccinations = view.findViewById(R.id.card_empty_vaccinations);
        progress = view.findViewById(R.id.progress_health);

        medicalRecordsRecycler.setLayoutManager(new LinearLayoutManager(requireContext()));
        vaccinationsRecycler.setLayoutManager(new LinearLayoutManager(requireContext()));

        medicalRecordAdapter = new MedicalRecordAdapter(record -> {
            HealthSession.setSelectedRecordId(appContext, record.recordId);
            Bundle args = new Bundle();
            args.putString("recordId", record.recordId);
            args.putString("appointmentId", record.appointmentId);
            Navigation.findNavController(requireView())
                    .navigate(R.id.action_health_to_health_test, args);
        });
        vaccinationAdapter = new VaccinationAdapter();
        medicalRecordsRecycler.setAdapter(medicalRecordAdapter);
        vaccinationsRecycler.setAdapter(vaccinationAdapter);

        MaterialButton showQr = view.findViewById(R.id.btn_show_qr);
        showQr.setOnClickListener(v -> {
            Bundle args = new Bundle();
            args.putString("petId", selectedPetId);
            Navigation.findNavController(v).navigate(R.id.action_health_to_health_qr, args);
        });

        showQr.setEnabled(false);
    }

    @Override
    public void onResume() {
        super.onResume();
        loadPets();
    }

    @Override
    public void onDestroyView() {
        if (executor != null) {
            executor.shutdownNow();
            executor = null;
        }
        super.onDestroyView();
    }

    private void ensureExecutor() {
        if (executor == null || executor.isShutdown() || executor.isTerminated()) {
            executor = Executors.newSingleThreadExecutor();
        }
    }

    private void loadPets() {
        selectedPetId = null;
        requireView().findViewById(R.id.btn_show_qr).setEnabled(false);
        petContainer.removeAllViews();
        showRecords(new ArrayList<>());
        showVaccinations(new ArrayList<>());
        setLoading(true);
        ensureExecutor();
        executor.execute(() -> {
            try {
                List<HealthModels.Pet> loaded = HealthApiClient.getPets(appContext);
                post(() -> {
                    setLoading(false);
                    pets.clear();
                    pets.addAll(loaded);
                    if (pets.isEmpty()) {
                        bindPetChips(null);
                        petEmpty.setText(R.string.health_no_pets);
                        petEmpty.setVisibility(View.VISIBLE);
                        showRecords(new ArrayList<>());
                        showVaccinations(new ArrayList<>());
                        return;
                    }
                    petEmpty.setVisibility(View.GONE);
                    String preferred = HealthSession.getSelectedPetId(appContext);
                    String selected = containsPet(pets, preferred) ? preferred : pets.get(0).id;
                    selectedPetId = selected;
                    requireView().findViewById(R.id.btn_show_qr).setEnabled(true);
                    HealthSession.setSelectedPetId(appContext, selected);
                    bindPetChips(selected);
                    loadPetData(selected);
                });
            } catch (Exception exception) {
                post(() -> {
                    setLoading(false);
                    petEmpty.setVisibility(View.VISIBLE);
                    petEmpty.setText(R.string.health_error_pets);
                });
            }
        });
    }

    private void loadPetData(String petId) {
        if (petId == null || petId.isEmpty()) return;
        setLoading(true);
        cardEmptyRecords.setVisibility(View.GONE);
        cardEmptyVaccinations.setVisibility(View.GONE);
        medicalRecordsRecycler.setVisibility(View.VISIBLE);
        vaccinationsRecycler.setVisibility(View.VISIBLE);

        ensureExecutor();
        executor.execute(() -> {
            try {
                HealthModels.HealthSummary summary =
                        HealthApiClient.getHealthSummary(appContext, petId);
                post(() -> {
                    if (!petId.equals(selectedPetId)) return;
                    setLoading(false);
                    showRecords(summary.medicalRecords);
                    showVaccinations(summary.vaccinations);
                });
            } catch (Exception exception) {
                post(() -> {
                    if (!petId.equals(selectedPetId)) return;
                    setLoading(false);
                    showRecords(new ArrayList<>());
                    showVaccinations(new ArrayList<>());
                    Toast.makeText(appContext, messageFor(exception), Toast.LENGTH_SHORT).show();
                });
            }
        });
    }

    private void showRecords(List<HealthModels.MedicalRecord> records) {
        medicalRecordAdapter.submit(records);
        boolean empty = records == null || records.isEmpty();
        medicalRecordsRecycler.setVisibility(empty ? View.GONE : View.VISIBLE);
        cardEmptyRecords.setVisibility(empty ? View.VISIBLE : View.GONE);
    }

    private void showVaccinations(List<HealthModels.Vaccination> vaccinations) {
        vaccinationAdapter.submit(vaccinations);
        boolean empty = vaccinations == null || vaccinations.isEmpty();
        vaccinationsRecycler.setVisibility(empty ? View.GONE : View.VISIBLE);
        cardEmptyVaccinations.setVisibility(empty ? View.VISIBLE : View.GONE);
    }

    private void bindPetChips(String selectedId) {
        PetSelectorBinder.bind(getLayoutInflater(), petContainer, pets, selectedId, pet -> {
            selectedPetId = pet.id;
            HealthSession.setSelectedPetId(appContext, pet.id);
            bindPetChips(pet.id);
            loadPetData(pet.id);
        });
    }

    private void setLoading(boolean loading) {
        progress.setVisibility(loading ? View.VISIBLE : View.GONE);
    }

    private void post(Runnable action) {
        if (getActivity() == null || !isAdded() || getView() == null) return;
        getActivity().runOnUiThread(() -> {
            if (isAdded() && getView() != null) action.run();
        });
    }

    private static boolean containsPet(List<HealthModels.Pet> pets, String petId) {
        if (petId == null) return false;
        for (HealthModels.Pet pet : pets) {
            if (petId.equals(pet.id)) return true;
        }
        return false;
    }

    private static String messageFor(Exception exception) {
        if (exception instanceof HealthApiException) {
            String message = exception.getMessage();
            return message == null || message.isEmpty()
                    ? "Unable to load health data. Please try again." : message;
        }
        return "Unable to load health data. Please try again.";
    }
}
