package com.example.nt118_group6_24520696_24521137.ui.health;

import android.content.Context;
import android.os.Bundle;
import android.text.TextUtils;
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
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.nt118_group6_24520696_24521137.R;
import com.example.nt118_group6_24520696_24521137.adapter.health.AttachmentAdapter;
import com.example.nt118_group6_24520696_24521137.adapter.health.MedicationAdapter;
import com.example.nt118_group6_24520696_24521137.model.health.HealthApiClient;
import com.example.nt118_group6_24520696_24521137.model.health.HealthApiException;
import com.example.nt118_group6_24520696_24521137.model.health.HealthDateHelper;
import com.example.nt118_group6_24520696_24521137.model.health.HealthFileHelper;
import com.example.nt118_group6_24520696_24521137.model.health.HealthModels;
import com.example.nt118_group6_24520696_24521137.model.health.HealthSession;
import com.google.android.material.card.MaterialCardView;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Final Diagnosis tab: diagnosis summary and dynamic medication list. */
public class HealthMedicationFragment extends Fragment {

    private ExecutorService executor;
    private final AttachmentAdapter.AttachmentActions attachmentActions =
            new AttachmentAdapter.AttachmentActions() {
                @Override
                public void onView(HealthModels.Attachment attachment) {
                    HealthFileHelper.openFile(requireContext(), attachment);
                }

                @Override
                public void onDownload(HealthModels.Attachment attachment) {
                    HealthFileHelper.downloadFile(requireContext(), attachment);
                }
            };

    private Context appContext;
    private MedicationAdapter medicationAdapter;
    private RecyclerView medicationsRecycler;
    private TextView diagnosisEmpty;
    private TextView medicationsEmpty;
    private TextView diagnosisTitle;
    private TextView diagnosisDetail;
    private TextView doctorName;
    private TextView finalizedDate;
    private MaterialCardView diagnosisCard;
    private ProgressBar progress;
    private String recordId;
    private String appointmentId;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_health_medication, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        appContext = requireContext().getApplicationContext();

        diagnosisCard = view.findViewById(R.id.card_final_diagnosis);
        diagnosisTitle = view.findViewById(R.id.tv_diagnosis_title);
        diagnosisDetail = view.findViewById(R.id.tv_diagnosis_detail);
        doctorName = view.findViewById(R.id.tv_doctor_name);
        finalizedDate = view.findViewById(R.id.tv_finalized_date);
        diagnosisEmpty = view.findViewById(R.id.tv_empty_diagnosis);
        medicationsEmpty = view.findViewById(R.id.tv_empty_medications);
        progress = view.findViewById(R.id.progress_medication);
        medicationsRecycler = view.findViewById(R.id.recycler_medications);

        medicationsRecycler.setLayoutManager(new LinearLayoutManager(requireContext()));
        medicationAdapter = new MedicationAdapter(attachmentActions);
        medicationsRecycler.setAdapter(medicationAdapter);

        view.findViewById(R.id.btn_back).setOnClickListener(v -> {
            try {
                if (!Navigation.findNavController(v).navigateUp()) {
                    requireActivity().getOnBackPressedDispatcher().onBackPressed();
                }
            } catch (Exception exception) {
                requireActivity().getOnBackPressedDispatcher().onBackPressed();
            }
        });
        view.findViewById(R.id.btn_tab_diagnosis).setOnClickListener(v -> {
            Bundle args = new Bundle();
            args.putString("recordId", recordId);
            args.putString("appointmentId", appointmentId);
            Navigation.findNavController(v)
                    .navigate(R.id.action_health_medication_to_health_test, args);
        });

        Bundle args = getArguments();
        String requestedRecordId = args == null ? null : args.getString("recordId");
        appointmentId = args == null ? null : args.getString("appointmentId");
        if (TextUtils.isEmpty(requestedRecordId)) {
            requestedRecordId = HealthSession.getSelectedRecordId(appContext);
        }
        if (TextUtils.isEmpty(requestedRecordId)) {
            loadFirstRecord();
        } else {
            loadRecord(requestedRecordId);
        }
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

