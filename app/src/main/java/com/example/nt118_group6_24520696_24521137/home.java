package com.example.nt118_group6_24520696_24521137;

import android.os.Bundle;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;
import androidx.recyclerview.widget.RecyclerView;

import com.example.nt118_group6_24520696_24521137.data.ImageUtils;
import com.example.nt118_group6_24520696_24521137.data.local.SessionManager;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.AppointmentDto;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.Authen.UserDto;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.PetDto;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.TaskDto;
import com.example.nt118_group6_24520696_24521137.data.repository.MockAppointmentRepository;
import com.example.nt118_group6_24520696_24521137.data.repository.PetRepository;
import com.example.nt118_group6_24520696_24521137.data.repository.TaskRepository;
import com.google.android.material.card.MaterialCardView;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class home extends Fragment {

    private RecyclerView recyclerPets;
    private HomePetAdapter petAdapter;

    // Giữ lại các biến quản lý task và appointment cũ của em
    private MaterialCardView[] taskCards;
    private TextView[] taskTitles, taskTimes;
    private CheckBox[] checks;
    private TextView appointmentTitle, appointmentClinic, appointmentDate, appointmentTime, taskSummary;
    private PetRepository petRepository;
    private TaskRepository taskRepository;
    private MockAppointmentRepository appointmentRepository;
    private List<PetDto> pets = new ArrayList<>();
    private List<TaskDto> tasks = new ArrayList<>();
    private String selectedPetId = null; // null nghĩa là đang chọn "All"
    private int dataRequestGeneration;
    private boolean resumedOnce;
    private int[] originalTitleWidths;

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

        // 1. Khởi tạo RecyclerView ngang cho Pets
        recyclerPets = view.findViewById(R.id.recycler_home_pets);
        petAdapter = new HomePetAdapter(true, petId -> {
            selectedPetId = petId; // null = All, hoặc id của pet cụ thể
            refreshPetData();
        });
        recyclerPets.setAdapter(petAdapter);

        // Ánh xạ các thành phần task giữ nguyên như cũ của em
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

        originalTitleWidths = new int[taskTitles.length];
        for (int i = 0; i < taskTitles.length; i++) {
            ViewGroup.LayoutParams lp = taskTitles[i] == null ? null : taskTitles[i].getLayoutParams();
            originalTitleWidths[i] = lp == null ? ViewGroup.LayoutParams.WRAP_CONTENT : lp.width;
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

    private void loadPets(boolean keepSelection) {
        petRepository.list(result -> {
            if (!isAdded()) return;
            if (!result.isSuccess() || result.getData() == null) {
                showError(result.getMessage());
                return;
            }
            pets = result.getData();

            // Đưa dữ liệu vào Adapter ngang
            petAdapter.setData(pets, selectedPetId);

            if (!keepSelection) {
                selectedPetId = null; // Mặc định ban đầu chọn "All"
            }
            refreshPetData();
        });
    }

    private void refreshPetData() {
        final int generation = ++dataRequestGeneration;
        taskSummary.setText("Loading tasks...");
        appointmentTitle.setText("Loading appointments...");
        appointmentClinic.setText("");
        appointmentDate.setText("");
        appointmentTime.setText("");

        taskRepository.list(today(), selectedPetId, "all", result -> {
            if (!isAdded() || generation != dataRequestGeneration) return;
            if (result.isSuccess()) {
                tasks = result.getData() == null ? new ArrayList<>() : result.getData();
                renderTasks();
            } else {
                taskSummary.setText("Unable to load today’s care");
                showError(result.getMessage());
            }
        });

        String selectedPetName = null;
        if (selectedPetId != null) {
            for (PetDto pet : pets) {
                if (pet.id != null && pet.id.equals(selectedPetId)) {
                    selectedPetName = pet.name;
                }
            }
        }
        renderAppointment(appointmentRepository.list(selectedPetName));
    }

    private String today() {
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
    }

    private void renderTasks() {
        taskSummary.setText("You have " + tasks.size() + (tasks.size() == 1 ? " task today!" : " tasks today!"));

        if (tasks == null || tasks.isEmpty()) {
            for (int i = 0; i < taskCards.length; i++) {
                if (i == 0) {
                    taskCards[i].setVisibility(View.VISIBLE);
                    ViewGroup.LayoutParams cardLp = taskCards[i].getLayoutParams();
                    if (cardLp instanceof ViewGroup.MarginLayoutParams) {
                        ((ViewGroup.MarginLayoutParams) cardLp).setMarginStart(0);
                        taskCards[i].setLayoutParams(cardLp);
                    }
                    taskTitles[i].setText("No tasks scheduled");
                    taskTitles[i].setGravity(Gravity.CENTER);
                    taskTitles[i].setTextAlignment(View.TEXT_ALIGNMENT_CENTER);
                    ViewGroup.LayoutParams lp = taskTitles[i].getLayoutParams();
                    if (lp != null) {
                        lp.width = ViewGroup.LayoutParams.MATCH_PARENT;
                        taskTitles[i].setLayoutParams(lp);
                    }
                    if (taskTimes[i] != null) taskTimes[i].setVisibility(View.GONE);
                    if (checks[i] != null) checks[i].setVisibility(View.GONE);
                } else {
                    taskCards[i].setVisibility(View.GONE);
                }
            }
            return;
        }

        for (int i = 0; i < taskCards.length; i++) {
            if (i < tasks.size()) {
                TaskDto task = tasks.get(i);
                taskCards[i].setVisibility(View.VISIBLE);
                taskTitles[i].setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
                taskTitles[i].setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
                ViewGroup.LayoutParams lp = taskTitles[i].getLayoutParams();
                if (lp != null) {
                    lp.width = originalTitleWidths[i];
                    taskTitles[i].setLayoutParams(lp);
                }

                String names = task.getPetNames();
                taskTitles[i].setText((task.title == null ? "" : task.title) + (names.isEmpty() ? "" : " • " + names));
                taskTitles[i].setPaintFlags(task.completed ? taskTitles[i].getPaintFlags() | android.graphics.Paint.STRIKE_THRU_TEXT_FLAG : taskTitles[i].getPaintFlags() & ~android.graphics.Paint.STRIKE_THRU_TEXT_FLAG);

                if (taskTimes[i] != null) {
                    taskTimes[i].setVisibility(View.VISIBLE);
                    taskTimes[i].setText(task.task_time == null ? "" : task.task_time);
                }
                if (checks[i] != null) {
                    checks[i].setVisibility(View.VISIBLE);
                    checks[i].setChecked(task.completed);
                    final int index = i;
                    checks[i].setOnClickListener(v -> updateCompletion(index));
                }
            } else {
                taskCards[i].setVisibility(View.GONE);
            }
        }
    }

    private void renderAppointment(List<AppointmentDto> appointments) {
        if (appointments == null || appointments.isEmpty()) {
            // 1. Căn giữa và đặt text thông báo
            appointmentTitle.setText("No appointments scheduled");
            appointmentTitle.setGravity(Gravity.CENTER);
            appointmentTitle.setTextAlignment(View.TEXT_ALIGNMENT_CENTER);
            appointmentTitle.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 14);

            // Set font độ đậm 500 (Medium)
            try {
                android.graphics.Typeface font = androidx.core.content.res.ResourcesCompat.getFont(requireContext(), R.font.figtree);
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P && font != null) {
                    appointmentTitle.setTypeface(android.graphics.Typeface.create(font, 500, false));
                } else if (font != null) {
                    appointmentTitle.setTypeface(font, android.graphics.Typeface.NORMAL);
                }
            } catch (Exception ignored) {}

            // Set width match_parent để căn giữa chuẩn trong card
            ViewGroup.LayoutParams lp = appointmentTitle.getLayoutParams();
            if (lp != null) {
                lp.width = ViewGroup.LayoutParams.MATCH_PARENT;
                appointmentTitle.setLayoutParams(lp);
            }

            // 2. Ẩn các TextView phụ để card tự động co lại gọn gàng
            if (appointmentClinic != null) appointmentClinic.setVisibility(View.GONE);
            if (appointmentDate != null) appointmentDate.setVisibility(View.GONE);
            if (appointmentTime != null) appointmentTime.setVisibility(View.GONE);
            return;
        }

        // --- KHI CÓ LỊCH HẸN: Hiển thị đầy đủ bình thường ---
        appointmentTitle.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        appointmentTitle.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
        appointmentTitle.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 15);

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

    private void updateCompletion(int index) {
        if (index < 0 || index >= tasks.size()) return;
        TaskDto task = tasks.get(index);
        boolean checked = checks[index].isChecked();
        checks[index].setEnabled(false);
        TaskRepository.Callback<TaskDto> callback = result -> {
            if (!isAdded()) return;
            checks[index].setEnabled(true);
            if (!result.isSuccess()) {
                checks[index].setChecked(!checked);
                showError(result.getMessage());
            }
            refreshPetData();
        };
        if (checked) taskRepository.complete(task.id, today(), callback);
        else taskRepository.uncomplete(task.id, today(), callback);
    }

    private void showError(String message) {
        if (isAdded()) Toast.makeText(requireContext(), message == null ? "Unable to load data" : message, Toast.LENGTH_SHORT).show();
    }
}