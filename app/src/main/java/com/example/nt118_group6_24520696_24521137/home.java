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

    private MaterialCardView[] petCards, taskCards;
    private ImageView[] petAvatars;
    private MaterialCardView allPetsCard;
    private TextView[] petLabels, taskTitles, taskTimes;
    private CheckBox[] checks;
    private TextView appointmentTitle, appointmentClinic, appointmentDate, appointmentTime, taskSummary;
    private PetRepository petRepository;
    private TaskRepository taskRepository;
    private MockAppointmentRepository appointmentRepository;
    private List<PetDto> pets = new ArrayList<>();
    private List<TaskDto> tasks = new ArrayList<>();
    private String selectedPetId;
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
            loadPets(true); // tải lại tên + ảnh pet, giữ nguyên pet đang chọn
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

        petCards = new MaterialCardView[]{
                view.findViewById(R.id.card_pet_1),
                view.findViewById(R.id.card_pet_2),
                view.findViewById(R.id.card_pet_3)
        };
        addAllPetsCard(view);

        taskCards = new MaterialCardView[]{
                view.findViewById(R.id.card_task_1),
                view.findViewById(R.id.card_task_2),
                view.findViewById(R.id.card_task_3)
        };
        petLabels = new TextView[]{
                view.findViewById(R.id.tv_pet_1),
                view.findViewById(R.id.tv_pet_2),
                view.findViewById(R.id.tv_pet_3)
        };
        petAvatars = new ImageView[]{
                view.findViewById(R.id.img_pet_1),
                view.findViewById(R.id.img_pet_2),
                view.findViewById(R.id.img_pet_3)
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

        for (int i = 0; i < petCards.length; i++) {
            final int index = i;
            petCards[i].setOnClickListener(v -> selectPet(index));
        }

        // 1. Chuyển sang màn hình Schedule Care
        View viewAll = view.findViewById(R.id.tv_view_all_care);
        if (viewAll != null) {
            viewAll.setOnClickListener(v -> {
                Bundle args = new Bundle();
                if (selectedPetId != null) args.putString("pet_id", selectedPetId);
                Navigation.findNavController(view).navigate(R.id.action_home_to_schedule_care, args);
            });
        }

        // 2. Chuyển sang màn hình Schedule Meeting / Appointment
        View viewAllAppointments = view.findViewById(R.id.tv_view_all_upcoming);
        if (viewAllAppointments != null) {
            viewAllAppointments.setOnClickListener(v -> {
                Bundle args = new Bundle();
                if (selectedPetId != null) args.putString("pet_id", selectedPetId);
                Navigation.findNavController(view).navigate(R.id.action_home_to_schedule_meeting, args);
            });
        }

        // 3. Chuyển sang màn hình AI Assistant (Pawly Chat)
        View btnPawly = view.findViewById(R.id.card_ai_assistant);
        if (btnPawly != null) {
            btnPawly.setOnClickListener(v ->
                    Navigation.findNavController(v).navigate(R.id.action_home_to_home_chat)
            );
        }

        loadPets(false);
    }

    private String today() {
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
    }

    private void bindPetChips() {
        for (int i = 0; i < petCards.length; i++) {
            boolean visible = i < pets.size();
            petCards[i].setVisibility(visible ? View.VISIBLE : View.GONE);
            if (visible) {
                petLabels[i].setText(pets.get(i).name);
                if (petAvatars[i] != null) {
                    ImageUtils.loadAvatar(requireContext(), petAvatars[i],
                            pets.get(i).avatar_url, R.drawable.avatar_default);
                }
            }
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
            bindPetChips();

            // Khi quay lại màn hình: giữ nguyên lựa chọn hiện tại nếu còn hợp lệ
            if (keepSelection && selectedPetId != null) {
                for (PetDto p : pets) {
                    if (selectedPetId.equals(p.id)) return;   // pet đang chọn vẫn còn
                }
            }
            if (keepSelection && selectedPetId == null && !pets.isEmpty()) return; // đang chọn "All"

            if (pets.isEmpty()) {
                selectedPetId = null;
                refreshPetData();
            } else {
                selectedPetId = pets.get(0).id;
                selectPet(0);
            }
        });
    }

    private void addAllPetsCard(View view) {
        LinearLayout petContainer = view.findViewById(R.id.layout_pets);
        if (petContainer == null) return;

        allPetsCard = new MaterialCardView(requireContext());
        allPetsCard.setCardBackgroundColor(ContextCompat.getColor(requireContext(), R.color.white));
        allPetsCard.setRadius(dp(24));
        allPetsCard.setStrokeWidth(1);

        TextView label = new TextView(requireContext());
        label.setText("All");
        label.setTextSize(14);
        label.setTextColor(ContextCompat.getColor(requireContext(), R.color.txt_primary));
        label.setGravity(android.view.Gravity.CENTER);
        label.setPadding(dp(28), 0, dp(28), 0);
        allPetsCard.addView(label, new ViewGroup.LayoutParams(-2, -1));

        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-2, dp(44));
        params.setMargins(0, 0, dp(12), 0);
        petContainer.addView(allPetsCard, 0, params);
        allPetsCard.setOnClickListener(v -> selectAllPets());
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private void selectAllPets() {
        selectedPetId = null;
        int primary = ContextCompat.getColor(requireContext(), R.color.brand_primary);
        int muted = ContextCompat.getColor(requireContext(), R.color.stroke_muted);
        if (allPetsCard != null) {
            allPetsCard.setStrokeColor(primary);
            allPetsCard.setStrokeWidth(4);
        }
        for (MaterialCardView card : petCards) {
            card.setStrokeColor(muted);
            card.setStrokeWidth(1);
        }
        refreshPetData();
    }

    private void selectPet(int index) {
        if (index < 0 || index >= pets.size()) return;
        selectedPetId = pets.get(index).id;
        int primary = ContextCompat.getColor(requireContext(), R.color.brand_primary);
        int muted = ContextCompat.getColor(requireContext(), R.color.stroke_muted);
        if (allPetsCard != null) {
            allPetsCard.setStrokeColor(muted);
            allPetsCard.setStrokeWidth(1);
        }
        for (int i = 0; i < petCards.length; i++) {
            petCards[i].setStrokeColor(i == index ? primary : muted);
            petCards[i].setStrokeWidth(i == index ? 4 : 2);
        }
        refreshPetData();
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
        for (PetDto pet : pets) {
            if (pet.id != null && pet.id.equals(selectedPetId)) {
                selectedPetName = pet.name;
            }
        }
        renderAppointment(appointmentRepository.list(selectedPetName));
    }

    private void renderTasks() {
        // 1. Thanh thông báo màu cam luôn hiển thị tổng số task trong ngày
        taskSummary.setText("You have " + tasks.size() + (tasks.size() == 1 ? " task today!" : " tasks today!"));

        if (tasks == null || tasks.isEmpty()) {
            // 2. Khi không có task: Hiển thị card đầu tiên làm trạng thái rỗng và căn giữa tuyệt đối
            for (int i = 0; i < taskCards.length; i++) {
                if (i == 0) {
                    taskCards[i].setVisibility(View.VISIBLE);

                    // Căn chỉnh layout của card để chữ nằm ở chính giữa hoàn toàn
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

        // 3. Khi có task: Hiển thị danh sách task bình thường
        for (int i = 0; i < taskCards.length; i++) {
            if (i < tasks.size()) {
                TaskDto task = tasks.get(i);
                taskCards[i].setVisibility(View.VISIBLE);

                // Khôi phục lại style và căn trái cho title/time/checkbox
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
            appointmentTitle.setText("No appointments scheduled");
            appointmentClinic.setText("");
            appointmentDate.setText("");
            appointmentTime.setText("");
            return;
        }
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