    private void loadFirstRecord() {
        setLoading(true);
        ensureExecutor();
        executor.execute(() -> {
            try {
                List<HealthModels.Pet> pets = HealthApiClient.getPets(appContext);
                String petId = HealthSession.getSelectedPetId(appContext);
                if (!containsPet(pets, petId)) {
                    petId = pets.isEmpty() ? null : pets.get(0).id;
                }
                String foundId = null;
                if (!TextUtils.isEmpty(petId)) {
                    List<HealthModels.MedicalRecord> records =
                            HealthApiClient.getHealthSummary(appContext, petId).medicalRecords;
                    if (!records.isEmpty()) foundId = records.get(0).recordId;
                }
                final String id = foundId;
                post(() -> {
                    if (TextUtils.isEmpty(id)) {
                        setLoading(false);
                        showEmpty();
                    } else {
                        loadRecord(id);
                    }
                });
            } catch (Exception exception) {
                post(() -> {
                    setLoading(false);
                    showEmpty();
                    Toast.makeText(appContext, R.string.health_error_record, Toast.LENGTH_SHORT).show();
                });
            }
        });
    }

    private void loadRecord(String requestedRecordId) {
        recordId = requestedRecordId;
        HealthSession.setSelectedRecordId(appContext, requestedRecordId);
        setLoading(true);
        medicationAdapter.submit(new ArrayList<>());

        ensureExecutor();
        executor.execute(() -> {
            try {
                HealthModels.RecordDetail detail =
                        HealthApiClient.getRecordDetail(appContext, requestedRecordId);
                post(() -> {
                    setLoading(false);
                    appointmentId = detail.appointmentId;
                    renderDiagnosis(detail.diagnosis);
                    medicationAdapter.submit(detail.medications);
                    medicationsEmpty.setVisibility(
                            detail.medications.isEmpty() ? View.VISIBLE : View.GONE);
                });
            } catch (Exception exception) {
                post(() -> {
                    setLoading(false);
                    showEmpty();
                    Toast.makeText(appContext, messageFor(exception), Toast.LENGTH_SHORT).show();
                });
            }
        });
    }

    private void renderDiagnosis(HealthModels.Diagnosis diagnosis) {
        if (diagnosis == null) {
            diagnosisCard.setVisibility(View.GONE);
            diagnosisEmpty.setVisibility(View.VISIBLE);
            return;
        }
        diagnosisCard.setVisibility(View.VISIBLE);
        diagnosisEmpty.setVisibility(View.GONE);
        diagnosisTitle.setText(TextUtils.isEmpty(diagnosis.diagnosis)
                ? getString(R.string.health_diagnosis_summary) : diagnosis.diagnosis);
        diagnosisDetail.setText(diagnosis.notes);
        diagnosisDetail.setVisibility(
                TextUtils.isEmpty(diagnosis.notes) ? View.GONE : View.VISIBLE);
        doctorName.setText(TextUtils.isEmpty(diagnosis.doctorName) ? ""
                : diagnosis.doctorName);
        finalizedDate.setText(TextUtils.isEmpty(diagnosis.diagnosisDate) ? ""
                : HealthDateHelper.format(diagnosis.diagnosisDate));

    }

    private void showEmpty() {
        diagnosisCard.setVisibility(View.GONE);
        diagnosisEmpty.setVisibility(View.VISIBLE);
        medicationAdapter.submit(new ArrayList<>());
        medicationsEmpty.setVisibility(View.VISIBLE);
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
        if (TextUtils.isEmpty(petId)) return false;
        for (HealthModels.Pet pet : pets) {
            if (petId.equals(pet.id)) return true;
        }
        return false;
    }

    private static String messageFor(Exception exception) {
        if (exception instanceof HealthApiException) {
            String message = exception.getMessage();
            if (!TextUtils.isEmpty(message)) return message;
        }
        return "Unable to load medical record. Please try again.";
    }
}
