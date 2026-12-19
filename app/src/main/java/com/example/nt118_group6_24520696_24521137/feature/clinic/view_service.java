package com.example.nt118_group6_24520696_24521137.feature.clinic;

import com.example.nt118_group6_24520696_24521137.R;
import android.os.Bundle;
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
import androidx.navigation.Navigation;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.nt118_group6_24520696_24521137.data.remote.dto.ClinicServiceDto;
import com.example.nt118_group6_24520696_24521137.data.repository.ClinicRepository;
import com.example.nt118_group6_24520696_24521137.data.repository.Resource;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;

import java.util.ArrayList;
import java.util.List;

public class view_service extends BottomSheetDialogFragment {

    private String clinicId;
    private String initialSelectedServiceId;
    private ClinicRepository repository;

    private RecyclerView rvServices;
    private ProgressBar progressBar;
    private TextView tvEmpty;
    private EditText etSearchService;
    private View btnConfirm;
    private View btnClose;

    private ClinicServiceAdapter adapter;
    private final List<ClinicServiceDto> allServices = new ArrayList<>();

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_view_service, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        repository = ClinicRepository.getInstance(requireContext());

        if (getArguments() != null) {
            clinicId = getArguments().getString("clinicId");
            initialSelectedServiceId = getArguments().getString("selectedServiceId");
        }

        rvServices = view.findViewById(R.id.rv_clinic_services);
        progressBar = view.findViewById(R.id.progress_services);
        tvEmpty = view.findViewById(R.id.tv_empty_services);
        etSearchService = view.findViewById(R.id.et_search_service);
        btnConfirm = view.findViewById(R.id.btn_confirm_service);
        btnClose = view.findViewById(R.id.card_close);

        adapter = new ClinicServiceAdapter(service -> {
            // Callback khi người dùng click chọn 1 service trong adapter
        });

        if (rvServices != null) {
            rvServices.setLayoutManager(new LinearLayoutManager(requireContext()));
            rvServices.setAdapter(adapter);
        }

        if (btnClose != null) {
            btnClose.setOnClickListener(v -> dismiss());
        }

        // Lọc dịch vụ theo từ khóa tìm kiếm
        if (etSearchService != null) {
            etSearchService.addTextChangedListener(new TextWatcher() {
                @Override
                public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

                @Override
                public void onTextChanged(CharSequence s, int start, int before, int count) {
                    filterServices(s.toString().trim());
                }

                @Override
                public void afterTextChanged(Editable s) {}
            });
        }

        // Xác nhận chọn dịch vụ và chuyển sang màn hình booking
        if (btnConfirm != null) {
            btnConfirm.setOnClickListener(v -> {
                ClinicServiceDto selected = adapter.getSelectedService();
                if (selected == null) {
                    Toast.makeText(requireContext(), "Please select a service", Toast.LENGTH_SHORT).show();
                    return;
                }

                Bundle resultBundle = new Bundle();
                resultBundle.putString("clinicId", clinicId);
                resultBundle.putString("serviceId", selected.getId());
                resultBundle.putString("serviceName", selected.getName());
                resultBundle.putDouble("servicePrice", selected.getPrice() != null ? selected.getPrice() : 0.0);

                // Gửi kết quả về Fragment gọi BottomSheet (booking.java)
                getParentFragmentManager().setFragmentResult("selected_service_key", resultBundle);

                // Kiểm tra nếu cần navigate sang booking (khi mở từ clinic_detail)
                try {
                    int actionId = getResources().getIdentifier("action_view_service_to_booking", "id", requireContext().getPackageName());
                    if (actionId != 0 && Navigation.findNavController(v).getCurrentDestination() != null) {
                        Navigation.findNavController(v).navigate(actionId, resultBundle);
                    }
                } catch (Exception ignored) {
                }

                dismiss();
            });
        }

        loadServices();
    }

    private void loadServices() {
        if (clinicId == null || clinicId.isEmpty()) {
            // Nếu không có clinicId cụ thể, dùng phòng khám đầu tiên mặc định
            clinicId = "c1111111-1111-4111-8111-111111111111";
        }

        repository.listClinicServices(clinicId, result -> {
            if (!isAdded()) return;

            if (result.getStatus() == Resource.Status.LOADING) {
                if (progressBar != null) progressBar.setVisibility(View.VISIBLE);
                if (tvEmpty != null) tvEmpty.setVisibility(View.GONE);
            } else if (result.getStatus() == Resource.Status.SUCCESS) {
                if (progressBar != null) progressBar.setVisibility(View.GONE);
                List<ClinicServiceDto> list = result.getData();
                allServices.clear();
                if (list != null && !list.isEmpty()) {
                    allServices.addAll(list);
                    adapter.setServicesWithSelection(allServices, initialSelectedServiceId);
                    if (tvEmpty != null) tvEmpty.setVisibility(View.GONE);
                    if (rvServices != null) rvServices.setVisibility(View.VISIBLE);
                } else {
                    adapter.setServices(new ArrayList<>());
                    if (tvEmpty != null) tvEmpty.setVisibility(View.VISIBLE);
                }
            } else if (result.getStatus() == Resource.Status.ERROR) {
                if (progressBar != null) progressBar.setVisibility(View.GONE);
                Toast.makeText(requireContext(), result.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void filterServices(String query) {
        if (query == null || query.isEmpty()) {
            adapter.setServices(allServices);
            if (tvEmpty != null) tvEmpty.setVisibility(allServices.isEmpty() ? View.VISIBLE : View.GONE);
            return;
        }

        List<ClinicServiceDto> filtered = new ArrayList<>();
        String lower = query.toLowerCase();
        for (ClinicServiceDto s : allServices) {
            boolean matchName = s.getName() != null && s.getName().toLowerCase().contains(lower);
            boolean matchCategory = s.getCategoryName() != null && s.getCategoryName().toLowerCase().contains(lower);
            if (matchName || matchCategory) {
                filtered.add(s);
            }
        }

        adapter.setServices(filtered);
        if (tvEmpty != null) tvEmpty.setVisibility(filtered.isEmpty() ? View.VISIBLE : View.GONE);
    }
}
