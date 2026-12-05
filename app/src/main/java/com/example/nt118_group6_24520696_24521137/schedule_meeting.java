package com.example.nt118_group6_24520696_24521137;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.recyclerview.widget.RecyclerView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.AppointmentDto;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.Pet.PetDto;
import com.example.nt118_group6_24520696_24521137.data.repository.AppointmentRepository;
import com.example.nt118_group6_24520696_24521137.data.repository.PetRepository;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

public class schedule_meeting extends Fragment {
    private TextView[] dayLabels, dayNumbers;
    private LinearLayout[] dayCards;
    private LinearLayout timeline;
    private TextView status;
    private String selectedPetId, selectedDate;
    private AppointmentRepository appointmentRepository;
    private int appointmentGeneration;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle state) {
        return inflater.inflate(R.layout.fragment_schedule_meeting, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        super.onViewCreated(view, state);
        appointmentRepository = new AppointmentRepository(requireContext());
        selectedDate = state == null ? dateAt(0) : state.getString("date", dateAt(0));
        Bundle selection = state == null ? getArguments() : state;
        String requestedPetId = selection == null ? null : selection.getString("pet_id");
        selectedPetId = null;
        timeline = view.findViewById(R.id.layout_timeline);
        status = view.findViewById(R.id.appointment_status);

        TextView daily = view.findViewById(R.id.tv_tab_daily);
        if (daily != null) {
            daily.setOnClickListener(v ->
                    Navigation.findNavController(view).navigate(R.id.action_schedule_meeting_to_schedule_care));
        }

        RecyclerView chips = view.findViewById(R.id.recycler_appointment_pets);
        HomePetAdapter adapter = new HomePetAdapter(false, petId -> {
            selectedPetId = petId;
            renderAppointments();
        });
        chips.setAdapter(adapter);
        dayCards = new LinearLayout[]{
                view.findViewById(R.id.day_mon), view.findViewById(R.id.day_tue), view.findViewById(R.id.day_wed),
                view.findViewById(R.id.day_thu), view.findViewById(R.id.day_fri), view.findViewById(R.id.day_sat)};
        dayLabels = new TextView[]{
                view.findViewById(R.id.tv_day_mon_label), view.findViewById(R.id.tv_day_tue_label),
                view.findViewById(R.id.tv_day_wed_label), view.findViewById(R.id.tv_day_thu_label),
                view.findViewById(R.id.tv_day_fri_label), view.findViewById(R.id.tv_day_sat_label)};
        dayNumbers = new TextView[]{
                view.findViewById(R.id.tv_day_mon_num), view.findViewById(R.id.tv_day_tue_num),
                view.findViewById(R.id.tv_day_wed_num), view.findViewById(R.id.tv_day_thu_num),
                view.findViewById(R.id.tv_day_fri_num), view.findViewById(R.id.tv_day_sat_num)};
        for (int i = 0; i < dayCards.length; i++) {
            final int index = i;
            dayCards[i].setOnClickListener(v -> selectDate(index));
        }
        renderDates(view);
        new PetRepository(requireContext()).list(result -> {
            if (getView() != view) return;
            if (!result.isSuccess() || result.getData() == null) {
                showStatus(R.string.schedule_pet_load_error);
                return;
            }
            List<PetDto> pets = result.getData();
            for (int i = 0; i < pets.size(); i++) {
                if (requestedPetId != null && requestedPetId.equals(pets.get(i).id)) {
                    selectedPetId = requestedPetId;
                    chips.scrollToPosition(i);
                    break;
                }
            }
            adapter.setData(pets, selectedPetId);
            renderAppointments();
        });
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle state) {
        super.onSaveInstanceState(state);
        state.putString("pet_id", selectedPetId);
        state.putString("date", selectedDate);
    }

    private String dateAt(int offset) {
        Calendar date = Calendar.getInstance();
        date.add(Calendar.DAY_OF_YEAR, offset);
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(date.getTime());
    }

    private void renderDates(View view) {
        TextView title = view.findViewById(R.id.tv_schedule_title);
        if (title != null) {
            title.setText("My Schedule");
        }

        TextView tvMonthYear = view.findViewById(R.id.tv_month_year);
        if (tvMonthYear != null) {
            SimpleDateFormat sdf = new SimpleDateFormat("MMMM yyyy", Locale.US);
            tvMonthYear.setText(sdf.format(new java.util.Date()));
        }

        for (int i = 0; i < dayCards.length; i++) {
            Calendar date = Calendar.getInstance();
            date.add(Calendar.DAY_OF_YEAR, i);
            dayLabels[i].setText(new SimpleDateFormat("EEE", Locale.US).format(date.getTime()));
            dayNumbers[i].setText(String.valueOf(date.get(Calendar.DAY_OF_MONTH)));
            boolean selected = dateAt(i).equals(selectedDate);
            dayCards[i].setBackgroundResource(selected ? R.drawable.bg_calendar_active : R.drawable.bg_calendar_inactive);
            dayLabels[i].setTextColor(ContextCompat.getColor(requireContext(),
                    selected ? R.color.white : R.color.txt_secondary));
            dayNumbers[i].setTextColor(ContextCompat.getColor(requireContext(),
                    selected ? R.color.white : R.color.txt_primary));
        }
    }

    private void selectDate(int index) {
        selectedDate = dateAt(index);
        renderDates(requireView());
        renderAppointments();
    }

    private void showStatus(int message) {
        status.setText(message);
        status.setVisibility(View.VISIBLE);
    }

    private void renderAppointments() {
        int generation = ++appointmentGeneration;
        timeline.removeAllViews();
        if (selectedPetId == null) {
            showStatus(R.string.appointment_select_pet);
            return;
        }
        status.setVisibility(View.GONE);
        String petId = selectedPetId;
        String date = selectedDate;
        appointmentRepository.listAppointments("upcoming", petId, result -> {
            if (getView() == null || generation != appointmentGeneration) return;
            if (result.getData() == null) {
                showStatus(R.string.schedule_appointment_load_error);
                return;
            }
            for (AppointmentDto booking : result.getData()) {
                if (!petId.equals(booking.getPetId()) || !date.equals(booking.getAppointmentDate())) continue;
                View row = getLayoutInflater().inflate(R.layout.item_schedule_appointment, timeline, false);
                ((TextView) row.findViewById(R.id.appointment_row_time)).setText(formatTime(booking.getAppointmentTime()));
                ((TextView) row.findViewById(R.id.appointment_row_title)).setText(booking.getServiceName());
                ((TextView) row.findViewById(R.id.appointment_row_clinic)).setText(booking.getClinicName());
                if (timeline.getChildCount() > 0) {
                    LinearLayout.LayoutParams params = (LinearLayout.LayoutParams) row.getLayoutParams();
                    params.topMargin = Math.round(16 * getResources().getDisplayMetrics().density);
                }
                timeline.addView(row);
            }
            if (timeline.getChildCount() == 0) showStatus(R.string.schedule_no_appointments);
        });
    }

    @Override
    public void onDestroyView() {
        appointmentGeneration++;
        super.onDestroyView();
    }

    private String formatTime(String value) {
        try {
            return new SimpleDateFormat("h:mm a", Locale.US)
                    .format(new SimpleDateFormat("HH:mm", Locale.US).parse(value));
        } catch (Exception ignored) {
            return value == null ? "" : value;
        }
    }
}