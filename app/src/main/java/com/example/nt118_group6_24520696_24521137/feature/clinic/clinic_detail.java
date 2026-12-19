package com.example.nt118_group6_24520696_24521137.feature.clinic;

import com.example.nt118_group6_24520696_24521137.R;
import android.content.Context;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;

import com.bumptech.glide.Glide;
import com.example.nt118_group6_24520696_24521137.data.ImageUtils;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.ClinicDetailDto;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.ClinicServiceDto;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.OpeningHourDto;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.ReviewDto;
import com.example.nt118_group6_24520696_24521137.data.repository.ClinicRepository;
import com.example.nt118_group6_24520696_24521137.data.repository.Resource;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;

import java.util.List;
import java.util.Locale;

public class clinic_detail extends Fragment {

    private String clinicId;
    private ClinicDetailDto currentDetail;
    private ClinicRepository repository;

    private TextView tvNameHeader, tvRating, tvPhoneValue, tvAddressValue, tvViewAllReviews;
    private TextView tvWeekdayHours, tvSatHours, tvWeekdayLabel, tvSatLabel;
    private ImageView imgClinicPhoto;
    private ChipGroup chipGroupServices;
    private View btnBookAppointment;
    private boolean resumedOnce;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_clinic_detail, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        repository = ClinicRepository.getInstance(requireContext());

        if (getArguments() != null) {
            clinicId = getArguments().getString("clinicId");
        }

        // Ánh xạ View
        tvNameHeader = view.findViewById(R.id.tv_clinic_name_header);
        imgClinicPhoto = view.findViewById(R.id.img_clinic_photo);
        tvRating = view.findViewById(R.id.tv_rating);
        tvViewAllReviews = view.findViewById(R.id.tv_view_all_reviews);
        tvPhoneValue = view.findViewById(R.id.tv_phone_value);
        tvAddressValue = view.findViewById(R.id.tv_address_value);
        tvWeekdayHours = view.findViewById(R.id.tv_hours_weekday_value);
        tvSatHours = view.findViewById(R.id.tv_hours_sat_value);
        chipGroupServices = view.findViewById(R.id.chip_group_services);
        tvWeekdayLabel = view.findViewById(R.id.tv_hours_weekday_label);
        tvSatLabel = view.findViewById(R.id.tv_hours_sat_label);

        view.findViewById(R.id.card_back).setOnClickListener(v ->
                Navigation.findNavController(view).navigateUp());

        if (tvViewAllReviews != null) {
            tvViewAllReviews.setOnClickListener(v -> {
                Bundle bundle = new Bundle();
                bundle.putString("clinicId", clinicId);
                if (tvNameHeader != null && tvNameHeader.getText() != null) {
                    bundle.putString("clinicName", tvNameHeader.getText().toString());
                }
                Navigation.findNavController(view).navigate(R.id.action_clinic_detail_to_review, bundle);
            });
        }

        btnBookAppointment = view.findViewById(R.id.btn_book_appointment);
        btnBookAppointment.setEnabled(true);
        btnBookAppointment.setAlpha(0.5f);
        btnBookAppointment.setOnClickListener(v -> {
            if (!ClinicBooking.isBookable(currentDetail)) {
                ClinicBooking.showComingSoon(requireContext());
                return;
            }
            Bundle bundle = new Bundle();
            bundle.putString("clinicId", clinicId);
            Navigation.findNavController(view).navigate(R.id.action_clinic_detail_to_booking, bundle);
        });

        View.OnClickListener openMapListener = v -> {
            Bundle bundle = new Bundle();
            bundle.putString("clinicId", clinicId);
            bundle.putBoolean("autoDirections", true);
            if (currentDetail != null) {
                if (currentDetail.getLatitude() != null) {
                    bundle.putDouble("targetLat", currentDetail.getLatitude());
                }
                if (currentDetail.getLongitude() != null) {
                    bundle.putDouble("targetLng", currentDetail.getLongitude());
                }
            }
            Navigation.findNavController(view).navigate(R.id.action_clinic_detail_to_map, bundle);
        };

        View btnDirections = view.findViewById(R.id.btn_directions);
        if (btnDirections != null) {
            btnDirections.setOnClickListener(openMapListener);
        }
        View cardAddress = view.findViewById(R.id.card_address);
        if (cardAddress != null) {
            cardAddress.setOnClickListener(openMapListener);
        }

