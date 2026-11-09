package com.example.nt118_group6_24520696_24521137;

import android.os.Bundle;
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

import com.example.nt118_group6_24520696_24521137.data.remote.dto.PetDto;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.TaskDto;
import com.example.nt118_group6_24520696_24521137.data.repository.PetRepository;
import com.example.nt118_group6_24520696_24521137.data.repository.TaskRepository;
import com.google.android.material.card.MaterialCardView;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import android.widget.ImageView;
import com.example.nt118_group6_24520696_24521137.data.ImageUtils;
public class schedule_care extends Fragment {

    private MaterialCardView[] petCards, taskCards;
    private TextView[] petLabels, dayLabels, dayNumbers, taskTitles, taskTimes;
    private ImageView[] petAvatars;
    private CheckBox[] checks;
    private LinearLayout[] dayCards, taskItems;
    private MaterialCardView allPetsCard;
    private TaskRepository taskRepository;
    private List<PetDto> pets = new ArrayList<>();
    private List<TaskDto> tasks = new ArrayList<>();
    private String selectedPetId, selectedDate;
    private int requestGeneration;
    private boolean resumedOnce;

    // Lưu width gốc của tiêu đề task để khôi phục sau khi dùng làm empty state
    private int[] originalTitleWidths;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle state) {
        return inflater.inflate(R.layout.fragment_schedule_care, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        super.onViewCreated(view, state);
        taskRepository = new TaskRepository(requireContext());
        selectedDate = today();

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

        petCards = new MaterialCardView[]{
                view.findViewById(R.id.card_pet_1),
                view.findViewById(R.id.card_pet_2),
                view.findViewById(R.id.card_pet_3)
        };

        petAvatars = new ImageView[]{
                view.findViewById(R.id.img_pet_1),
                view.findViewById(R.id.img_pet_2),
                view.findViewById(R.id.img_pet_3)
        };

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

        taskItems = new LinearLayout[]{
                view.findViewById(R.id.item_task_1),
                view.findViewById(R.id.item_task_2),
                view.findViewById(R.id.item_task_3),
                view.findViewById(R.id.item_task_4)
        };

        taskCards = new MaterialCardView[]{
                view.findViewById(R.id.card_task_1),
                view.findViewById(R.id.card_task_2),
                view.findViewById(R.id.card_task_3),
                view.findViewById(R.id.card_task_4)
        };

        taskTitles = new TextView[]{
                view.findViewById(R.id.tv_task_1_title),
                view.findViewById(R.id.tv_task_2_title),
                view.findViewById(R.id.tv_task_3_title),
                view.findViewById(R.id.tv_task_4_title)
        };

        taskTimes = new TextView[]{
                view.findViewById(R.id.tv_time_1),
                view.findViewById(R.id.tv_time_2),
                view.findViewById(R.id.tv_time_3),
                view.findViewById(R.id.tv_time_4)
        };

        checks = new CheckBox[]{
                view.findViewById(R.id.check_task_1),
                view.findViewById(R.id.check_task_2),
                view.findViewById(R.id.check_task_3),
                view.findViewById(R.id.check_task_4)
        };
        petLabels = new TextView[]{
                view.findViewById(R.id.tv_pet_1),
                view.findViewById(R.id.tv_pet_2),
                view.findViewById(R.id.tv_pet_3)
        };

        // Ghi nhớ width gốc của các tiêu đề
        originalTitleWidths = new int[taskTitles.length];
        for (int i = 0; i < taskTitles.length; i++) {
            ViewGroup.LayoutParams lp = taskTitles[i] == null ? null : taskTitles[i].getLayoutParams();
            originalTitleWidths[i] = lp == null ? ViewGroup.LayoutParams.WRAP_CONTENT : lp.width;
        }

        addAllPetsCard(view);

        for (int i = 0; i < petCards.length; i++) {
            final int index = i;
            petCards[i].setOnClickListener(v -> selectPet(index));
        }
        for (int i = 0; i < dayCards.length; i++) {
            final int index = i;
            dayCards[i].setOnClickListener(v -> selectDate(index));
        }

        renderDates();

        String argumentPetId = getArguments() == null ? null : getArguments().getString("pet_id");
        if (argumentPetId != null) selectedPetId = argumentPetId;

        loadPets();
    }

    @Override
    public void onResume() {
        super.onResume();
        if (resumedOnce) loadTasks();
        resumedOnce = true;
    }

    private String today() {
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
    }

    private Calendar dateAt(int offset) {
        Calendar c = Calendar.getInstance();
        c.add(Calendar.DAY_OF_YEAR, offset);
        return c;
    }

    private String dateAtString(int offset) {
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(dateAt(offset).getTime());
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private void addAllPetsCard(View view) {
        LinearLayout container = view.findViewById(R.id.layout_pets);
        if (container == null) return;

        allPetsCard = new MaterialCardView(requireContext());
        allPetsCard.setRadius(dp(24));
        allPetsCard.setCardBackgroundColor(ContextCompat.getColor(requireContext(), R.color.white));

        TextView label = new TextView(requireContext());
        label.setText("All");
        label.setGravity(Gravity.CENTER);
        label.setTextSize(14);
        label.setTextColor(ContextCompat.getColor(requireContext(), R.color.txt_primary));
        label.setPadding(dp(28), 0, dp(28), 0);
        allPetsCard.addView(label, new ViewGroup.LayoutParams(-2, -1));

        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-2, dp(44));
        params.setMargins(0, 0, dp(12), 0);
        container.addView(allPetsCard, 0, params);
        allPetsCard.setOnClickListener(v -> selectAllPets());
    }

    private void loadPets() {
        new PetRepository(requireContext()).list(result -> {
            if (!isAdded() || !result.isSuccess() || result.getData() == null) {
                return;
            }

            pets = result.getData();

            for (int i = 0; i < petCards.length; i++) {
                boolean visible = i < pets.size();

                petCards[i].setVisibility(visible ? View.VISIBLE : View.GONE);

                if (visible) {
                    PetDto pet = pets.get(i);

                    petLabels[i].setText(pet.name);

                    if (petAvatars[i] != null) {
                        ImageUtils.loadAvatar(
                                requireContext(),
                                petAvatars[i],
                                pet.avatar_url,
                                R.drawable.avatar_default
                        );
                    }
                }
            }

            if (selectedPetId != null) {
                for (int i = 0; i < pets.size(); i++) {
                    if (selectedPetId.equals(pets.get(i).id)) {
                        selectPet(i);
                        return;
                    }
                }
            }

            if (!pets.isEmpty()) {
                selectPet(0);
            } else {
                selectAllPets();
            }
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
            Calendar date = dateAt(i);
            String value = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(date.getTime());
            dayLabels[i].setText(new SimpleDateFormat("EEE", Locale.US).format(date.getTime()));
            dayNumbers[i].setText(String.valueOf(date.get(Calendar.DAY_OF_MONTH)));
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
        dayLabels[index].setTextColor(ContextCompat.getColor(requireContext(),
                selected ? R.color.white : R.color.txt_secondary));
        dayNumbers[index].setTextColor(ContextCompat.getColor(requireContext(),
                selected ? R.color.white : R.color.txt_primary));
    }

    private void selectPet(int index) {
        if (index < 0 || index >= pets.size()) return;
        selectedPetId = pets.get(index).id;
        stylePetCards(index);
        loadTasks();
    }

    private void selectAllPets() {
        selectedPetId = null;
        int muted = ContextCompat.getColor(requireContext(), R.color.stroke_muted);
        if (allPetsCard != null) {
            allPetsCard.setStrokeColor(ContextCompat.getColor(requireContext(), R.color.brand_primary));
            allPetsCard.setStrokeWidth(4);
        }
        for (MaterialCardView card : petCards) {
            card.setStrokeColor(muted);
            card.setStrokeWidth(1);
        }
        loadTasks();
    }

    private void stylePetCards(int selected) {
        int primary = ContextCompat.getColor(requireContext(), R.color.brand_primary);
        int muted = ContextCompat.getColor(requireContext(), R.color.stroke_muted);
        if (allPetsCard != null) {
            allPetsCard.setStrokeColor(muted);
            allPetsCard.setStrokeWidth(1);
        }
        for (int i = 0; i < petCards.length; i++) {
            petCards[i].setStrokeColor(i == selected ? primary : muted);
            petCards[i].setStrokeWidth(i == selected ? 4 : 2);
        }
    }

    private void loadTasks() {
        final int generation = ++requestGeneration;
        for (LinearLayout item : taskItems) {
            if (item != null) item.setVisibility(View.GONE);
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

    /** Khôi phục style bình thường cho item i (item 0 có thể vừa được dùng làm empty state). */
    private void resetItemStyle(int i) {
        taskTimes[i].setVisibility(View.VISIBLE);
        taskTitles[i].setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        taskTitles[i].setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
        ViewGroup.LayoutParams lp = taskTitles[i].getLayoutParams();
        if (lp != null) {
            lp.width = originalTitleWidths[i];
            taskTitles[i].setLayoutParams(lp);
        }
    }

    /** Trạng thái rỗng: ẩn cột giờ, ẩn checkbox, căn giữa chữ trong card. */
    private void showEmptyState(String message) {
        taskItems[0].setVisibility(View.VISIBLE);
        taskTimes[0].setText("");
        taskTimes[0].setVisibility(View.GONE);
        checks[0].setVisibility(View.GONE);

        // Đặt margin của card về 0dp để card căn giữa mượt mà
        ViewGroup.LayoutParams cardLp = taskCards[0].getLayoutParams();
        if (cardLp instanceof ViewGroup.MarginLayoutParams) {
            ((ViewGroup.MarginLayoutParams) cardLp).setMarginStart(0);
            taskCards[0].setLayoutParams(cardLp);
        }

        taskTitles[0].setText(message);
        taskTitles[0].setGravity(Gravity.CENTER);
        taskTitles[0].setTextAlignment(View.TEXT_ALIGNMENT_CENTER);

        ViewGroup.LayoutParams lp = taskTitles[0].getLayoutParams();
        if (lp != null) {
            lp.width = ViewGroup.LayoutParams.MATCH_PARENT;
            taskTitles[0].setLayoutParams(lp);
        }
    }

    private void renderTasks() {
        if (tasks.isEmpty()) {
            showEmptyState("No tasks scheduled");
            return;
        }
        for (int i = 0; i < taskItems.length; i++) {
            if (i < tasks.size()) {
                TaskDto task = tasks.get(i);
                taskItems[i].setVisibility(View.VISIBLE);
                resetItemStyle(i);
                taskTimes[i].setText(task.task_time == null ? "" : task.task_time);
                String names = task.getPetNames();
                String description = task.notes == null || task.notes.trim().isEmpty()
                        ? "" : "\n" + task.notes.trim();
                taskTitles[i].setText((task.title == null ? "" : task.title)
                        + (names.isEmpty() ? "" : " • " + names) + description);
                checks[i].setVisibility(View.VISIBLE);
                checks[i].setChecked(task.completed);
                final int index = i;
                checks[i].setOnClickListener(v -> updateCompletion(index));
            } else {
                taskItems[i].setVisibility(View.GONE);
            }
        }
    }

    private void updateCompletion(int index) {
        if (index < 0 || index >= tasks.size()) return;
        checks[index].setEnabled(false);
        TaskDto task = tasks.get(index);
        boolean requestedState = checks[index].isChecked();
        TaskRepository.Callback<TaskDto> callback = result -> {
            if (!isAdded()) return;
            checks[index].setEnabled(true);
            if (!result.isSuccess()) {
                checks[index].setChecked(!requestedState);
                Toast.makeText(requireContext(),
                        result.getMessage() == null ? "Unable to update task" : result.getMessage(),
                        Toast.LENGTH_SHORT).show();
            }
            loadTasks();
        };
        if (requestedState) taskRepository.complete(task.id, selectedDate, callback);
        else taskRepository.uncomplete(task.id, selectedDate, callback);
    }

    private void showEmpty(String message) {
        tasks.clear();
        showEmptyState(message);
    }
}