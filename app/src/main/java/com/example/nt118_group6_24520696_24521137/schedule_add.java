package com.example.nt118_group6_24520696_24521137;

import android.app.DatePickerDialog;
import android.app.Dialog;
import android.app.TimePickerDialog;
import android.os.Bundle;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.content.res.ResourcesCompat;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.PetDto;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.TaskCreateRequest;
import com.example.nt118_group6_24520696_24521137.data.repository.PetRepository;
import com.example.nt118_group6_24520696_24521137.data.repository.TaskRepository;
import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import com.example.nt118_group6_24520696_24521137.data.ImageUtils;
public class schedule_add extends BottomSheetDialogFragment {
    private EditText taskName, dateInput, timeInput;
    private AutoCompleteTextView frequencyInput;
    private MaterialButton addButton;
    private TaskRepository taskRepository;
    private List<PetDto> pets = new ArrayList<>();
    private List<MaterialCardView> petCards = new ArrayList<>();
    private String selectedPetId;
    private boolean submitting;

    @Override
    public void onStart() {
        super.onStart();
        Dialog dialog = getDialog();
        if (dialog instanceof BottomSheetDialog) {
            if (dialog.getWindow() != null) {
                dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
            }
            FrameLayout sheet = dialog.findViewById(com.google.android.material.R.id.design_bottom_sheet);
            if (sheet != null) {
                sheet.setBackgroundResource(android.R.color.transparent);
                BottomSheetBehavior<FrameLayout> behavior = BottomSheetBehavior.from(sheet);
                behavior.setState(BottomSheetBehavior.STATE_EXPANDED);
                behavior.setSkipCollapsed(true);
            }
        }
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle state) {
        return inflater.inflate(R.layout.fragment_schedule_add, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        super.onViewCreated(view, state);
        taskRepository = new TaskRepository(requireContext());
        taskName = view.findViewById(R.id.et_task_name);
        dateInput = view.findViewById(R.id.et_date);
        timeInput = view.findViewById(R.id.et_time);
        frequencyInput = view.findViewById(R.id.et_frequency);
        addButton = view.findViewById(R.id.btn_add_task);

        View close = view.findViewById(R.id.card_close);
        if (close != null) close.setOnClickListener(v -> dismiss());

        if (dateInput != null) {
            dateInput.setInputType(android.text.InputType.TYPE_NULL);
            dateInput.setOnClickListener(v -> showDatePicker());
        }
        if (timeInput != null) {
            timeInput.setInputType(android.text.InputType.TYPE_NULL);
            timeInput.setOnClickListener(v -> showTimePicker());
        }
        if (frequencyInput != null) {
            String[] values = {"Once", "Every day", "Every week"};
            frequencyInput.setAdapter(new ArrayAdapter<>(requireContext(),
                    android.R.layout.simple_dropdown_item_1line, values));
            frequencyInput.setText("Every day", false);
        }

        String argumentPetId = getArguments() == null ? null : getArguments().getString("pet_id");
        loadPets(argumentPetId);
        if (addButton != null) addButton.setOnClickListener(v -> submit());
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private void loadPets(String requestedPetId) {
        new PetRepository(requireContext()).list(result -> {
            if (!isAdded()) return;
            if (!result.isSuccess() || result.getData() == null || result.getData().isEmpty()) {
                Toast.makeText(requireContext(), "Add a pet before creating a task", Toast.LENGTH_LONG).show();
                return;
            }
            pets = result.getData();
            LinearLayout chips = requireView().findViewById(R.id.layout_pet_chips);
            if (chips == null) {
                showValidation("Pet selector is unavailable");
                return;
            }
            renderPetChips(chips);

            int selected = 0;
            if (requestedPetId != null) {
                for (int i = 0; i < pets.size(); i++) {
                    if (requestedPetId.equals(pets.get(i).id)) {
                        selected = i;
                        break;
                    }
                }
            }
            selectPet(selected);
        });
    }

    /** Vẽ pet chip giống hệt pet card ở màn home (không có chip "All"). */
    private void renderPetChips(LinearLayout container) {
        container.removeAllViews();
        container.setOrientation(LinearLayout.HORIZONTAL);
        petCards = new ArrayList<>();

        int white = ContextCompat.getColor(requireContext(), R.color.white);
        int muted = ContextCompat.getColor(requireContext(), R.color.stroke_muted);
        int secondary = ContextCompat.getColor(requireContext(), R.color.txt_secondary);

        for (int i = 0; i < pets.size(); i++) {
            final int index = i;
            PetDto pet = pets.get(i);

            // Card ngoài: cao 44dp, bo 24dp, viền mảnh
            MaterialCardView card = new MaterialCardView(requireContext());
            card.setCardBackgroundColor(white);
            card.setRadius(dp(24));
            card.setCardElevation(0);
            card.setStrokeColor(muted);
            card.setStrokeWidth(2);

            // Hàng ngang: avatar tròn + tên
            LinearLayout row = new LinearLayout(requireContext());
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(12), 0, dp(12), 0);

            MaterialCardView avatar = new MaterialCardView(requireContext());
            avatar.setRadius(dp(16));
            avatar.setCardElevation(0);
            ImageView image = new ImageView(requireContext());
            image.setScaleType(ImageView.ScaleType.CENTER_CROP);
            image.setContentDescription(null);

// Load avatar của pet, sử dụng ảnh mặc định nếu URL null hoặc tải ảnh thất bại.
            ImageUtils.loadAvatar(
                    requireContext(),
                    image,
                    pet.avatar_url,
                    R.drawable.avatar_default
            );

            avatar.addView(image, new ViewGroup.LayoutParams(-1, -1));
            row.addView(avatar, new LinearLayout.LayoutParams(dp(32), dp(32)));

            TextView name = new TextView(requireContext());
            name.setText(pet.name);
            name.setTextSize(14);
            name.setTextColor(secondary);
            android.graphics.Typeface font = ResourcesCompat.getFont(requireContext(), R.font.figtree);
            if (font != null) name.setTypeface(font);
            LinearLayout.LayoutParams nameParams = new LinearLayout.LayoutParams(-2, -2);
            nameParams.setMarginStart(dp(8));
            row.addView(name, nameParams);

            card.addView(row, new ViewGroup.LayoutParams(-2, -1));

            // Khoảng cách 12dp giữa các chip
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-2, dp(44));
            params.setMargins(0, 0, i == pets.size() - 1 ? 0 : dp(12), 0);
            container.addView(card, params);

            card.setOnClickListener(v -> selectPet(index));
            petCards.add(card);
        }
    }

