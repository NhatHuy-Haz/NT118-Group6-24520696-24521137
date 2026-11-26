package com.example.nt118_group6_24520696_24521137;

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
import com.example.nt118_group6_24520696_24521137.data.local.SessionManager;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.Authen.UserDto;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.Pet.PetDto;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.Task.AppointmentDto;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.Task.TaskDto;
import com.example.nt118_group6_24520696_24521137.data.repository.MockAppointmentRepository;
import com.example.nt118_group6_24520696_24521137.data.repository.PetRepository;
import com.example.nt118_group6_24520696_24521137.data.repository.TaskRepository;
import com.google.android.material.card.MaterialCardView;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class home extends Fragment {

    private RecyclerView recyclerPets;
    private HomePetAdapter petAdapter;

    private LinearLayout layoutTodaysCareList;
    private LinearLayout layoutHomeOverdueSection;
    private LinearLayout layoutHomeOverdueItems;
    private TextView tvHomeOverdueHeaderTitle;
    private TextView tvHomeOverdueToggle;

    private TextView appointmentTitle, appointmentClinic, appointmentDate, appointmentTime, taskSummary;
    private PetRepository petRepository;
    private TaskRepository taskRepository;
    private MockAppointmentRepository appointmentRepository;
    private List<PetDto> pets = new ArrayList<>();
    private List<TaskDto> tasks = new ArrayList<>();
    private List<TaskDto> overdueTasks = new ArrayList<>();
    private int overdueRequestGeneration;
    private String selectedPetId = null; // null nghĩa là đang chọn "All"
    private int dataRequestGeneration;
    private boolean resumedOnce;
    private boolean overdueExpanded = false;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle state) {
        return inflater.inflate(R.layout.fragment_home, container, false);
    }

    @Override
    public void onResume() {
        super.onResume();
        if (resumedOnce) {
            loadPets(true);
            if (!pets.isEmpty()) refreshPetData();
        }
        resumedOnce = true;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        super.onViewCreated(view, state);

        TextView welcome = view.findViewById(R.id.tv_welcome_subtitle);
        UserDto user = new SessionManager(requireContext()).getUser();
        if (user != null && user.getFullName() != null && !user.getFullName().trim().isEmpty()) {
            welcome.setText("Welcome back, " + user.getFullName() + "!");
        }

        getParentFragmentManager().setFragmentResultListener("task_changed", getViewLifecycleOwner(), (requestKey, bundle) -> {
            loadPets(true);
            refreshPetData();
        });

        // 1. Khởi tạo RecyclerView ngang cho Pets (TRUE = Có chip "All")
        recyclerPets = view.findViewById(R.id.recycler_home_pets);
        petAdapter = new HomePetAdapter(true, petId -> {
            selectedPetId = petId; // null = All, hoặc id của pet cụ thể
            refreshPetData();
        });
        recyclerPets.setAdapter(petAdapter);

<<<<<<< HEAD
        // Ánh xạ các thành phần task giữ nguyên
        taskCards = new MaterialCardView[]{
                view.findViewById(R.id.card_task_1),
                view.findViewById(R.id.card_task_2),
                view.findViewById(R.id.card_task_3)
        };
        taskTitles = new TextView[]{
                view.findViewById(R.id.tv_task_1_title),
                view.findViewById(R.id.tv_task_2_title),
                view.findViewById(R.id.tv_task_3_title)
        };
        taskTimes = new TextView[]{
                view.findViewById(R.id.tv_task_1_time),
                view.findViewById(R.id.tv_task_2_time),
                view.findViewById(R.id.tv_task_3_time)
        };
        checks = new CheckBox[]{
                view.findViewById(R.id.check_task_1),
                view.findViewById(R.id.check_task_2),
                view.findViewById(R.id.check_task_3)
        };
=======
        layoutTodaysCareList = view.findViewById(R.id.layout_todays_care_list);
        layoutHomeOverdueSection = view.findViewById(R.id.layout_home_overdue_section);
        layoutHomeOverdueItems = view.findViewById(R.id.layout_home_overdue_items);
        tvHomeOverdueHeaderTitle = view.findViewById(R.id.tv_home_overdue_header_title);
        tvHomeOverdueToggle = view.findViewById(R.id.tv_home_overdue_toggle);
>>>>>>> 3ede55d53cf14f84dc5dad9cebeaad76e4820da7

        View cardHomeOverdueHeader = view.findViewById(R.id.card_home_overdue_header);
        if (cardHomeOverdueHeader != null) {
            cardHomeOverdueHeader.setOnClickListener(v -> toggleHomeOverdueSection());
        }

        taskSummary = view.findViewById(R.id.tv_wellbeing);
        appointmentTitle = view.findViewById(R.id.tv_appointment_title);
        appointmentClinic = view.findViewById(R.id.tv_appointment_clinic);
        appointmentDate = view.findViewById(R.id.tv_appointment_date);
        appointmentTime = view.findViewById(R.id.tv_appointment_time);

        petRepository = new PetRepository(requireContext());
        taskRepository = new TaskRepository(requireContext());
        appointmentRepository = new MockAppointmentRepository(requireContext());

        // Chuyển màn hình Schedule Care
        View viewAll = view.findViewById(R.id.tv_view_all_care);
        if (viewAll != null) {
            viewAll.setOnClickListener(v -> {
                Bundle args = new Bundle();
                if (selectedPetId != null) args.putString("pet_id", selectedPetId);
                Navigation.findNavController(view).navigate(R.id.action_home_to_schedule_care, args);
            });
        }

        // Chuyển màn hình Schedule Meeting
        View viewAllAppointments = view.findViewById(R.id.tv_view_all_upcoming);
        if (viewAllAppointments != null) {
            viewAllAppointments.setOnClickListener(v -> {
                Bundle args = new Bundle();
                if (selectedPetId != null) args.putString("pet_id", selectedPetId);
                Navigation.findNavController(view).navigate(R.id.action_home_to_schedule_meeting, args);
            });
        }
        // Chuyển màn hình AI Assistant
        View btnPawly = view.findViewById(R.id.card_ai_assistant);
        if (btnPawly != null) {
            btnPawly.setOnClickListener(v ->
                    Navigation.findNavController(v).navigate(R.id.action_home_to_home_chat)
            );
        }

        loadPets(false);
    }

    private void toggleHomeOverdueSection() {
        overdueExpanded = !overdueExpanded;
        if (layoutHomeOverdueItems != null) {
            layoutHomeOverdueItems.setVisibility(overdueExpanded ? View.VISIBLE : View.GONE);
        }
        if (tvHomeOverdueToggle != null) {
            tvHomeOverdueToggle.setText(overdueExpanded ? "Hide" : "Show");
        }
    }

    private void loadPets(boolean keepSelection) {
        petRepository.list(result -> {
            if (!isAdded()) return;
            if (!result.isSuccess() || result.getData() == null) {
                showError(result.getMessage());
                return;
            }
            pets = result.getData();

            if (keepSelection && selectedPetId != null) {
                boolean found = false;
                for (PetDto p : pets) {
                    if (selectedPetId.equals(p.id)) {
                        found = true;
                        break;
                    }
                }
                if (!found) selectedPetId = null; // revert to All if pet removed
            } else if (!keepSelection) {
                selectedPetId = null; // Mặc định ban đầu chọn "All"
            }

            // Đưa dữ liệu vào Adapter ngang
            petAdapter.setData(pets, selectedPetId);

            refreshPetData();
        });
    }

    private void refreshPetData() {
        final int generation = ++dataRequestGeneration;
        if (taskSummary != null) taskSummary.setText("Loading tasks...");
        if (appointmentTitle != null) appointmentTitle.setText("Loading appointments...");
        if (appointmentClinic != null) appointmentClinic.setText("");
        if (appointmentDate != null) appointmentDate.setText("");
        if (appointmentTime != null) appointmentTime.setText("");

        String today = DateUtils.todayApi();

        taskRepository.list(today, selectedPetId, "all", result -> {
            if (!isAdded() || generation != dataRequestGeneration) return;
            if (result.isSuccess()) {
                tasks = result.getData() == null ? new ArrayList<>() : result.getData();
                renderTasks();
            } else {
                if (taskSummary != null) taskSummary.setText("Unable to load today’s care");
                showError(result.getMessage());
            }
        });

        loadOverdueTasks();

        String selectedPetName = null;
        if (selectedPetId != null) {
            for (PetDto pet : pets) {
                if (pet.id != null && pet.id.equals(selectedPetId)) {
                    selectedPetName = pet.name;
                    break;
                }
            }
        }
        renderAppointment(appointmentRepository.list(selectedPetName));
    }

    private void loadOverdueTasks() {
        final int generation = ++overdueRequestGeneration;
        final View expectedView = getView();
        taskRepository.listOverdue(DateUtils.todayApi(), selectedPetId, result -> {
            if (!isAdded() || getView() != expectedView || generation != overdueRequestGeneration) return;
            if (result.isSuccess() && result.getData() != null && !result.getData().isEmpty()) {
                overdueTasks = result.getData();
                renderOverdueSection();
            } else {
                overdueTasks.clear();
                if (layoutHomeOverdueSection != null) layoutHomeOverdueSection.setVisibility(View.GONE);
            }
        });
    }

    private void renderOverdueSection() {
        if (layoutHomeOverdueSection == null || layoutHomeOverdueItems == null) return;

        if (overdueTasks.isEmpty()) {
            layoutHomeOverdueSection.setVisibility(View.GONE);
            return;
        }

        layoutHomeOverdueSection.setVisibility(View.VISIBLE);
        if (tvHomeOverdueHeaderTitle != null) {
            tvHomeOverdueHeaderTitle.setText("Overdue Tasks (" + overdueTasks.size() + ")");
        }
        if (tvHomeOverdueToggle != null) {
            tvHomeOverdueToggle.setText(overdueExpanded ? "Hide" : "Show");
        }
        layoutHomeOverdueItems.setVisibility(overdueExpanded ? View.VISIBLE : View.GONE);

        layoutHomeOverdueItems.removeAllViews();
        LayoutInflater inflater = LayoutInflater.from(requireContext());

        for (TaskDto task : overdueTasks) {
            View itemView = inflater.inflate(R.layout.item_home_task, layoutHomeOverdueItems, false);
            bindTaskView(itemView, task, task.occurrence_date != null ? task.occurrence_date : task.start_date, true);
            layoutHomeOverdueItems.addView(itemView);
        }
    }

    private void updateTaskSummary() {
        if (taskSummary == null) return;
        int total = tasks.size();
        int completed = 0;
        for (TaskDto t : tasks) {
            if (t.completed) completed++;
        }
        int remaining = total - completed;

        if (total == 0) {
            taskSummary.setText("No tasks scheduled for today");
        } else if (remaining == 0) {
            taskSummary.setText("All " + total + (total == 1 ? " task" : " tasks") + " completed today! 🎉");
        } else {
            taskSummary.setText(remaining + " of " + total + (total == 1 ? " task" : " tasks") + " remaining today");
        }
    }

    private void renderTasks() {
        updateTaskSummary();

        if (layoutTodaysCareList == null) return;
        layoutTodaysCareList.removeAllViews();

        if (tasks.isEmpty()) {
            showEmptyTaskCard("No tasks scheduled");
            return;
        }

        LayoutInflater inflater = LayoutInflater.from(requireContext());
        for (TaskDto task : tasks) {
            View itemView = inflater.inflate(R.layout.item_home_task, layoutTodaysCareList, false);
            bindTaskView(itemView, task, DateUtils.todayApi(), false);
            layoutTodaysCareList.addView(itemView);
        }
    }

    private void bindTaskView(View itemView, TaskDto task, String occurrenceDate, boolean isFromOverdueSection) {
        TextView tvTitle = itemView.findViewById(R.id.tv_task_title);
        TextView tvTime = itemView.findViewById(R.id.tv_task_time);
        CheckBox check = itemView.findViewById(R.id.check_task);
        MaterialCardView card = itemView.findViewById(R.id.card_task_root);
        View badgeOverdue = itemView.findViewById(R.id.badge_overdue);

        String names = task.getPetNames();
        String fullTitle = (task.title == null ? "" : task.title) + (names.isEmpty() ? "" : " • " + names);
        tvTitle.setText(fullTitle);

        String timeStr = task.task_time == null ? "" : task.task_time;
        if (isFromOverdueSection && occurrenceDate != null) {
            tvTime.setText(DateUtils.display(occurrenceDate) + " • " + timeStr);
        } else {
            tvTime.setText(timeStr);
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
            refreshPetData();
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
                showError(result.getMessage());
            }
            refreshPetData();
        };

        if (requestedState) {
            taskRepository.complete(task.id, dateToComplete, callback);
        } else {
            taskRepository.uncomplete(task.id, dateToComplete, callback);
        }
    }

    private void showEmptyTaskCard(String message) {
        if (layoutTodaysCareList == null) return;
        layoutTodaysCareList.removeAllViews();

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

        layoutTodaysCareList.addView(emptyCard);
    }

    private void renderAppointment(List<AppointmentDto> appointments) {
        if (appointmentTitle == null) return;

        if (appointments == null || appointments.isEmpty()) {
            appointmentTitle.setText("No appointments scheduled");
            appointmentTitle.setGravity(Gravity.CENTER);
            appointmentTitle.setTextAlignment(View.TEXT_ALIGNMENT_CENTER);
            appointmentTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);

            try {
                android.graphics.Typeface font = androidx.core.content.res.ResourcesCompat.getFont(requireContext(), R.font.figtree);
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P && font != null) {
                    appointmentTitle.setTypeface(android.graphics.Typeface.create(font, 500, false));
                } else if (font != null) {
                    appointmentTitle.setTypeface(font, android.graphics.Typeface.NORMAL);
                }
            } catch (Exception ignored) {}

            ViewGroup.LayoutParams lp = appointmentTitle.getLayoutParams();
            if (lp != null) {
                lp.width = ViewGroup.LayoutParams.MATCH_PARENT;
                appointmentTitle.setLayoutParams(lp);
            }

            if (appointmentClinic != null) appointmentClinic.setVisibility(View.GONE);
            if (appointmentDate != null) appointmentDate.setVisibility(View.GONE);
            if (appointmentTime != null) appointmentTime.setVisibility(View.GONE);
            return;
        }

        appointmentTitle.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        appointmentTitle.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
        appointmentTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);

        ViewGroup.LayoutParams lp = appointmentTitle.getLayoutParams();
        if (lp != null) {
            lp.width = ViewGroup.LayoutParams.WRAP_CONTENT;
            appointmentTitle.setLayoutParams(lp);
        }

        if (appointmentClinic != null) appointmentClinic.setVisibility(View.VISIBLE);
        if (appointmentDate != null) appointmentDate.setVisibility(View.VISIBLE);
        if (appointmentTime != null) appointmentTime.setVisibility(View.VISIBLE);

        AppointmentDto a = appointments.get(0);
        appointmentTitle.setText(a.title == null ? "Appointment" : a.title);
        appointmentClinic.setText(a.clinic_name == null ? "" : a.clinic_name);
        appointmentDate.setText(formatDate(a.appointment_date));
        appointmentTime.setText(formatTime(a.appointment_time));
    }

    private String formatDate(String value) {
        try {
            return new SimpleDateFormat("MMM d, yyyy", Locale.US)
                    .format(new SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(value));
        } catch (Exception ignored) {
            return value == null ? "" : value;
        }
    }

    private String formatTime(String value) {
        try {
            return new SimpleDateFormat("h:mm a", Locale.US).format(new SimpleDateFormat("HH:mm", Locale.US).parse(value));
        } catch (Exception ignored) {
            return value == null ? "" : value;
        }
    }

    private void showError(String message) {
        if (isAdded()) Toast.makeText(requireContext(), message == null ? "Unable to load data" : message, Toast.LENGTH_SHORT).show();
    }

    private int dpToPx(float dp) {
        return (int) TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP,
                dp,
                getResources().getDisplayMetrics()
        );
    }
}
