package com.example.nt118_group6_24520696_24521137.feature.schedule;

import com.example.nt118_group6_24520696_24521137.R;
import com.example.nt118_group6_24520696_24521137.feature.home.HomePetAdapter;
import android.graphics.Color;
import android.graphics.Paint;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;
import androidx.recyclerview.widget.RecyclerView;

import com.example.nt118_group6_24520696_24521137.data.DateUtils;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.Pet.PetDto;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.Task.TaskDto;
import com.example.nt118_group6_24520696_24521137.data.repository.PetRepository;
import com.example.nt118_group6_24520696_24521137.data.repository.TaskRepository;
import com.google.android.material.card.MaterialCardView;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

public class schedule_care extends Fragment {

    private RecyclerView recyclerPets;
    private HomePetAdapter petAdapter;
    private TextView[] dayLabels, dayNumbers;
    private LinearLayout[] dayCards;
    private LinearLayout layoutTimeline;
    private LinearLayout layoutOverdueSection;
    private LinearLayout layoutOverdueItems;
    private TextView tvOverdueHeaderTitle;
    private TextView tvOverdueToggle;

    private TaskRepository taskRepository;
    private List<PetDto> pets = new ArrayList<>();
    private List<TaskDto> tasks = new ArrayList<>();
    private List<TaskDto> overdueTasks = new ArrayList<>();
    private int overdueRequestGeneration;
    private String selectedPetId;
    private String selectedDate;
    private int requestGeneration;
    private int petListGeneration;
    private boolean resumedOnce;
    private boolean overdueExpanded = false;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle state) {
        return inflater.inflate(R.layout.fragment_schedule_care, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        super.onViewCreated(view, state);
        taskRepository = new TaskRepository(requireContext());
        selectedDate = getArguments() == null ? DateUtils.todayApi() : getArguments().getString("reminder_date", DateUtils.todayApi());

        getParentFragmentManager().setFragmentResultListener("task_changed", getViewLifecycleOwner(), (requestKey, bundle) -> {
            loadPets(true);
        });

        TextView appointmentTab = view.findViewById(R.id.tv_tab_appointment);
        if (appointmentTab != null) {
            appointmentTab.setOnClickListener(v ->
                    Navigation.findNavController(view).navigate(R.id.action_schedule_care_to_schedule_meeting)
            );
        }

        View newTask = view.findViewById(R.id.btn_new_task);
        if (newTask != null) {
            newTask.setOnClickListener(v -> {
                Bundle args = new Bundle();
                if (selectedPetId != null) args.putString("pet_id", selectedPetId);
                Navigation.findNavController(view).navigate(R.id.action_schedule_care_to_schedule_add, args);
            });
        }

        // Schedule Tab: FALSE = Không hiển thị chip "All"
        recyclerPets = view.findViewById(R.id.recycler_care_pets);
        petAdapter = new HomePetAdapter(false, petId -> {
            selectedPetId = petId;
            loadTasks();
            loadOverdueTasks();
        });
        if (recyclerPets != null) {
            recyclerPets.setAdapter(petAdapter);
        }

        layoutTimeline = view.findViewById(R.id.layout_timeline);
        layoutOverdueSection = view.findViewById(R.id.layout_overdue_section);
        layoutOverdueItems = view.findViewById(R.id.layout_overdue_items);
        tvOverdueHeaderTitle = view.findViewById(R.id.tv_overdue_header_title);
        tvOverdueToggle = view.findViewById(R.id.tv_overdue_toggle);

        View cardOverdueHeader = view.findViewById(R.id.card_overdue_header);
        if (cardOverdueHeader != null) {
            cardOverdueHeader.setOnClickListener(v -> toggleOverdueSection());
        }

        dayCards = new LinearLayout[]{
                view.findViewById(R.id.day_mon),
                view.findViewById(R.id.day_tue),
                view.findViewById(R.id.day_wed),
                view.findViewById(R.id.day_thu),
                view.findViewById(R.id.day_fri),
                view.findViewById(R.id.day_sat)
        };

        dayLabels = new TextView[]{
                view.findViewById(R.id.tv_day_mon_label),
                view.findViewById(R.id.tv_day_tue_label),
                view.findViewById(R.id.tv_day_wed_label),
                view.findViewById(R.id.tv_day_thu_label),
                view.findViewById(R.id.tv_day_fri_label),
                view.findViewById(R.id.tv_day_sat_label)
        };

        dayNumbers = new TextView[]{
                view.findViewById(R.id.tv_day_mon_num),
                view.findViewById(R.id.tv_day_tue_num),
                view.findViewById(R.id.tv_day_wed_num),
                view.findViewById(R.id.tv_day_thu_num),
                view.findViewById(R.id.tv_day_fri_num),
                view.findViewById(R.id.tv_day_sat_num)
        };

        for (int i = 0; i < dayCards.length; i++) {
            final int index = i;
            if (dayCards[i] != null) {
                dayCards[i].setOnClickListener(v -> selectDate(index));
            }
        }

        renderDates();

        String argumentPetId = getArguments() == null ? null : getArguments().getString("pet_id");
        if (argumentPetId != null) selectedPetId = argumentPetId;

        loadPets(false);
        if (getArguments() != null && getArguments().containsKey("task_id")) {
            String id = getArguments().getString("task_id");
            getArguments().remove("task_id");
            if (id != null) {
                Bundle args = new Bundle();
                args.putString("task_id", id);
                schedule_add editor = new schedule_add();
                editor.setArguments(args);
                editor.show(getParentFragmentManager(), "task_editor");
            }
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        if (resumedOnce) {
            loadPets(true);
        }
        resumedOnce = true;
    }

    private Calendar dateAt(int offset) {
        Calendar c = Calendar.getInstance();
        java.time.LocalDate base = DateUtils.parse(getArguments() == null ? null : getArguments().getString("reminder_date"));
        if (base == null) base = java.time.LocalDate.now(DateUtils.getUserZone());
        c.set(base.getYear(), base.getMonthValue() - 1, base.getDayOfMonth(), 12, 0);
        c.add(Calendar.DAY_OF_YEAR, offset);
        return c;
    }

    private String dateAtString(int offset) {
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(dateAt(offset).getTime());
    }

    private void toggleOverdueSection() {
        overdueExpanded = !overdueExpanded;
        if (layoutOverdueItems != null) {
            layoutOverdueItems.setVisibility(overdueExpanded ? View.VISIBLE : View.GONE);
        }
        if (tvOverdueToggle != null) {
            tvOverdueToggle.setText(overdueExpanded ? "Hide" : "Show");
        }
    }

    private void loadPets(boolean keepSelection) {
        int generation = ++petListGeneration;
        new PetRepository(requireContext()).list(result -> {
            if (!isAdded() || getView() == null || generation != petListGeneration) return;
            if (!result.isSuccess() || result.getData() == null) {
                showEmpty("Unable to load pets");
                return;
            }

            pets = result.getData();

            if (pets.isEmpty()) {
                selectedPetId = null;
                if (petAdapter != null) petAdapter.setData(pets, null);
                showEmpty("No pets found. Please add a pet first.");
                if (layoutOverdueSection != null) layoutOverdueSection.setVisibility(View.GONE);
                return;
            }

            boolean petStillExists = false;
            if (selectedPetId != null) {
                for (PetDto pet : pets) {
                    if (selectedPetId.equals(pet.id)) {
                        petStillExists = true;
                        break;
                    }
                }
            }
            if (!petStillExists) {
                selectedPetId = pets.get(0).id;
            }

            if (petAdapter != null) {
                petAdapter.setData(pets, selectedPetId);
            }

            if (recyclerPets != null && selectedPetId != null) {
                for (int i = 0; i < pets.size(); i++) {
                    if (selectedPetId.equals(pets.get(i).id)) {
                        recyclerPets.scrollToPosition(i);
                        break;
                    }
                }
            }

            loadTasks();
            loadOverdueTasks();
        });
    }

    private void renderDates() {
        View view = getView();
        if (view == null) return;

        TextView title = view.findViewById(R.id.tv_schedule_title);
        if (title != null) {
            title.setText("My Schedule");
        }

        TextView tvMonthYear = view.findViewById(R.id.tv_month_year);
        Calendar first = dateAt(0);
        if (tvMonthYear != null) {
            SimpleDateFormat sdf = new SimpleDateFormat("MMMM yyyy", Locale.US);
            tvMonthYear.setText(sdf.format(first.getTime()));
        }

        for (int i = 0; i < dayCards.length; i++) {
            if (dayCards[i] == null) continue;
            Calendar date = dateAt(i);
            String value = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(date.getTime());
            if (dayLabels[i] != null) {
                dayLabels[i].setText(new SimpleDateFormat("EEE", Locale.US).format(date.getTime()));
            }
            if (dayNumbers[i] != null) {
                dayNumbers[i].setText(String.valueOf(date.get(Calendar.DAY_OF_MONTH)));
            }
            boolean selected = value.equals(selectedDate);
            dayCards[i].setBackgroundResource(selected ? R.drawable.bg_calendar_active : R.drawable.bg_calendar_inactive);
            setDateTextColor(i, selected);
        }
    }

    private void selectDate(int index) {
        if (index < 0 || index >= dayCards.length) return;
        selectedDate = dateAtString(index);
        renderDates();
        loadTasks();
    }

    private void setDateTextColor(int index, boolean selected) {
        if (dayLabels[index] != null) {
            dayLabels[index].setTextColor(ContextCompat.getColor(requireContext(),
                    selected ? R.color.white : R.color.txt_secondary));
        }
        if (dayNumbers[index] != null) {
            dayNumbers[index].setTextColor(ContextCompat.getColor(requireContext(),
                    selected ? R.color.white : R.color.txt_primary));
        }
    }

    private void loadTasks() {
        final int generation = ++requestGeneration;
        if (layoutTimeline == null) return;

        if (selectedPetId == null) {
            showEmpty("Select a pet to view tasks");
            return;
        }

        taskRepository.list(selectedDate, selectedPetId, "all", result -> {
            if (!isAdded() || generation != requestGeneration) return;
            if (!result.isSuccess()) {
                showEmpty("Unable to load tasks");
                return;
            }
            tasks = result.getData() == null ? new ArrayList<>() : result.getData();
            renderTasks();
        });
    }

    private void loadOverdueTasks() {
        final int generation = ++overdueRequestGeneration;
        final View expectedView = getView();
        if (selectedPetId == null) {
            if (layoutOverdueSection != null) layoutOverdueSection.setVisibility(View.GONE);
            return;
        }

        taskRepository.listOverdue(DateUtils.todayApi(), selectedPetId, result -> {
            if (!isAdded() || getView() != expectedView || generation != overdueRequestGeneration) return;
            if (result.isSuccess() && result.getData() != null && !result.getData().isEmpty()) {
                overdueTasks = result.getData();
                renderOverdueSection();
            } else {
                overdueTasks.clear();
                if (layoutOverdueSection != null) layoutOverdueSection.setVisibility(View.GONE);
            }
        });
    }

    private void renderOverdueSection() {
        if (layoutOverdueSection == null || layoutOverdueItems == null) return;

        if (overdueTasks.isEmpty()) {
            layoutOverdueSection.setVisibility(View.GONE);
            return;
        }

        layoutOverdueSection.setVisibility(View.VISIBLE);
        if (tvOverdueHeaderTitle != null) {
            tvOverdueHeaderTitle.setText("Overdue Tasks (" + overdueTasks.size() + ")");
        }
        if (tvOverdueToggle != null) {
            tvOverdueToggle.setText(overdueExpanded ? "Hide" : "Show");
        }
        layoutOverdueItems.setVisibility(overdueExpanded ? View.VISIBLE : View.GONE);

        layoutOverdueItems.removeAllViews();
        LayoutInflater inflater = LayoutInflater.from(requireContext());

        for (TaskDto task : overdueTasks) {
            View itemView = inflater.inflate(R.layout.item_schedule_task, layoutOverdueItems, false);
            bindTaskView(itemView, task, task.occurrence_date != null ? task.occurrence_date : task.start_date, true);
            layoutOverdueItems.addView(itemView);
        }
    }

    private void renderTasks() {
        if (layoutTimeline == null) return;
        layoutTimeline.removeAllViews();

        if (tasks.isEmpty()) {
            showEmptyState("No tasks scheduled");
            return;
        }

        LayoutInflater inflater = LayoutInflater.from(requireContext());
        for (TaskDto task : tasks) {
            View itemView = inflater.inflate(R.layout.item_schedule_task, layoutTimeline, false);
            bindTaskView(itemView, task, selectedDate, false);
            layoutTimeline.addView(itemView);
        }
    }

    private void bindTaskView(View itemView, TaskDto task, String occurrenceDate, boolean isFromOverdueSection) {
        TextView tvTime = itemView.findViewById(R.id.tv_task_time);
        TextView tvTitle = itemView.findViewById(R.id.tv_task_title);
        TextView tvDetails = itemView.findViewById(R.id.tv_task_details);
        CheckBox check = itemView.findViewById(R.id.check_task);
        MaterialCardView card = itemView.findViewById(R.id.card_task);
        View badgeOverdue = itemView.findViewById(R.id.badge_overdue);

        String timeStr = task.task_time == null ? "" : task.task_time;
        if (isFromOverdueSection && occurrenceDate != null) {
            tvTime.setText(DateUtils.display(occurrenceDate) + "\n" + timeStr);
        } else {
            tvTime.setText(timeStr);
        }

        tvTitle.setText(task.title == null ? "" : task.title);

        String petNames = task.getPetNames();
        String notesStr = task.notes == null ? "" : task.notes.trim();
        String details = "";
        if (!petNames.isEmpty() && !notesStr.isEmpty()) {
            details = petNames + " • " + notesStr;
        } else if (!petNames.isEmpty()) {
            details = petNames;
        } else if (!notesStr.isEmpty()) {
            details = notesStr;
        }

        if (!details.isEmpty()) {
            tvDetails.setVisibility(View.VISIBLE);
            tvDetails.setText(details);
        } else {
            tvDetails.setVisibility(View.GONE);
        }

        check.setChecked(task.completed);

        boolean isOverdue = DateUtils.isTaskOverdue(occurrenceDate, task.task_time, task.completed);

        if (task.completed) {
            badgeOverdue.setVisibility(View.GONE);
            tvTitle.setPaintFlags(tvTitle.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
            tvTitle.setTextColor(ContextCompat.getColor(requireContext(), R.color.txt_secondary));
            card.setStrokeColor(ContextCompat.getColor(requireContext(), R.color.stroke_muted));
            card.setStrokeWidth(dpToPx(1f));
            card.setCardBackgroundColor(Color.parseColor("#F8FAFC"));
        } else if (isOverdue) {
            badgeOverdue.setVisibility(View.VISIBLE);
            tvTitle.setPaintFlags(tvTitle.getPaintFlags() & ~Paint.STRIKE_THRU_TEXT_FLAG);
            tvTitle.setTextColor(ContextCompat.getColor(requireContext(), R.color.txt_primary));
            card.setStrokeColor(Color.parseColor("#FCA5A5"));
            card.setStrokeWidth(dpToPx(1.5f));
            card.setCardBackgroundColor(ContextCompat.getColor(requireContext(), R.color.white));
        } else {
            badgeOverdue.setVisibility(View.GONE);
            tvTitle.setPaintFlags(tvTitle.getPaintFlags() & ~Paint.STRIKE_THRU_TEXT_FLAG);
            tvTitle.setTextColor(ContextCompat.getColor(requireContext(), R.color.txt_primary));
            card.setStrokeColor(ContextCompat.getColor(requireContext(), R.color.stroke_muted));
            card.setStrokeWidth(dpToPx(1f));
            card.setCardBackgroundColor(ContextCompat.getColor(requireContext(), R.color.white));
        }

        TaskInteractions.bind(this, itemView, card, check, task, taskRepository, () -> {
            tasks.removeIf(item -> task.id.equals(item.id));
            overdueTasks.removeIf(item -> task.id.equals(item.id));
            renderTasks();
            renderOverdueSection();
            loadTasks(); loadOverdueTasks();
        });

        check.setOnClickListener(v -> {
            boolean requested = check.isChecked();
            updateCompletion(task, occurrenceDate, requested, check);
        });
    }

    private void updateCompletion(TaskDto task, String dateToComplete, boolean requestedState, CheckBox checkBox) {
        if (task == null || dateToComplete == null) return;
        final View expectedView = getView();
        checkBox.setEnabled(false);

        TaskRepository.Callback<TaskDto> callback = result -> {
            if (!isAdded() || getView() != expectedView) return;
            checkBox.setEnabled(true);
            if (!result.isSuccess()) {
                checkBox.setChecked(!requestedState);
                Toast.makeText(requireContext(),
                        result.getMessage() == null ? "Unable to update task" : result.getMessage(),
                        Toast.LENGTH_SHORT).show();
            }
            loadTasks();
            loadOverdueTasks();
        };

        if (requestedState) {
            taskRepository.complete(task.id, dateToComplete, callback);
        } else {
            taskRepository.uncomplete(task.id, dateToComplete, callback);
        }
    }

    private void showEmptyState(String message) {
        if (layoutTimeline == null) return;
        layoutTimeline.removeAllViews();

        MaterialCardView emptyCard = new MaterialCardView(requireContext());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        emptyCard.setLayoutParams(lp);
        emptyCard.setCardBackgroundColor(ContextCompat.getColor(requireContext(), R.color.white));
        emptyCard.setRadius(dpToPx(16f));
        emptyCard.setCardElevation(0);
        emptyCard.setStrokeColor(ContextCompat.getColor(requireContext(), R.color.stroke_muted));
        emptyCard.setStrokeWidth(dpToPx(1f));

        TextView tv = new TextView(requireContext());
        tv.setText(message);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        tv.setTextColor(ContextCompat.getColor(requireContext(), R.color.txt_secondary));
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(dpToPx(16f), dpToPx(24f), dpToPx(16f), dpToPx(24f));
        emptyCard.addView(tv);

        layoutTimeline.addView(emptyCard);
    }

    private void showEmpty(String message) {
        tasks.clear();
        showEmptyState(message);
    }

    private int dpToPx(float dp) {
        return (int) TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP,
                dp,
                getResources().getDisplayMetrics()
        );
    }
}