    private void selectPet(int index) {
        if (index < 0 || index >= pets.size()) return;
        selectedPetId = pets.get(index).id;
        stylePetCards(index);
    }

    private void stylePetCards(int selected) {
        int primary = ContextCompat.getColor(requireContext(), R.color.brand_primary);
        int muted = ContextCompat.getColor(requireContext(), R.color.stroke_muted);
        for (int i = 0; i < petCards.size(); i++) {
            petCards.get(i).setStrokeColor(i == selected ? primary : muted);
            petCards.get(i).setStrokeWidth(i == selected ? 4 : 2);
        }
    }

    private void submit() {
        if (submitting) return;
        String title = value(taskName);
        String date = parseDate(value(dateInput));
        String time = parseTime(value(timeInput));
        String frequency = value(frequencyInput);

        if (selectedPetId == null) { showValidation("Please select a pet"); return; }
        if (title.isEmpty()) { showValidation("Please enter a task name"); return; }
        if (date == null) { showValidation("Please select a valid date"); return; }
        if (time == null) { showValidation("Please select a valid time"); return; }

        String repeat = frequency.equals("Every day") ? "daily" : frequency.equals("Every week") ? "weekly" : "once";
        if (!frequency.equals("Once") && !frequency.equals("Every day") && !frequency.equals("Every week")) {
            showValidation("Please select a valid frequency");
            return;
        }

        submitting = true;
        if (addButton != null) {
            addButton.setEnabled(false);
            addButton.setText("Adding…");
        }
        taskRepository.create(new TaskCreateRequest(title, null, date, time, repeat, null,
                Collections.singletonList(selectedPetId)), result -> {
            if (!isAdded()) return;
            submitting = false;
            if (addButton != null) {
                addButton.setEnabled(true);
                addButton.setText("Add Task");
            }
            if (result.isSuccess()) {
                Toast.makeText(requireContext(), "Task added", Toast.LENGTH_SHORT).show();
                dismiss();
            } else {
                showValidation(result.getMessage() == null ? "Unable to add task" : result.getMessage());
            }
        });
    }

    private String value(TextView field) {
        return field == null || field.getText() == null ? "" : field.getText().toString().trim();
    }

    private void showValidation(String message) {
        if (isAdded()) Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
    }

    private String parseDate(String value) {
        if (value.isEmpty()) return null;
        try {
            SimpleDateFormat input = new SimpleDateFormat("dd/MM/yyyy", Locale.US);
            input.setLenient(false);
            Date parsed = input.parse(value);
            return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(parsed);
        } catch (ParseException ignored) {
            return null;
        }
    }

    private String parseTime(String value) {
        if (value.isEmpty()) return null;
        try {
            SimpleDateFormat input = new SimpleDateFormat("hh:mm a", Locale.US);
            input.setLenient(false);
            return new SimpleDateFormat("HH:mm", Locale.US).format(input.parse(value));
        } catch (ParseException ignored) {
            return null;
        }
    }

    private void showDatePicker() {
        Calendar c = Calendar.getInstance();
        new DatePickerDialog(requireContext(),
                (v, year, month, day) -> dateInput.setText(String.format(Locale.US, "%02d/%02d/%04d", day, month + 1, year)),
                c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)).show();
    }

    private void showTimePicker() {
        Calendar c = Calendar.getInstance();
        new TimePickerDialog(requireContext(), (v, hour, minute) -> {
            String suffix = hour >= 12 ? "PM" : "AM";
            int h = hour % 12;
            if (h == 0) h = 12;
            timeInput.setText(String.format(Locale.US, "%02d:%02d %s", h, minute, suffix));
        }, c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE), false).show();
    }
}