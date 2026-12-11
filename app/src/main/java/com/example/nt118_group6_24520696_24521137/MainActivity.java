package com.example.nt118_group6_24520696_24521137;

import com.example.nt118_group6_24520696_24521137.feature.appointment.AppointmentReminders;
import com.example.nt118_group6_24520696_24521137.feature.schedule.Reminders;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.navigation.NavController;
import androidx.navigation.fragment.NavHostFragment;

import com.example.nt118_group6_24520696_24521137.data.remote.dto.AppointmentDto;
import com.example.nt118_group6_24520696_24521137.data.repository.PaymentRepository;

public class MainActivity extends AppCompatActivity {

    private ImageView imgNavHome, imgNavSchedule, imgNavHealth, imgNavClinic, imgNavProfile;
    private TextView tvNavHome, tvNavSchedule, tvNavHealth, tvNavClinic, tvNavProfile;
    private View navItemHome, navItemSchedule, navItemHealth, navItemClinic, navItemProfile;
    private View bottomNavContainer;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);

        View mainLayout = findViewById(R.id.layout_main_activity);
        bottomNavContainer = findViewById(R.id.bottom_nav_container);

        imgNavHome = findViewById(R.id.img_nav_home);
        imgNavSchedule = findViewById(R.id.img_nav_schedule);
        imgNavHealth = findViewById(R.id.img_nav_health);
        imgNavClinic = findViewById(R.id.img_nav_clinic);
        imgNavProfile = findViewById(R.id.img_nav_profile);

        tvNavHome = findViewById(R.id.tv_nav_home);
        tvNavSchedule = findViewById(R.id.tv_nav_schedule);
        tvNavHealth = findViewById(R.id.tv_nav_health);
        tvNavClinic = findViewById(R.id.tv_nav_clinic);
        tvNavProfile = findViewById(R.id.tv_nav_profile);

        navItemHome = findViewById(R.id.nav_item_home);
        navItemSchedule = findViewById(R.id.nav_item_schedule);
        navItemHealth = findViewById(R.id.nav_item_health);
        navItemClinic = findViewById(R.id.nav_item_clinic);
        navItemProfile = findViewById(R.id.nav_item_profile);

        ViewCompat.setOnApplyWindowInsetsListener(mainLayout, (v, windowInsets) -> {
            Insets systemBars = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars());

            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return windowInsets;
        });

        NavHostFragment navHostFragment = (NavHostFragment) getSupportFragmentManager()
                .findFragmentById(R.id.fragment_container);

        if (navHostFragment != null) {
            NavController navController = navHostFragment.getNavController();

            navController.addOnDestinationChangedListener((controller, destination, arguments) -> {
                int id = destination.getId();

                if (id == R.id.startup ||
                        id == R.id.startup_onboarding_one ||
                        id == R.id.startup_onboarding_two ||
                        id == R.id.startup_onboarding_three ||
                        id == R.id.auth_login ||
                        id == R.id.auth_signup ||
                        id == R.id.auth_forgot_pwd ||
                        id == R.id.auth_otp ||
                        id == R.id.auth_new_pwd ||
                        id == R.id.health_qr ||
                        id == R.id.home_chat) {

                    if (bottomNavContainer != null) {
                        bottomNavContainer.setVisibility(View.GONE);
                    }
                    setSelectedNav(-1);
                } else {
                    if (bottomNavContainer != null) {
                        bottomNavContainer.setVisibility(View.VISIBLE);
                    }

                    if (id == R.id.home) {
                        reminderSettings();
                        AppointmentReminders.sync(this);
                        if (getIntent().hasExtra("reminder_date") || getIntent().hasExtra("appointment_owner"))
                            mainLayout.post(this::openReminder);
                        setSelectedNav(0);
                    } else if (id == R.id.schedule_care || id == R.id.schedule_add || id == R.id.schedule_meeting) {
                        setSelectedNav(1);
                    } else if (id == R.id.health || id == R.id.health_test || id == R.id.health_medication) {
                        setSelectedNav(2);
                    } else if (id == R.id.finding_clinic ||
                            id == R.id.clinic_detail ||
                            id == R.id.upcoming_appointment ||
                            id == R.id.history_appointment ||
                            id == R.id.booking ||
                            id == R.id.payment ||
                            id == R.id.confirmation ||
                            id == R.id.reschedule ||
                            id == R.id.review) {
                        setSelectedNav(3);
                    } else if (id == R.id.profile_user ||
                            id == R.id.profile_user_edit ||
                            id == R.id.profile_pet ||
                            id == R.id.profile_pet_add ||
                            id == R.id.profile_pet_edit ||
                            id == R.id.profile_pet_edit_detail) {
                        setSelectedNav(4);
                    }
                }
            });

            // GÁN SỰ KIỆN CLICK CHUYỂN TAB
            if (navItemHome != null) navItemHome.setOnClickListener(v -> navController.navigate(R.id.home));
            if (navItemSchedule != null) navItemSchedule.setOnClickListener(v -> navController.navigate(R.id.schedule_care));
            if (navItemHealth != null) navItemHealth.setOnClickListener(v -> navController.navigate(R.id.health));
            if (navItemClinic != null) navItemClinic.setOnClickListener(v -> navController.navigate(R.id.finding_clinic));
            if (navItemProfile != null) navItemProfile.setOnClickListener(v -> navController.navigate(R.id.profile_user));
        }

        openPaymentResult();
    }

    @Override protected void onNewIntent(android.content.Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        openPaymentResult();
        openReminder();
    }

    /**
     * Nhận kết quả từ pettie://payment-result?status=...&appointmentId=...&method=...
     * (do backend redirect về sau khi Stripe Checkout hoàn tất) và đưa người dùng
     * tới màn hình Confirmation với dữ liệu lịch hẹn mới nhất.
     */
    private void openPaymentResult() {
        android.content.Intent intent = getIntent();
        String status = intent.getStringExtra("payment_result_status");
        String appointmentId = intent.getStringExtra("payment_result_appointment_id");
        String method = intent.getStringExtra("payment_result_method");

        Uri data = intent.getData();
        if (status == null && data != null
                && "pettie".equalsIgnoreCase(data.getScheme())
                && "payment-result".equalsIgnoreCase(data.getHost())) {
            status = data.getQueryParameter("status");
            appointmentId = data.getQueryParameter("appointmentId");
            method = data.getQueryParameter("method");
        }
        if (status == null) return;

        intent.removeExtra("payment_result_status");
        intent.removeExtra("payment_result_appointment_id");
        intent.removeExtra("payment_result_method");
        if (data != null) intent.setData(null);

        NavHostFragment host = (NavHostFragment) getSupportFragmentManager()
                .findFragmentById(R.id.fragment_container);
        NavController navController = host != null ? host.getNavController() : null;
        if (navController == null) return;

        Bundle args = new Bundle();
        args.putString("bookingId", appointmentId);
        args.putString("paymentMethod", method);

        if (!"success".equalsIgnoreCase(status)) {
            Toast.makeText(this, "Payment was cancelled or not completed", Toast.LENGTH_LONG).show();
            try {
                navController.navigate(R.id.upcoming_appointment);
            } catch (Exception ignored) {
            }
            return;
        }

        if (appointmentId == null || appointmentId.trim().isEmpty()) {
            try {
                navController.navigate(R.id.confirmation, args);
            } catch (Exception ignored) {
            }
            return;
        }

        final String finalMethod = method;
        PaymentRepository.getInstance(this).getPaymentStatus(appointmentId, res -> {
            if (res != null && res.isSuccess() && res.getData() != null) {
                AppointmentDto appt = res.getData();
                args.putString("bookingId", appt.getBookingCode() != null ? appt.getBookingCode() : appt.getId());
                args.putString("customerName", appt.getCustomerName());
                args.putString("customerEmail", appt.getCustomerEmail());
                args.putString("clinicName", appt.getClinicName());
                args.putString("petName", appt.getPetName());
                args.putString("serviceName", appt.getServiceName());
                args.putString("appointmentDate", appt.getAppointmentDate());
                args.putString("appointmentTime", appt.getAppointmentTime());
                String paymentMethod = appt.getPaymentMethod();
                args.putString("paymentMethod",
                        paymentMethod != null && !paymentMethod.trim().isEmpty() ? paymentMethod : finalMethod);
            }
            try {
                navController.navigate(R.id.confirmation, args);
            } catch (Exception e) {
                try {
                    navController.navigate(R.id.confirmation);
                } catch (Exception ignored) {
                }
            }
        });
    }

    @Override protected void onResume() {
        super.onResume();
        AppointmentReminders.sync(this);
    }

    @Override public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grants) {
        super.onRequestPermissionsResult(requestCode, permissions, grants);
        if (requestCode == 31) AppointmentReminders.sync(this);
    }

    private void openReminder() {
        String appointmentOwner = getIntent().getStringExtra("appointment_owner");
        if (appointmentOwner != null) {
            getIntent().removeExtra("appointment_owner");
            NavHostFragment host = (NavHostFragment) getSupportFragmentManager().findFragmentById(R.id.fragment_container);
            if (host != null && appointmentOwner.equals(Reminders.owner(this))) host.getNavController().navigate(R.id.upcoming_appointment);
            return;
        }
        android.content.Intent intent = getIntent();
        String date = intent.getStringExtra("reminder_date");
        intent.removeExtra("reminder_date");
        String owner = Reminders.owner(this);
        if (owner.isEmpty() || !owner.equals(intent.getStringExtra("reminder_owner"))
                || date == null || !date.equals(com.example.nt118_group6_24520696_24521137.data.DateUtils.api(date))) return;
        Bundle args = new Bundle();
        args.putString("reminder_date", date);
        args.putString("task_id", intent.getStringExtra("reminder_task"));
        NavHostFragment host = (NavHostFragment) getSupportFragmentManager().findFragmentById(R.id.fragment_container);
        if (host != null) host.getNavController().navigate(R.id.schedule_care, args);
    }

    private void reminderSettings() {
        android.content.SharedPreferences settings = getSharedPreferences("reminder_settings", MODE_PRIVATE);
        if (android.os.Build.VERSION.SDK_INT >= 33 && !settings.getBoolean("asked", false)
                && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            settings.edit().putBoolean("asked", true).apply();
            requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS}, 31);
        }
        if (android.os.Build.VERSION.SDK_INT >= 31 && !getSystemService(android.app.AlarmManager.class).canScheduleExactAlarms()
                && !settings.getBoolean("timing_notice", false)) {
            settings.edit().putBoolean("timing_notice", true).apply();
            android.widget.Toast.makeText(this, "Task reminders may arrive late. Enable Alarms & reminders for PETTIE in Settings for precise timing.", android.widget.Toast.LENGTH_LONG).show();
        }
    }

    private void setSelectedNav(int index) {
        int activeColor = 0xFF4599C4;
        int inactiveColor = 0xFF94A3B8;

        imgNavHome.setImageResource(R.drawable.ic_home_inactive);
        imgNavSchedule.setImageResource(R.drawable.ic_schedule_inactive);
        imgNavHealth.setImageResource(R.drawable.ic_health_inactive);
        imgNavClinic.setImageResource(R.drawable.ic_clinic_inactive);
        imgNavProfile.setImageResource(R.drawable.ic_profile_inactive);

        tvNavHome.setTextColor(inactiveColor);
        tvNavSchedule.setTextColor(inactiveColor);
        tvNavHealth.setTextColor(inactiveColor);
        tvNavClinic.setTextColor(inactiveColor);
        tvNavProfile.setTextColor(inactiveColor);

        if (index == 0) {
            imgNavHome.setImageResource(R.drawable.ic_home_active);
            tvNavHome.setTextColor(activeColor);
        } else if (index == 1) {
            imgNavSchedule.setImageResource(R.drawable.ic_schedule_active);
            tvNavSchedule.setTextColor(activeColor);
        } else if (index == 2) {
            imgNavHealth.setImageResource(R.drawable.ic_health_active);
            tvNavHealth.setTextColor(activeColor);
        } else if (index == 3) {
            imgNavClinic.setImageResource(R.drawable.ic_clinic_active);
            tvNavClinic.setTextColor(activeColor);
        } else if (index == 4) {
            imgNavProfile.setImageResource(R.drawable.ic_profile_active);
            tvNavProfile.setTextColor(activeColor);
        }
    }
}