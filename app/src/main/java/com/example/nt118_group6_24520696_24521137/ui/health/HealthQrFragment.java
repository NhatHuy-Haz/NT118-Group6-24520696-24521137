package com.example.nt118_group6_24520696_24521137.ui.health;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;

import com.example.nt118_group6_24520696_24521137.R;
import com.example.nt118_group6_24520696_24521137.adapter.health.PetSelectorBinder;
import com.example.nt118_group6_24520696_24521137.model.health.HealthApiClient;
import com.example.nt118_group6_24520696_24521137.model.health.HealthFileHelper;
import com.example.nt118_group6_24520696_24521137.model.health.HealthModels;
import com.example.nt118_group6_24520696_24521137.model.health.HealthSession;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Pet QR Identity screen with real ZXing QR generation and Gallery saving. */
public class HealthQrFragment extends Fragment {

    private ExecutorService executor;
    private final List<HealthModels.Pet> pets = new ArrayList<>();
    private Context appContext;

    private LinearLayout petContainer;
    private TextView petEmpty;
    private TextView petName;
    private TextView petIdText;
    private ImageView qrImage;
    private ProgressBar progress;

    private Bitmap qrBitmap;
    private String currentPetId;
    private String currentPetName;
    private String currentHealthId;
    private String requestedPetId;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_health_qr, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        appContext = requireContext().getApplicationContext();

        petContainer = view.findViewById(R.id.layout_pets);
        petEmpty = view.findViewById(R.id.tv_pet_empty_qr);
        petName = view.findViewById(R.id.tv_pet_name);
        petIdText = view.findViewById(R.id.tv_pet_id);
        qrImage = view.findViewById(R.id.img_qr_code);
        progress = view.findViewById(R.id.progress_qr);

        Bundle args = getArguments();
        requestedPetId = args == null ? null : args.getString("petId");
        if (TextUtils.isEmpty(requestedPetId)) {
            requestedPetId = HealthSession.getSelectedPetId(appContext);
        }

        view.findViewById(R.id.btn_back).setOnClickListener(v -> {
            try {
                if (!Navigation.findNavController(v).navigateUp()) {
                    requireActivity().getOnBackPressedDispatcher().onBackPressed();
                }
            } catch (Exception exception) {
                requireActivity().getOnBackPressedDispatcher().onBackPressed();
            }
        });
        view.findViewById(R.id.btn_save_qr).setOnClickListener(v -> saveQr());

        loadPets();
    }

    @Override
    public void onDestroyView() {
        if (executor != null) {
            executor.shutdownNow();
            executor = null;
        }
        qrBitmap = null;
        super.onDestroyView();
    }

    private void ensureExecutor() {
        if (executor == null || executor.isShutdown() || executor.isTerminated()) {
            executor = Executors.newSingleThreadExecutor();
        }
    }

    private void loadPets() {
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
                        petEmpty.setVisibility(View.VISIBLE);
                        return;
                    }
                    petEmpty.setVisibility(View.GONE);
                    String selected = containsPet(pets, requestedPetId)
                            ? requestedPetId : pets.get(0).id;
                    currentPetId = selected;
                    HealthSession.setSelectedPetId(appContext, selected);
                    bindPetChips(selected);
                    loadIdentity(selected);
                });
            } catch (Exception exception) {
                post(() -> {
                    setLoading(false);
                    petEmpty.setVisibility(View.VISIBLE);
                    Toast.makeText(appContext, R.string.health_error_pets, Toast.LENGTH_SHORT).show();
                });
            }
        });
    }

    private void loadIdentity(String petId) {
        if (TextUtils.isEmpty(petId)) return;
        qrBitmap = null;
        qrImage.setImageDrawable(null);
        setLoading(true);

        ensureExecutor();
        executor.execute(() -> {
            try {
                HealthModels.QrIdentity identity = HealthApiClient.getQrIdentity(appContext, petId);
                String payload = com.example.nt118_group6_24520696_24521137.model.health.HealthConfig.FILE_BASE_URL
                        + "/vet/record.html#" + android.net.Uri.encode(identity.healthId);
                Bitmap bitmap = HealthFileHelper.generateQr(payload, 720);

                post(() -> {
                    setLoading(false);
                    if (!petId.equals(currentPetId)) return;
                    qrBitmap = bitmap;
                    currentPetName = TextUtils.isEmpty(identity.name)
                            ? getString(R.string.health_pet) : identity.name;
                    currentHealthId = TextUtils.isEmpty(identity.healthId)
                            ? identity.id : identity.healthId;
                    qrImage.setImageBitmap(bitmap);
                    petName.setText(currentPetName);
                    petIdText.setText(getString(R.string.health_qr_id, currentHealthId));
                });
            } catch (Exception exception) {
                post(() -> {
                    setLoading(false);
                    Toast.makeText(appContext, R.string.health_error_load, Toast.LENGTH_SHORT).show();
                });
            }
        });
    }

    private static final int REQUEST_WRITE_STORAGE = 1001;

    private void saveQr() {
        final Bitmap bitmap = qrBitmap;
        if (bitmap == null) {
            Toast.makeText(appContext, R.string.health_qr_not_ready, Toast.LENGTH_SHORT).show();
            return;
        }
        if (android.os.Build.VERSION.SDK_INT <= android.os.Build.VERSION_CODES.P
                && ContextCompat.checkSelfPermission(appContext,
                        Manifest.permission.WRITE_EXTERNAL_STORAGE)
                        != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.WRITE_EXTERNAL_STORAGE},
                    REQUEST_WRITE_STORAGE);
            return;
        }
        doSaveQr(bitmap);
    }

    private void doSaveQr(Bitmap bitmap) {
        final String name = "Pettie-QR-" + (TextUtils.isEmpty(currentHealthId)
                ? (currentPetId == null ? "pet" : currentPetId) : currentHealthId);
        ensureExecutor();
        executor.execute(() -> {
            Bitmap card = HealthFileHelper.createQrCardBitmap(
                    currentPetName, bitmap, currentHealthId);
            boolean saved = HealthFileHelper.saveQrBitmap(appContext, card, name);
            post(() -> Toast.makeText(appContext,
                    saved ? R.string.health_qr_saved : R.string.health_qr_save_failed,
                    Toast.LENGTH_SHORT).show());
        });
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions,
                                           @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_WRITE_STORAGE
                && grantResults.length > 0
                && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            if (qrBitmap != null) doSaveQr(qrBitmap);
        } else if (requestCode == REQUEST_WRITE_STORAGE) {
            Toast.makeText(appContext, R.string.health_qr_save_failed, Toast.LENGTH_SHORT).show();
        }
    }

    private void bindPetChips(String selectedId) {
        PetSelectorBinder.bind(getLayoutInflater(), petContainer, pets, selectedId, pet -> {
            currentPetId = pet.id;
            HealthSession.setSelectedPetId(appContext, pet.id);
            bindPetChips(pet.id);
            loadIdentity(pet.id);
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
        if (TextUtils.isEmpty(petId)) return false;
        for (HealthModels.Pet pet : pets) {
            if (petId.equals(pet.id)) return true;
        }
        return false;
    }
}
