package com.example.nt118_group6_24520696_24521137;

import android.os.Bundle;
import android.app.DatePickerDialog;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.AppointmentDto;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.Pet.PetDto;
import com.example.nt118_group6_24520696_24521137.data.repository.AppointmentRepository;
import com.example.nt118_group6_24520696_24521137.data.repository.PetRepository;
import androidx.recyclerview.widget.RecyclerView;
import androidx.recyclerview.widget.LinearLayoutManager;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

public class schedule_meeting extends Fragment {
    private final Calendar anchor = Calendar.getInstance();
    private String selectedPetId, selectedDate;
    private LinearLayout[] dayCards;
    private TextView[] dayLabels, dayNumbers;
    private HomePetAdapter petAdapter;
    private final List<PetDto> pets = new ArrayList<>();
    private List<AppointmentDto> appointments = new ArrayList<>();
    private int generation;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle state) {
        return inflater.inflate(R.layout.fragment_schedule_meeting, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        super.onViewCreated(view, state);
        Bundle args = state != null ? state : getArguments();
        if (args != null && selectedDate == null) {
            selectedPetId = args.getString("pet_id");
            String day = args.getString("appointmentDate");
            if (day != null) {
                try { anchor.setTime(new SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(day)); }
                catch (java.text.ParseException ignored) { }
            }
        }
        if (selectedDate == null) selectedDate = dateAt(0);
        RecyclerView chips = view.findViewById(R.id.scroll_pets);
        chips.setLayoutManager(new LinearLayoutManager(requireContext(), RecyclerView.HORIZONTAL, false));
        petAdapter = new HomePetAdapter(false, petId -> {
            selectedPetId = petId;
            renderAppointments();
        });
        chips.setAdapter(petAdapter);

        TextView daily = view.findViewById(R.id.tv_tab_daily);
        if (daily != null) {
            daily.setOnClickListener(v ->
                    Navigation.findNavController(view).navigate(R.id.action_schedule_meeting_to_schedule_care));
        }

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
        view.findViewById(R.id.tv_month_year).setOnClickListener(v ->
                new DatePickerDialog(requireContext(), (picker, year, month, day) -> {
                    anchor.set(year, month, day);
                    selectDate(0);
                }, anchor.get(Calendar.YEAR), anchor.get(Calendar.MONTH), anchor.get(Calendar.DAY_OF_MONTH)).show());
    }

    private String dateAt(int offset) {
        Calendar date = (Calendar) anchor.clone();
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
            tvMonthYear.setText(sdf.format(anchor.getTime()));
        }

        for (int i = 0; i < dayCards.length; i++) {
            Calendar date = (Calendar) anchor.clone();
            date.add(Calendar.DAY_OF_YEAR, i);
            dayLabels[i].setText(new SimpleDateFormat("EEE", Locale.US).format(date.getTime()));
            String day = dateAt(i);
            boolean hasAppointment = appointments.stream().anyMatch(a -> day.equals(a.getAppointmentDate())
                    && a.getPetId().equals(selectedPetId));
            dayNumbers[i].setText(date.get(Calendar.DAY_OF_MONTH) + (hasAppointment ? " \u2022" : ""));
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

    @Override
    public void onSaveInstanceState(@NonNull Bundle state) {
        super.onSaveInstanceState(state);
        state.putString("appointmentDate", selectedDate);
        state.putString("pet_id", selectedPetId);
    }

    @Override
    public void onResume() {
        super.onResume();
        View view = requireView();
        int request = ++generation;
        new PetRepository(requireContext()).list(result -> {
            if (getView() != view || request != generation) return;
            pets.clear();
            if (result.isSuccess() && result.getData() != null) {
                pets.addAll(result.getData());
            }
            boolean found = false;
            for (PetDto pet : pets) if (pet.id.equals(selectedPetId)) found = true;
            if (!found) selectedPetId = pets.isEmpty() ? null : pets.get(0).id;
            petAdapter.setData(pets, selectedPetId);
            appointments.clear();
            if (!result.isSuccess()) { message("Unable to load pets"); return; }
            if (pets.isEmpty()) { message("No pets yet"); return; }
            message("Loading appointments...");
            AppointmentRepository.getInstance(requireContext()).listAppointments("schedule", null, response -> {
                if (getView() != view || request != generation) return;
                if (!response.isSuccess()) { message("Unable to load appointments"); return; }
                appointments = new ArrayList<>(response.getData());
                renderAppointments();
            });
        });
    }

    private void message(String text) {
        LinearLayout timeline = requireView().findViewById(R.id.layout_timeline);
        renderDates(requireView());
        timeline.removeAllViews();
        addRow(timeline, text, null);
    }

    private void addRow(LinearLayout timeline, String text, String appointmentId) {
        TextView row = new TextView(requireContext());
        row.setTag(appointmentId);
        int padding = Math.round(14 * getResources().getDisplayMetrics().density);
        row.setPadding(padding, padding, padding, padding);
        row.setTextColor(ContextCompat.getColor(requireContext(), R.color.txt_primary));
        row.setText(text);
        timeline.addView(row);
    }

    private void renderAppointments() {
        LinearLayout timeline = requireView().findViewById(R.id.layout_timeline);
        renderDates(requireView());
        timeline.removeAllViews();
        for (AppointmentDto a : appointments) {
            if (selectedPetId == null || !selectedPetId.equals(a.getPetId()) ||
                    !selectedDate.equals(a.getAppointmentDate())) continue;
            View card = getLayoutInflater().inflate(R.layout.item_upcoming_card, timeline, false);
            AppointmentCard.bind(card, a);
            timeline.addView(card);
        }
        if (timeline.getChildCount() == 0) message(pets.isEmpty() ? "No pets yet" : "No appointments on this date");
    }
}
