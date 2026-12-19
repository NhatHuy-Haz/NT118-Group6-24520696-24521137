package com.example.nt118_group6_24520696_24521137.feature.clinic;

import com.example.nt118_group6_24520696_24521137.R;
import android.Manifest;
import android.annotation.SuppressLint;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.location.Location;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.widget.ImageViewCompat;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.nt118_group6_24520696_24521137.data.remote.dto.ClinicDto;
import com.example.nt118_group6_24520696_24521137.data.repository.ClinicRepository;
import com.example.nt118_group6_24520696_24521137.data.repository.Resource;
import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.radiobutton.MaterialRadioButton;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;

public class finding_clinic extends Fragment {

    // Chế độ sắp xếp danh sách phòng khám
    private static final int SORT_DEFAULT = 0;
    private static final int SORT_NEAREST = 1;
    private static final int SORT_RATING = 2;

    private EditText etSearchClinic;
    private RecyclerView rvClinics;
    private ProgressBar progressBar;
    private TextView tvEmpty;
    private View btnMap;
    private View cardApptFab;
    private MaterialCardView btnFilterClinic;
    private ImageView imgFilterClinic;

    private ClinicAdapter adapter;
    private ClinicRepository repository;
    private final Handler searchHandler = new Handler(Looper.getMainLooper());
    private Runnable searchRunnable;

    // Thứ tự gốc từ backend (dùng để khôi phục khi chọn Default)
    private final List<ClinicDto> baseClinics = new ArrayList<>();
    // Danh sách đang hiển thị (đã áp dụng sort + filter)
    private final List<ClinicDto> currentClinics = new ArrayList<>();
    private int currentSort = SORT_DEFAULT;
    private boolean openNowOnly = false;
    private String lastQuery = null;
    private boolean resumedOnce;

    private double userLat = 0.0;
    private double userLng = 0.0;
    private boolean hasUserLocation = false;
    private FusedLocationProviderClient fusedLocationClient;
    private ActivityResultLauncher<String[]> locationPermissionLauncher;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        if (savedInstanceState != null) {
            currentSort = savedInstanceState.getInt("clinic_sort", SORT_DEFAULT);
            openNowOnly = savedInstanceState.getBoolean("clinic_open_now", false);
        }

        fusedLocationClient = LocationServices.getFusedLocationProviderClient(requireContext());

