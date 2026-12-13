package com.example.nt118_group6_24520696_24521137.feature.booking;

import com.example.nt118_group6_24520696_24521137.R;
import com.example.nt118_group6_24520696_24521137.feature.clinic.ClinicBooking;
import com.example.nt118_group6_24520696_24521137.feature.schedule.SelectPetAdapter;
import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;
import androidx.recyclerview.widget.RecyclerView;

import com.example.nt118_group6_24520696_24521137.data.remote.dto.AppointmentDto;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.ClinicDetailDto;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.ClinicServiceDto;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.CreateAppointmentRequest;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.OpeningHourDto;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.Pet.PetDto;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.RescheduleAppointmentRequest;
import com.example.nt118_group6_24520696_24521137.data.repository.AppointmentRepository;
import com.example.nt118_group6_24520696_24521137.data.repository.ClinicRepository;
import com.example.nt118_group6_24520696_24521137.data.repository.PetRepository;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class booking extends Fragment {

    public static final String MODE_NEW = "NEW";
    public static final String MODE_RESCHEDULE = "RESCHEDULE";
    public static final String MODE_REBOOK = "REBOOK";

    private String currentMode = MODE_NEW;
    private String appointmentId;
    private String clinicId;
    private String clinicName;
    private String selectedPetId;
    private String selectedServiceId;
    private String selectedDateStandard; // YYYY-MM-DD
    private String selectedTimeStandard; // HH:mm
    private boolean resumedOnce;

    private List<OpeningHourDto> openingHours = new ArrayList<>();
    private final List<ClinicServiceDto> topServices = new ArrayList<>();
    // Các giờ (0-23) đã kín lịch trong ngày đang chọn
    private final List<Integer> fullHours = new ArrayList<>();

    private PetRepository petRepository;
    private ClinicRepository clinicRepository;
    private AppointmentRepository appointmentRepository;

    private TextView tvBookingTitle;
    private RecyclerView rvPets;
    private SelectPetAdapter petAdapter;

    private MaterialCardView cardService1, cardService2;
    private TextView tvServiceName1, tvServicePrice1;
    private TextView tvServiceName2, tvServicePrice2;

    private TextView tvSelectedDate, tvSelectedTime;
    private TextView tvClinicReceptionHours;
    private MaterialCardView cardDatePicker, cardTimePicker;
    private MaterialButton btnSubmit;
    private ProgressBar progressBar;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_booking, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        petRepository = new PetRepository(requireContext());
        clinicRepository = ClinicRepository.getInstance(requireContext());
        appointmentRepository = AppointmentRepository.getInstance(requireContext());

        // 1. Ánh xạ View
        tvBookingTitle = view.findViewById(R.id.tv_booking_title);
        rvPets = view.findViewById(R.id.rv_pets);

        cardService1 = view.findViewById(R.id.card_service_1);
        cardService2 = view.findViewById(R.id.card_service_2);
        tvServiceName1 = view.findViewById(R.id.tv_service_name_1);
        tvServicePrice1 = view.findViewById(R.id.tv_service_price_1);
        tvServiceName2 = view.findViewById(R.id.tv_service_name_2);
        tvServicePrice2 = view.findViewById(R.id.tv_service_price_2);

        tvSelectedDate = view.findViewById(R.id.tv_selected_date);
        tvSelectedTime = view.findViewById(R.id.tv_selected_time);
        tvClinicReceptionHours = view.findViewById(R.id.tv_clinic_reception_hours);

        cardDatePicker = view.findViewById(R.id.card_date_picker);
        cardTimePicker = view.findViewById(R.id.card_time_picker);

        btnSubmit = view.findViewById(R.id.btn_continue_payment);
        progressBar = view.findViewById(R.id.progress_bar);

        // 2. Setup Pet RecyclerView
        petAdapter = new SelectPetAdapter(pet -> {
            // Pet is fixed during reschedule; ignore selection changes.
            if (!MODE_RESCHEDULE.equals(currentMode)) {
                selectedPetId = pet.id;
            }
        });
        if (rvPets != null) {
            rvPets.setAdapter(petAdapter);
        }

        // 3. Đọc Arguments để xác định Mode
        if (getArguments() != null) {
            appointmentId = getArguments().getString("appointmentId");
            clinicId = getArguments().getString("clinicId");
            clinicName = getArguments().getString("clinicName");
            selectedPetId = getArguments().getString("petId");
            selectedServiceId = getArguments().getString("serviceId");

            if (appointmentId != null && !appointmentId.isEmpty()) {
                currentMode = MODE_RESCHEDULE;
            } else if (getArguments().getBoolean("isRebook", false) || (selectedPetId != null && selectedServiceId != null)) {
                currentMode = MODE_REBOOK;
            } else {
                currentMode = MODE_NEW;
            }
        }

        // Cập nhật giao diện theo Mode
        setupModeUI();

        // 4. Navigation & View Events
        View cardBack = view.findViewById(R.id.card_back);
        if (cardBack != null) {
            cardBack.setOnClickListener(v -> Navigation.findNavController(view).navigateUp());
        }

        if (cardService1 != null) {
            cardService1.setOnClickListener(v -> {
                if (MODE_RESCHEDULE.equals(currentMode)) return;
                if (topServices.size() > 0) {
                    selectedServiceId = topServices.get(0).id;
                    highlightServiceSelection();
                }
            });
        }

        if (cardService2 != null) {
            cardService2.setOnClickListener(v -> {
                if (MODE_RESCHEDULE.equals(currentMode)) return;
                if (topServices.size() > 1) {
                    selectedServiceId = topServices.get(1).id;
                    highlightServiceSelection();
                }
            });
        }

        View tvViewAll = view.findViewById(R.id.tv_view_all_services);
        if (tvViewAll != null) {
            tvViewAll.setOnClickListener(v -> {
                if (MODE_RESCHEDULE.equals(currentMode)) return;
                if (clinicId != null && !clinicId.isEmpty()) {
                    Bundle bundle = new Bundle();
                    bundle.putString("clinicId", clinicId);
                    if (selectedServiceId != null) {
                        bundle.putString("selectedServiceId", selectedServiceId);
                    }
                    try {
                        Navigation.findNavController(view).navigate(R.id.action_booking_to_view_service, bundle);
                    } catch (Exception e) {
                        // Fallback navigation
                        Navigation.findNavController(view).navigate(R.id.view_service, bundle);
                    }
                }
            });
        }

        // Lắng nghe kết quả chọn dịch vụ từ BottomSheet (view_service)
        getParentFragmentManager().setFragmentResultListener("selected_service_key", getViewLifecycleOwner(), (requestKey, result) -> {
            if (MODE_RESCHEDULE.equals(currentMode)) return;
            String serviceName = result.getString("serviceName");
            double price = result.getDouble("servicePrice", 0.0);
            selectedServiceId = result.getString("serviceId");
            String serviceIdFromResult = selectedServiceId;

            // Đưa dịch vụ được chọn lên đầu danh sách topServices
            if (serviceIdFromResult != null) {
                ClinicServiceDto selectedDto = null;
                // Tìm trong topServices trước
                for (ClinicServiceDto dto : topServices) {
                    if (serviceIdFromResult.equals(dto.id)) {
                        selectedDto = dto;
                        break;
                    }
                }
                // Nếu chưa có trong topServices, tạo mới từ kết quả
                if (selectedDto == null) {
                    selectedDto = new ClinicServiceDto();
                    selectedDto.id = serviceIdFromResult;
                    selectedDto.name = serviceName;
                    selectedDto.price = price > 0 ? price : null;
                }
                // Đưa lên đầu: xóa nếu đã có, insert ở đầu
                topServices.remove(selectedDto);
                topServices.add(0, selectedDto);
                // Giữ tối đa 2 services
                while (topServices.size() > 2) {
                    topServices.remove(topServices.size() - 1);
                }
                // Cập nhật card UI
                if (topServices.size() > 0) {
                    ClinicServiceDto s1 = topServices.get(0);
                    if (tvServiceName1 != null) tvServiceName1.setText(s1.name != null ? s1.name : (serviceName != null ? serviceName : ""));
                    if (tvServicePrice1 != null) {
                        double p1 = s1.price != null ? s1.price : price;
                        if (p1 > 0) tvServicePrice1.setText(String.format(Locale.US, "$%.2f", p1));
                    }
                }
                if (topServices.size() > 1) {
                    ClinicServiceDto s2 = topServices.get(1);
                    if (tvServiceName2 != null) tvServiceName2.setText(s2.name != null ? s2.name : "");
                    if (tvServicePrice2 != null) {
                        if (s2.price != null && s2.price > 0) tvServicePrice2.setText(String.format(Locale.US, "$%.2f", s2.price));
                    }
                }
            } else {
                if (tvServiceName1 != null && serviceName != null) {
                    tvServiceName1.setText(serviceName);
                }
                if (tvServicePrice1 != null && price > 0) {
                    tvServicePrice1.setText(String.format(Locale.US, "$%.2f", price));
                }
            }
            highlightServiceSelection();
        });

        // DatePicker & TimePicker
        if (cardDatePicker != null) {
            cardDatePicker.setOnClickListener(v -> showDatePicker());
        }

        if (cardTimePicker != null) {
            cardTimePicker.setOnClickListener(v -> showTimePicker());
        }

        // Submit Button
        if (btnSubmit != null) {
            btnSubmit.setEnabled(MODE_RESCHEDULE.equals(currentMode));
            btnSubmit.setOnClickListener(v -> handleSubmit());
        }

        // 5. Tải dữ liệu ban đầu
        loadInitialData();
    }

    /**
     * Refresh clinic readiness/services/slots when the owner comes back to the
     * booking form, so vet changes take effect without an app restart.
     */
    @Override
    public void onResume() {
        super.onResume();
        if (resumedOnce) {
            loadClinicAndServices();
        }
        resumedOnce = true;
    }

    private void setupModeUI() {
        if (MODE_RESCHEDULE.equals(currentMode)) {
            if (tvBookingTitle != null) tvBookingTitle.setText("Reschedule Appointment");
            if (btnSubmit != null) btnSubmit.setText("Save Changes");

            // Reschedule must not change pet/service (and therefore price).
            // Keep only date + time selection visible.
            View view = getView();
            if (view != null) {
                int[] fixedSections = {
                        R.id.tv_select_pet_label,
                        R.id.rv_pets,
                        R.id.tv_select_service_label,
                        R.id.card_service_1,
                        R.id.card_service_2,
                        R.id.tv_view_all_services
                };
                for (int id : fixedSections) {
                    View section = view.findViewById(id);
                    if (section != null) section.setVisibility(View.GONE);
                }
            }
        } else {
            if (tvBookingTitle != null) tvBookingTitle.setText("Book Appointment");
            if (btnSubmit != null) btnSubmit.setText(getString(R.string.next));
        }
    }

    private void loadInitialData() {
        if (progressBar != null) progressBar.setVisibility(View.VISIBLE);

        // 1. Tải danh sách thú cưng
        petRepository.list(resource -> {
            if (resource != null && resource.isSuccess() && resource.getData() != null) {
                // Chỉ truyền selectedPetId nếu là Rebook/Reschedule (đã có giá trị sẵn)
                petAdapter.setPets(resource.getData(), selectedPetId);
                // KHÔNG tự gán selectedPetId khi MODE_NEW để buộc user phải chọn
            }
        });

        // 2. Nếu là Mode Reschedule, tải chi tiết lịch hẹn để điền sẵn
        if (MODE_RESCHEDULE.equals(currentMode) && appointmentId != null) {
            appointmentRepository.getAppointment(appointmentId, res -> {
                if (res != null && res.isSuccess() && res.getData() != null) {
                    AppointmentDto appt = res.getData();
                    clinicId = appt.getClinicId();
                    selectedPetId = appt.getPetId();
                    selectedServiceId = appt.getServiceId();

                    petAdapter.setSelectedPetId(selectedPetId);

                    // Điền ngày giờ cũ
                    if (appt.getAppointmentDate() != null) {
                        selectedDateStandard = appt.getAppointmentDate();
                        formatAndDisplayDate(selectedDateStandard);
                    }
                    if (appt.getAppointmentTime() != null) {
                        selectedTimeStandard = appt.getAppointmentTime();
                        formatAndDisplayTime(selectedTimeStandard);
                    }

                    // Tải thông tin phòng khám và dịch vụ
                    loadClinicAndServices();
                } else {
                    if (progressBar != null) progressBar.setVisibility(View.GONE);
                    Toast.makeText(requireContext(), "Unable to load appointment details", Toast.LENGTH_SHORT).show();
                }
            });
        } else {
            loadClinicAndServices();
        }
    }

    private void loadClinicAndServices() {
        if (clinicId == null || clinicId.isEmpty()) {
            if (progressBar != null) progressBar.setVisibility(View.GONE);
            return;
        }

        // Nếu đã có ngày (màn Reschedule prefill), tải ngay các khung giờ đã kín
        refreshBookedSlots();

        // Tải giờ mở cửa phòng khám
        clinicRepository.getClinic(clinicId, res -> {
            if (res != null && res.isSuccess() && res.getData() != null) {
                if (getView() == null) return;
                if (!MODE_RESCHEDULE.equals(currentMode)) {
                    boolean eligible = ClinicBooking.isBookable(res.getData());
                    btnSubmit.setEnabled(eligible);
                    if (!eligible) {
                        if (!resumedOnce) {
                            ClinicBooking.showComingSoon(requireContext());
                        } else {
                            Toast.makeText(requireContext(),
                                    R.string.clinic_not_ready,
                                    Toast.LENGTH_LONG).show();
                        }
                    }
                }
                if (clinicName == null || clinicName.isEmpty()) {
                    clinicName = res.getData().getName();
                }
                openingHours = res.getData().getOpeningHours();
                updateReceptionHoursNote();
            }
        });

        // Tải dịch vụ phòng khám
        clinicRepository.listClinicServices(clinicId, res -> {
            if (progressBar != null) progressBar.setVisibility(View.GONE);
            if (res != null && res.isSuccess() && res.getData() != null) {
                topServices.clear();
                List<ClinicServiceDto> allServices = res.getData();
                for (ClinicServiceDto service : allServices) {
                    if (service.id.equals(selectedServiceId)) {
                        topServices.add(service);
                        break;
                    }
                }
                for (ClinicServiceDto service : allServices) {
                    if (topServices.size() == 2) break;
                    if (!service.id.equals(selectedServiceId)) topServices.add(service);
                }

                // Cập nhật card dịch vụ nổi bật
                if (topServices.size() > 0) {
                    ClinicServiceDto s1 = topServices.get(0);
                    if (tvServiceName1 != null) tvServiceName1.setText(s1.name);
                    if (tvServicePrice1 != null) tvServicePrice1.setText(String.format(Locale.US, "$%.2f", s1.price));
                }
                if (topServices.size() > 1) {
                    ClinicServiceDto s2 = topServices.get(1);
                    if (tvServiceName2 != null) tvServiceName2.setText(s2.name);
                    if (tvServicePrice2 != null) tvServicePrice2.setText(String.format(Locale.US, "$%.2f", s2.price));
                }

                // Chỉ highlight nếu có selectedServiceId sẵn (Rebook/Reschedule)
                // Không tự gán selectedServiceId khi MODE_NEW
                highlightServiceSelection();
            }
        });
    }

    /**
     * Tải các khung giờ đã kín lịch của phòng khám trong ngày đang chọn.
     * Chỉ áp dụng kết quả nếu ngày hiện tại vẫn trùng với ngày đã gửi request.
     */
    private void refreshBookedSlots() {
        if (clinicId == null || clinicId.isEmpty()
                || selectedDateStandard == null || selectedDateStandard.isEmpty()) {
            return;
        }

        final String requestedDate = selectedDateStandard;
        fullHours.clear();

        appointmentRepository.getBookedSlots(clinicId, requestedDate, res -> {
            if (!isAdded()) return;
            if (!requestedDate.equals(selectedDateStandard)) return; // Ngày đã đổi, bỏ qua kết quả cũ
            if (res != null && res.isSuccess() && res.getData() != null) {
                fullHours.clear();
                List<Integer> hours = res.getData().getFullHours();
                if (hours != null) {
                    fullHours.addAll(hours);
                }
            }
        });
    }

    private void highlightServiceSelection() {
        int brandPrimary = ContextCompat.getColor(requireContext(), R.color.brand_primary);
        int brandTint = ContextCompat.getColor(requireContext(), R.color.brand_tint);
        int white = ContextCompat.getColor(requireContext(), R.color.white);
        int strokeMuted = ContextCompat.getColor(requireContext(), R.color.stroke_muted);

        boolean isFirstSelected = selectedServiceId != null && topServices.size() > 0 && selectedServiceId.equals(topServices.get(0).id);
        boolean isSecondSelected = selectedServiceId != null && topServices.size() > 1 && selectedServiceId.equals(topServices.get(1).id);

        if (cardService1 != null) {
            cardService1.setCardBackgroundColor(isFirstSelected ? brandTint : white);
            cardService1.setStrokeColor(isFirstSelected ? brandPrimary : strokeMuted);
            cardService1.setStrokeWidth(isFirstSelected ? 4 : 2);
        }

        if (cardService2 != null) {
            cardService2.setCardBackgroundColor(isSecondSelected ? brandTint : white);
            cardService2.setStrokeColor(isSecondSelected ? brandPrimary : strokeMuted);
            cardService2.setStrokeWidth(isSecondSelected ? 4 : 2);
        }
    }

    private void showDatePicker() {
        Calendar calendar = Calendar.getInstance();
        if (selectedDateStandard != null) {
            try {
                Date d = new SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(selectedDateStandard);
                if (d != null) calendar.setTime(d);
            } catch (Exception ignored) {}
        }

        DatePickerDialog datePickerDialog = new DatePickerDialog(
                requireContext(),
                (v, year, month, dayOfMonth) -> {
                    Calendar pickedCal = Calendar.getInstance();
                    pickedCal.set(year, month, dayOfMonth);

                    selectedDateStandard = String.format(Locale.US, "%04d-%02d-%02d", year, month + 1, dayOfMonth);
                    formatAndDisplayDate(selectedDateStandard);
                    updateReceptionHoursNote();
                    refreshBookedSlots();
                },
                calendar.get(Calendar.YEAR),
                calendar.get(Calendar.MONTH),
                calendar.get(Calendar.DAY_OF_MONTH)
        );
        datePickerDialog.getDatePicker().setMinDate(System.currentTimeMillis() - 1000);
        datePickerDialog.show();
    }

    private void formatAndDisplayDate(String yyyyMmDd) {
        try {
            Date date = new SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(yyyyMmDd);
            if (date != null && tvSelectedDate != null) {
                SimpleDateFormat displayFmt = new SimpleDateFormat("EEEE, MMM d, yyyy", Locale.US);
                tvSelectedDate.setText(displayFmt.format(date));
            }
        } catch (ParseException e) {
            if (tvSelectedDate != null) tvSelectedDate.setText(yyyyMmDd);
        }
    }

    private void showTimePicker() {
        Calendar calendar = Calendar.getInstance();
        int hour = 9;
        int minute = 30;

        if (selectedTimeStandard != null) {
            try {
                String[] parts = selectedTimeStandard.split(":");
                hour = Integer.parseInt(parts[0]);
                minute = Integer.parseInt(parts[1]);
            } catch (Exception ignored) {}
        }

        TimePickerDialog timePickerDialog = new TimePickerDialog(
                requireContext(),
                (v, selectedHour, selectedMinute) -> {
                    selectedTimeStandard = String.format(Locale.US, "%02d:%02d", selectedHour, selectedMinute);
                    formatAndDisplayTime(selectedTimeStandard);
                },
                hour,
                minute,
                false
        );
        timePickerDialog.show();
    }

    private void formatAndDisplayTime(String hhMm) {
        try {
            Date time = new SimpleDateFormat("HH:mm", Locale.US).parse(hhMm);
            if (time != null && tvSelectedTime != null) {
                SimpleDateFormat displayFmt = new SimpleDateFormat("hh:mm a", Locale.US);
                tvSelectedTime.setText(displayFmt.format(time));
            }
        } catch (ParseException e) {
            if (tvSelectedTime != null) tvSelectedTime.setText(hhMm);
        }
    }

    /**
     * Hiển thị dòng ghi chú giờ nhận khách theo ngày đang chọn
     */
    private void updateReceptionHoursNote() {
        if (tvClinicReceptionHours == null || selectedDateStandard == null || openingHours == null || openingHours.isEmpty()) {
            if (tvClinicReceptionHours != null) tvClinicReceptionHours.setVisibility(View.GONE);
            return;
        }

        try {
            Date date = new SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(selectedDateStandard);
            if (date == null) return;

            Calendar cal = Calendar.getInstance();
            cal.setTime(date);
            int dow = cal.get(Calendar.DAY_OF_WEEK) - 1; // 0 = Sun, 1 = Mon, ..., 6 = Sat

            OpeningHourDto match = null;
            for (OpeningHourDto oh : openingHours) {
                if (oh.getDayOfWeek() == dow) {
                    match = oh;
                    break;
                }
            }

            if (match == null || match.isClosed()) {
                tvClinicReceptionHours.setText("Clinic is closed on this day");
                tvClinicReceptionHours.setTextColor(ContextCompat.getColor(requireContext(), R.color.red_txt));
                tvClinicReceptionHours.setVisibility(View.VISIBLE);
            } else {
                String openStr = to12Hour(match.getOpenTime());
                String closeStr = to12Hour(match.getCloseTime());

                if (match.getBreakStart() != null && match.getBreakEnd() != null) {
                    String bStartStr = to12Hour(match.getBreakStart());
                    String bEndStr = to12Hour(match.getBreakEnd());
                    tvClinicReceptionHours.setText(String.format("Reception hours: %s - %s & %s - %s", openStr, bStartStr, bEndStr, closeStr));
                } else {
                    tvClinicReceptionHours.setText(String.format("Reception hours: %s - %s", openStr, closeStr));
                }
                tvClinicReceptionHours.setTextColor(ContextCompat.getColor(requireContext(), R.color.txt_secondary));
                tvClinicReceptionHours.setVisibility(View.VISIBLE);
            }
        } catch (Exception ignored) {
            tvClinicReceptionHours.setVisibility(View.GONE);
        }
    }

    private String to12Hour(String time24) {
        if (time24 == null) return "";
        try {
            Date d = new SimpleDateFormat("HH:mm", Locale.US).parse(time24.substring(0, 5));
            return d != null ? new SimpleDateFormat("hh:mm a", Locale.US).format(d) : time24;
        } catch (Exception e) {
            return time24;
        }
    }

    private void handleSubmit() {
        if (selectedPetId == null || selectedPetId.isEmpty()) {
            Toast.makeText(requireContext(), "Please select a pet", Toast.LENGTH_SHORT).show();
            return;
        }
        if (selectedServiceId == null || selectedServiceId.isEmpty()) {
            Toast.makeText(requireContext(), "Please select a service", Toast.LENGTH_SHORT).show();
            return;
        }
        if (selectedDateStandard == null || selectedDateStandard.isEmpty()) {
            Toast.makeText(requireContext(), "Please select an appointment date", Toast.LENGTH_SHORT).show();
            return;
        }
        if (selectedTimeStandard == null || selectedTimeStandard.isEmpty()) {
            Toast.makeText(requireContext(), "Please select an appointment time", Toast.LENGTH_SHORT).show();
            return;
        }

        if (!validateSelectedDateTime()) {
            return;
        }

        if (progressBar != null) progressBar.setVisibility(View.VISIBLE);
        if (btnSubmit != null) btnSubmit.setEnabled(false);

        if (MODE_RESCHEDULE.equals(currentMode)) {
            // Dời lịch hẹn
            RescheduleAppointmentRequest req = new RescheduleAppointmentRequest(
                    selectedDateStandard,
                    selectedTimeStandard
            );
            appointmentRepository.rescheduleAppointment(appointmentId, req, res -> {
                if (progressBar != null) progressBar.setVisibility(View.GONE);
                if (btnSubmit != null) btnSubmit.setEnabled(true);

                if (res != null && res.isSuccess()) {
                    Toast.makeText(requireContext(), "Appointment rescheduled successfully!", Toast.LENGTH_LONG).show();
                    try {
                        Navigation.findNavController(requireView()).navigate(R.id.action_reschedule_to_upcoming_appointment);
                    } catch (Exception e) {
                        Navigation.findNavController(requireView()).navigateUp();
                    }
                } else {
                    String msg = res != null && res.getMessage() != null ? res.getMessage() : "Failed to reschedule appointment";
                    Toast.makeText(requireContext(), msg, Toast.LENGTH_LONG).show();
                }
            });
        } else {
            // Chuyển sang màn hình Secure Payment (payment.java)
            String petName = "";
            if (petAdapter != null && petAdapter.getPets() != null) {
                for (PetDto p : petAdapter.getPets()) {
                    if (p != null && selectedPetId.equals(p.id)) {
                        petName = p.name != null ? p.name : "";
                        break;
                    }
                }
            }

            String serviceName = "";
            double servicePrice = 0.0;
            if (topServices != null) {
                for (com.example.nt118_group6_24520696_24521137.data.remote.dto.ClinicServiceDto s : topServices) {
                    if (s != null && selectedServiceId.equals(s.id)) {
                        serviceName = s.getName();
                        servicePrice = s.getPrice();
                        break;
                    }
                }
            }

            Bundle bundle = new Bundle();
            bundle.putString("petId", selectedPetId);
            bundle.putString("clinicId", clinicId);
            bundle.putString("serviceId", selectedServiceId);
            bundle.putString("appointmentDate", selectedDateStandard);
            bundle.putString("appointmentTime", selectedTimeStandard);
            bundle.putString("petName", petName);
            bundle.putString("serviceName", serviceName);
            bundle.putDouble("servicePrice", servicePrice);
            bundle.putString("clinicName", clinicName != null ? clinicName : "");

            if (progressBar != null) progressBar.setVisibility(View.GONE);
            if (btnSubmit != null) btnSubmit.setEnabled(true);

            try {
                Navigation.findNavController(requireView()).navigate(R.id.action_booking_to_payment, bundle);
            } catch (Exception e) {
                CreateAppointmentRequest req = new CreateAppointmentRequest(
                        selectedPetId,
                        clinicId,
                        selectedServiceId,
                        selectedDateStandard,
                        selectedTimeStandard,
                        "Pay at Clinic"
                );
                appointmentRepository.createAppointment(req, res -> {
                    if (res != null && res.isSuccess()) {
                        Toast.makeText(requireContext(), "Appointment booked successfully!", Toast.LENGTH_LONG).show();
                        try {
                            Navigation.findNavController(requireView()).navigate(R.id.upcoming_appointment);
                        } catch (Exception ex) {
                            Navigation.findNavController(requireView()).navigateUp();
                        }
                    } else {
                        if (res != null && AppointmentRepository.SLOT_FULLY_BOOKED_CODE.equals(res.getErrorCode())) {
                            Toast.makeText(requireContext(),
                                    AppointmentRepository.SLOT_FULLY_BOOKED_MESSAGE,
                                    Toast.LENGTH_SHORT).show();
                            return;
                        }
                        String msg = res != null && res.getMessage() != null ? res.getMessage() : "Failed to book appointment";
                        Toast.makeText(requireContext(), msg, Toast.LENGTH_LONG).show();
                    }
                });
            }
        }
    }

    private boolean validateSelectedDateTime() {
        try {
            Date dateTime = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
                    .parse(selectedDateStandard + " " + selectedTimeStandard);
            if (dateTime != null && dateTime.getTime() < System.currentTimeMillis()) {
                Toast.makeText(requireContext(),
                        "Cannot book an appointment in the past. Please choose a future time.",
                        Toast.LENGTH_LONG).show();
                return false;
            }

            if (openingHours != null && !openingHours.isEmpty()) {
                Date dateOnly = new SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(selectedDateStandard);
                if (dateOnly != null) {
                    Calendar cal = Calendar.getInstance();
                    cal.setTime(dateOnly);
                    int dow = cal.get(Calendar.DAY_OF_WEEK) - 1; // 0 = Sunday ... 6 = Saturday

                    OpeningHourDto match = null;
                    for (OpeningHourDto oh : openingHours) {
                        if (oh.getDayOfWeek() == dow) {
                            match = oh;
                            break;
                        }
                    }

                    if (match == null || match.isClosed()) {
                        Toast.makeText(requireContext(),
                                "Clinic is closed on this day. Please choose another date.",
                                Toast.LENGTH_LONG).show();
                        return false;
                    }

                    int targetMin = parseMinutes(selectedTimeStandard);
                    int openMin = parseMinutes(match.getOpenTime());
                    int closeMin = parseMinutes(match.getCloseTime());

                    if (targetMin < openMin || targetMin >= closeMin) {
                        String openHm = match.getOpenTime() != null && match.getOpenTime().length() >= 5
                                ? match.getOpenTime().substring(0, 5) : match.getOpenTime();
                        String closeHm = match.getCloseTime() != null && match.getCloseTime().length() >= 5
                                ? match.getCloseTime().substring(0, 5) : match.getCloseTime();
                        Toast.makeText(requireContext(),
                                "Selected time is outside clinic operating hours. Please pick another slot",
                                Toast.LENGTH_LONG).show();
                        return false;
                    }

                    if (match.getBreakStart() != null && match.getBreakEnd() != null) {
                        int breakStartMin = parseMinutes(match.getBreakStart());
                        int breakEndMin = parseMinutes(match.getBreakEnd());
                        if (targetMin >= breakStartMin && targetMin < breakEndMin) {
                            Toast.makeText(requireContext(),
                                    "Clinic is on lunch break during this time. Please pick another slot.",
                                    Toast.LENGTH_LONG).show();
                            return false;
                        }
                    }
                }
            }

            // Khung giờ đã kín lịch (theo sức chứa của phòng khám)
            int selectedHour = parseMinutes(selectedTimeStandard) / 60;
            if (fullHours.contains(selectedHour)) {
                Toast.makeText(requireContext(),
                        AppointmentRepository.SLOT_FULLY_BOOKED_MESSAGE,
                        Toast.LENGTH_SHORT).show();
                return false;
            }
        } catch (Exception e) {
            Toast.makeText(requireContext(), "Invalid date or time selected.", Toast.LENGTH_SHORT).show();
            return false;
        }
        return true;
    }

    private int parseMinutes(String hhMm) {
        if (hhMm == null || !hhMm.contains(":")) return 0;
        String[] parts = hhMm.trim().split(":");
        int h = Integer.parseInt(parts[0]);
        int m = Integer.parseInt(parts[1]);
        return h * 60 + m;
    }
}