        if (clinicId != null && !clinicId.isEmpty()) {
            loadClinicData(clinicId);
            loadClinicServices(clinicId);
            loadClinicReviews(clinicId);
        }
    }

    /**
     * Re-read the clinic when the owner returns to this screen so a fresh vet
     * configuration (address/phone/hours/service/future slot) is reflected.
     */
    @Override
    public void onResume() {
        super.onResume();
        if (resumedOnce && isAdded() && clinicId != null && !clinicId.isEmpty()) {
            loadClinicData(clinicId);
            loadClinicServices(clinicId);
        }
        resumedOnce = true;
    }

    private void loadClinicData(String id) {
        repository.getClinic(id, result -> {
            if (!isAdded()) return;

            if (result.getStatus() == Resource.Status.SUCCESS) {
                ClinicDetailDto detail = result.getData();
                if (detail != null) {
                    bindClinicData(detail);
                }
            } else if (result.getStatus() == Resource.Status.ERROR) {
                Toast.makeText(requireContext(), result.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void loadClinicReviews(String id) {
        repository.listClinicReviews(id, result -> {
            if (!isAdded()) return;

            if (result.getStatus() == Resource.Status.SUCCESS && result.getData() != null) {
                List<ReviewDto> reviews = result.getData();
                if (tvViewAllReviews != null) {
                    tvViewAllReviews.setText(reviews.isEmpty() ? "View All" : "View All (" + reviews.size() + ")");
                }
                if (!reviews.isEmpty() && tvRating != null) {
                    double total = 0;
                    for (ReviewDto r : reviews) {
                        total += r.getRating();
                    }
                    double avg = total / reviews.size();
                    tvRating.setText(String.format(Locale.US, "%.1f", avg));
                }
            }
        });
    }

    private void bindClinicData(ClinicDetailDto detail) {
        if (getView() == null) return;
        this.currentDetail = detail;
        boolean ready = ClinicBooking.isBookable(detail);
        if (btnBookAppointment != null) {
            // Keep the button clickable so tapping it can explain "Coming soon",
            // but visually mark it as disabled while the clinic is being set up.
            btnBookAppointment.setEnabled(true);
            btnBookAppointment.setAlpha(ready ? 1f : 0.5f);
        }
        if (tvNameHeader != null) tvNameHeader.setText(detail.getName());
        if (tvRating != null) tvRating.setText(String.format(Locale.US, "%.1f", detail.getRating()));
        if (tvViewAllReviews != null && detail.getReviewCount() > 0) {
            tvViewAllReviews.setText("View All (" + detail.getReviewCount() + ")");
        }
        if (tvPhoneValue != null) tvPhoneValue.setText(detail.getPhoneNumber() != null ? detail.getPhoneNumber() : "N/A");
        if (tvAddressValue != null) tvAddressValue.setText(detail.getAddress() != null ? detail.getAddress() : "N/A");

        if (imgClinicPhoto != null && detail.getAvatarUrl() != null && !detail.getAvatarUrl().isEmpty()) {
            Glide.with(this)
                    .load(ImageUtils.fullUrl(detail.getAvatarUrl().trim()))
                    .centerCrop()
                    .into(imgClinicPhoto);
        }

        // Hiển thị giờ mở cửa
        List<OpeningHourDto> hours = detail.getOpeningHours();
        if (hours != null && !hours.isEmpty()) {
            OpeningHourDto mon = null, sat = null;
            for (OpeningHourDto h : hours) {
                if (h.getDayOfWeek() == 1) mon = h;
                else if (h.getDayOfWeek() == 6) sat = h;
            }

            String weekdayStr = (mon != null && !mon.isClosed())
                    ? formatTimeRange(mon.getOpenTime(), mon.getCloseTime()) : "Closed";
            String satStr = (sat != null && !sat.isClosed())
                    ? formatTimeRange(sat.getOpenTime(), sat.getCloseTime()) : "Closed";

            if (weekdayStr.equals(satStr)) {
                // Giờ Thứ 7 giống Thứ 2 - Thứ 6 -> Gộp thành 1 dòng cho gọn
                tvWeekdayLabel.setText("Monday - Saturday");
                tvWeekdayHours.setText(weekdayStr);
                tvSatLabel.setVisibility(View.GONE);
                tvSatHours.setVisibility(View.GONE);
            } else {
                // Giờ khác nhau -> Tách 2 dòng như cũ
                tvWeekdayLabel.setText("Monday - Friday");
                tvWeekdayHours.setText(weekdayStr);
                tvSatLabel.setVisibility(View.VISIBLE);
                tvSatHours.setVisibility(View.VISIBLE);
                tvSatLabel.setText("Saturday");
                tvSatHours.setText(satStr);
            }
        }
    }

    private void loadClinicServices(String id) {
        repository.listClinicServices(id, result -> {
            if (!isAdded()) return;

            if (result.getStatus() == Resource.Status.SUCCESS && result.getData() != null) {
                List<ClinicServiceDto> services = result.getData();
                if (chipGroupServices != null) {
                    chipGroupServices.removeAllViews();
                    Context ctx = requireContext();
                    float density = getResources().getDisplayMetrics().density;

                    List<ClinicServiceDto> displayServices = services.subList(0, Math.min(5, services.size()));
                    for (ClinicServiceDto s : displayServices) {
                        Chip chip = new Chip(ctx);
                        chip.setText(s.getName());
                        chip.setTextSize(13);
                        chip.setTypeface(androidx.core.content.res.ResourcesCompat.getFont(ctx, R.font.figtree));
                        chip.setTextColor(ContextCompat.getColor(ctx, R.color.txt_secondary));
                        chip.setChipBackgroundColorResource(R.color.white);
                        chip.setChipStrokeColorResource(R.color.stroke_muted);
                        chip.setChipStrokeWidth(1f * density);
                        chip.setChipCornerRadius(12f * density);

                        // Dòng quan trọng nhất để thu gọn khoảng cách dọc giữa các chip
                        chip.setEnsureMinTouchTargetSize(false);

                        chip.setClickable(false);
                        chip.setCheckable(false);
                        chipGroupServices.addView(chip);
                    }
                }
            }
        });
    }

    private String formatTimeRange(String open, String close) {
        if (open == null || close == null) return "8:00 AM - 8:00 PM";
        String o = formatTime(open);
        String c = formatTime(close);
        return o + " - " + c;
    }

    private String formatTime(String time) {
        try {
            String[] parts = time.split(":");
            int h = Integer.parseInt(parts[0]);
            int m = Integer.parseInt(parts[1]);
            String amPm = h >= 12 ? "PM" : "AM";
            int h12 = h % 12;
            if (h12 == 0) h12 = 12;
            return String.format(Locale.getDefault(), "%d:%02d %s", h12, m, amPm);
        } catch (Exception e) {
            return time;
        }
    }
}