        // Xin quyền vị trí để backend tính distanceKm chính xác
        locationPermissionLauncher = registerForActivityResult(
                new ActivityResultContracts.RequestMultiplePermissions(),
                result -> {
                    Boolean fine = result.getOrDefault(Manifest.permission.ACCESS_FINE_LOCATION, false);
                    Boolean coarse = result.getOrDefault(Manifest.permission.ACCESS_COARSE_LOCATION, false);
                    if (Boolean.TRUE.equals(fine) || Boolean.TRUE.equals(coarse)) {
                        resolveCurrentLocation(true);
                    }
                }
        );
    }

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
        btnFilterClinic = view.findViewById(R.id.btn_filter_clinic);
        imgFilterClinic = view.findViewById(R.id.img_filter_clinic);

        adapter = new ClinicAdapter(clinic -> {
            if (!ClinicBooking.isBookable(clinic)) {
                ClinicBooking.showComingSoon(requireContext());
                return;
            }
            Bundle bundle = new Bundle();
            bundle.putString("clinicId", clinic.getId());
            Navigation.findNavController(view).navigate(R.id.action_finding_clinic_to_clinic_detail, bundle);
        });

        if (rvClinics != null) {
            rvClinics.setLayoutManager(new LinearLayoutManager(requireContext()));
            rvClinics.setAdapter(adapter);
        }

        // Nút bộ lọc/sắp xếp
        if (btnFilterClinic != null) {
            btnFilterClinic.setOnClickListener(v -> showSortBottomSheet());
        }
        updateFilterButtonState();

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
                mapBundle.putString("search_query",
                        etSearchClinic != null ? etSearchClinic.getText().toString().trim() : "");
                Navigation.findNavController(v).navigate(R.id.action_finding_clinic_to_map, mapBundle);
            });
        }

        // Tải danh sách phòng khám ban đầu (chưa có GPS), sau đó lấy vị trí để tải lại kèm distanceKm
        fetchClinics(null);
        requestLocationPermissionAndLoad();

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

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        outState.putInt("clinic_sort", currentSort);
        outState.putBoolean("clinic_open_now", openNowOnly);
        super.onSaveInstanceState(outState);
    }

    /**
     * Re-fetch when the owner comes back to the discovery list so a clinic that the
     * vet has just finished configuring immediately becomes bookable (or stops
     * being bookable) without restarting the app.
     */
    @Override
    public void onResume() {
        super.onResume();
        if (resumedOnce && isAdded()) {
            String query = etSearchClinic != null ? etSearchClinic.getText().toString().trim() : lastQuery;
            fetchClinics(query);
        }
        resumedOnce = true;
    }

    private void fetchClinics(String query) {
        if (!isAdded()) return;

        lastQuery = query;

        Double lat = hasUserLocation ? userLat : null;
        Double lng = hasUserLocation ? userLng : null;

        repository.listClinics(query, null, lat, lng, null, result -> {
            if (!isAdded()) return;

            if (result.getStatus() == Resource.Status.LOADING) {
                if (progressBar != null) progressBar.setVisibility(View.VISIBLE);
                if (tvEmpty != null) tvEmpty.setVisibility(View.GONE);
            } else if (result.getStatus() == Resource.Status.SUCCESS) {
                if (progressBar != null) progressBar.setVisibility(View.GONE);
                List<ClinicDto> clinics = result.getData();
                baseClinics.clear();
                if (clinics != null) {
                    baseClinics.addAll(clinics);
                }
                applySortFilterAndRender();
            } else if (result.getStatus() == Resource.Status.ERROR) {
                if (progressBar != null) progressBar.setVisibility(View.GONE);
                Toast.makeText(requireContext(), result.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }

    /**
     * Áp dụng sắp xếp + bộ lọc "Open Now" rồi đẩy sang adapter.
     * currentClinics luôn là danh sách đang hiển thị để MAP dùng lại.
     */
    private void applySortFilterAndRender() {
        // Luôn dựng lại từ thứ tự gốc để "Default" khôi phục đúng thứ tự backend
        currentClinics.clear();
        currentClinics.addAll(baseClinics);
        sortCurrentClinics();

        // Open Now: chỉ giữ các phòng khám đang mở
        if (openNowOnly) {
            Iterator<ClinicDto> iterator = currentClinics.iterator();
            while (iterator.hasNext()) {
                if (!iterator.next().isOpen()) {
                    iterator.remove();
                }
            }
        }

        adapter.setClinics(new ArrayList<>(currentClinics));

        boolean empty = currentClinics.isEmpty();
        if (tvEmpty != null) {
            tvEmpty.setText(openNowOnly ? "No open clinics right now" : "No clinics found");
            tvEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);
        }
        if (rvClinics != null) {
            rvClinics.setVisibility(empty ? View.GONE : View.VISIBLE);
        }
    }

    private void sortCurrentClinics() {
        if (currentSort == SORT_NEAREST) {
            Collections.sort(currentClinics, (a, b) -> {
                Double da = a.getDistanceKm();
                Double db = b.getDistanceKm();
                if (da == null && db == null) return 0;
                if (da == null) return 1;
                if (db == null) return -1;
                return Double.compare(da, db);
            });
        } else if (currentSort == SORT_RATING) {
            Collections.sort(currentClinics, (a, b) -> {
                double ra = a.getRating() != null ? a.getRating() : 0.0;
                double rb = b.getRating() != null ? b.getRating() : 0.0;
                return Double.compare(rb, ra);
            });
        }
        // SORT_DEFAULT: giữ nguyên thứ tự danh sách hiện có
    }

    private void showSortBottomSheet() {
        if (!isAdded()) return;

        BottomSheetDialog dialog = new BottomSheetDialog(requireContext());
        View sheetView = LayoutInflater.from(requireContext())
                .inflate(R.layout.bottom_sheet_clinic_filter, null, false);
        RadioGroup group = sheetView.findViewById(R.id.rg_clinic_sort);
        MaterialRadioButton rbDefault = sheetView.findViewById(R.id.rb_sort_default);
        MaterialRadioButton rbNearest = sheetView.findViewById(R.id.rb_sort_nearest);
        MaterialRadioButton rbRating = sheetView.findViewById(R.id.rb_sort_rating);
        MaterialRadioButton rbOpenNow = sheetView.findViewById(R.id.rb_open_now);

        // Đánh dấu đúng lựa chọn đang áp dụng (4 lựa chọn loại trừ lẫn nhau)
        int checkedId = R.id.rb_sort_default;
        if (openNowOnly) {
            checkedId = R.id.rb_open_now;
        } else if (currentSort == SORT_NEAREST) {
            checkedId = R.id.rb_sort_nearest;
        } else if (currentSort == SORT_RATING) {
            checkedId = R.id.rb_sort_rating;
        }
        if (group != null) {
            group.check(checkedId);
        }

        // Áp dụng tức thì khi chạm chọn (kể cả chạm lại vào mục đang chọn) rồi đóng sheet
        View.OnClickListener optionClickListener = v -> {
            int id = v.getId();

            if (id == R.id.rb_sort_nearest) {
                currentSort = SORT_NEAREST;
                openNowOnly = false;
            } else if (id == R.id.rb_sort_rating) {
                currentSort = SORT_RATING;
                openNowOnly = false;
            } else if (id == R.id.rb_open_now) {
                currentSort = SORT_DEFAULT;
                openNowOnly = true;
            } else {
                currentSort = SORT_DEFAULT;
                openNowOnly = false;
            }

            updateFilterButtonState();
            applySortFilterAndRender();

            // Chưa có GPS thì thử xin quyền/lấy vị trí để sort theo khoảng cách chính xác
            if (currentSort == SORT_NEAREST && !hasUserLocation) {
                Toast.makeText(requireContext(),
                        "Location unavailable, distances may not be accurate",
                        Toast.LENGTH_SHORT).show();
                requestLocationPermissionAndLoad();
            }

            dialog.dismiss();
        };

        if (rbDefault != null) rbDefault.setOnClickListener(optionClickListener);
        if (rbNearest != null) rbNearest.setOnClickListener(optionClickListener);
        if (rbRating != null) rbRating.setOnClickListener(optionClickListener);
        if (rbOpenNow != null) rbOpenNow.setOnClickListener(optionClickListener);

        dialog.setContentView(sheetView);
        dialog.show();
    }

    /**
     * Đổi màu nút lọc: trắng khi đang ở chế độ mặc định, xanh brand khi đang bật sort/filter.
     */
    private void updateFilterButtonState() {
        if (btnFilterClinic == null) return;

        boolean active = currentSort != SORT_DEFAULT || openNowOnly;
        int backgroundColor = ContextCompat.getColor(requireContext(),
                active ? R.color.brand_primary : R.color.white);
        int strokeColor = ContextCompat.getColor(requireContext(),
                active ? R.color.brand_primary : R.color.stroke_muted);
        int iconColor = ContextCompat.getColor(requireContext(),
                active ? R.color.white : R.color.txt_secondary);

        btnFilterClinic.setCardBackgroundColor(backgroundColor);
        btnFilterClinic.setStrokeColor(strokeColor);

        if (imgFilterClinic != null) {
            ImageViewCompat.setImageTintList(imgFilterClinic, ColorStateList.valueOf(iconColor));
        }
    }

    private boolean hasLocationPermission() {
        return ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED
                || ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.ACCESS_COARSE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
    }

    private void requestLocationPermissionAndLoad() {
        if (!isAdded()) return;

        if (hasLocationPermission()) {
            resolveCurrentLocation(true);
        } else if (locationPermissionLauncher != null) {
            locationPermissionLauncher.launch(new String[]{
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
            });
        }
    }

    /**
     * Lấy vị trí hiện tại qua FusedLocationProviderClient.
     * Fallback: last known location. Nếu không có quyền/vị trí, giữ lat/lng = null.
     */
    @SuppressLint("MissingPermission")
    private void resolveCurrentLocation(boolean refetch) {
        if (!isAdded() || fusedLocationClient == null || !hasLocationPermission()) return;

        fusedLocationClient
                .getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, null)
                .addOnSuccessListener(location -> {
                    if (!isAdded()) return;
                    if (location != null) {
                        applyUserLocation(location, refetch);
                    } else {
                        loadLastKnownLocation(refetch);
                    }
                })
                .addOnFailureListener(error -> loadLastKnownLocation(refetch));
    }

    @SuppressLint("MissingPermission")
    private void loadLastKnownLocation(boolean refetch) {
        if (!isAdded() || fusedLocationClient == null || !hasLocationPermission()) return;

        fusedLocationClient.getLastLocation()
                .addOnSuccessListener(location -> {
                    if (isAdded() && location != null) {
                        applyUserLocation(location, refetch);
                    }
                });
    }

    private void applyUserLocation(Location location, boolean refetch) {
        userLat = location.getLatitude();
        userLng = location.getLongitude();
        hasUserLocation = true;

        if (refetch || currentSort == SORT_NEAREST) {
            fetchClinics(lastQuery);
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (searchRunnable != null) {
            searchHandler.removeCallbacks(searchRunnable);
        }
    }
}
