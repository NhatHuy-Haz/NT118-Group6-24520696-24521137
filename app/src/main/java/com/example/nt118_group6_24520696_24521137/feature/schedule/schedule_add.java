package com.example.nt118_group6_24520696_24521137.feature.schedule;

import com.example.nt118_group6_24520696_24521137.R;
import android.app.DatePickerDialog;
import android.app.Dialog;
import android.app.TimePickerDialog;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.nt118_group6_24520696_24521137.data.DateUtils;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.Pet.PetDto;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.Task.TaskCreateRequest;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.Task.TaskDto;
import com.example.nt118_group6_24520696_24521137.data.repository.PetRepository;
import com.example.nt118_group6_24520696_24521137.data.repository.TaskRepository;
import com.example.nt118_group6_24520696_24521137.data.repository.Resource;
import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;
import com.google.android.material.button.MaterialButton;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class schedule_add extends BottomSheetDialogFragment {

    private EditText taskName, notesInput, dateInput, timeInput, repeatUntilInput;
    private LinearLayout repeatUntilLayout;
    private TextView selectPetLabel;
    private AutoCompleteTextView frequencyInput;
    private MaterialButton addButton;
    private TaskRepository taskRepository;
    private RecyclerView recyclerPets;
    private PetSelectMultiAdapter petAdapter;
    private List<PetDto> pets = new ArrayList<>();
    private final Set<String> selectedPetIds = new LinkedHashSet<>();
    private SaveState saveState;

    public static class SaveState extends ViewModel {
        final MutableLiveData<Resource<TaskDto>> result = new MutableLiveData<>();
        boolean submitting;

        void save(TaskRepository repository, String id, TaskCreateRequest request) {
            if (submitting) return;
            submitting = true;
            TaskRepository.Callback<TaskDto> callback = response -> {
                submitting = false;
                result.setValue(response);
            };
            if (id == null) repository.create(request, callback);
            else repository.update(id, request, callback);
        }
    }
    private String editingTaskId;
    private boolean detailsLoaded;
    private Bundle restoredDraft;
    private View formView;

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
        formView = view;
        detailsLoaded = false;
        saveState = new ViewModelProvider(this).get(SaveState.class);
        restoredDraft = state;
        editingTaskId = getArguments() == null ? null : getArguments().getString("task_id");
        taskRepository = new TaskRepository(requireContext().getApplicationContext());
        recyclerPets = view.findViewById(R.id.recycler_select_pets);
        selectPetLabel = view.findViewById(R.id.tv_select_pet_label);
        taskName = view.findViewById(R.id.et_task_name);
        notesInput = view.findViewById(R.id.et_notes);
        dateInput = view.findViewById(R.id.et_date);
        timeInput = view.findViewById(R.id.et_time);
        frequencyInput = view.findViewById(R.id.et_frequency);
        repeatUntilLayout = view.findViewById(R.id.layout_repeat_until);
        repeatUntilInput = view.findViewById(R.id.et_repeat_until);
        addButton = view.findViewById(R.id.btn_add_task);

        if (recyclerPets != null) {
            recyclerPets.setLayoutManager(
                    new LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false)
            );
            petAdapter = new PetSelectMultiAdapter(selectedIds -> {
                if (saveState.submitting) {
                    petAdapter.setData(pets, selectedPetIds);
                    return;
                }
                selectedPetIds.clear();
                selectedPetIds.addAll(selectedIds);
                updatePetLabel();
            });
            recyclerPets.setAdapter(petAdapter);
        }

        View close = view.findViewById(R.id.card_close);
        if (close != null) close.setOnClickListener(v -> { if (!saveState.submitting) dismiss(); });

        if (dateInput != null) {
            dateInput.setInputType(android.text.InputType.TYPE_NULL);
            dateInput.setOnClickListener(v -> showDatePicker());
            // Default to today
            SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy", Locale.US);
            dateInput.setText(sdf.format(new Date()));
        }

        if (timeInput != null) {
            timeInput.setInputType(android.text.InputType.TYPE_NULL);
            timeInput.setOnClickListener(v -> showTimePicker());
            // Default to current time or next hour
            Calendar now = Calendar.getInstance();
            int hour = now.get(Calendar.HOUR_OF_DAY);
            int min = now.get(Calendar.MINUTE);
            String suffix = hour >= 12 ? "PM" : "AM";
            int h = hour % 12;
            if (h == 0) h = 12;
            timeInput.setText(String.format(Locale.US, "%02d:%02d %s", h, min, suffix));
        }

        if (repeatUntilInput != null) {
            repeatUntilInput.setInputType(android.text.InputType.TYPE_NULL);
            repeatUntilInput.setOnClickListener(v -> showRepeatUntilPicker());
        }

        if (frequencyInput != null) {
            String[] values = {"Once", "Every day", "Every week", "Every month"};
            frequencyInput.setAdapter(new ArrayAdapter<>(requireContext(),
                    android.R.layout.simple_dropdown_item_1line, values));
            frequencyInput.setText("Every day", false);
            frequencyInput.setOnItemClickListener((parent, v, position, id) -> {
                String selected = (String) parent.getItemAtPosition(position);
                updateRepeatUntilVisibility(selected);
            });
            updateRepeatUntilVisibility("Every day");
        }

        String argumentPetId = getArguments() == null ? null : getArguments().getString("pet_id");
        ((TextView) view.findViewById(R.id.tv_task_form_title)).setText(
                editingTaskId == null ? R.string.task_add : R.string.task_edit);
        addButton.setText(editingTaskId == null ? R.string.task_add : R.string.task_loading);
        addButton.setEnabled(false);
        addButton.setOnClickListener(v -> {
            if (!detailsLoaded) loadPets(argumentPetId);
            else submit();
        });
        setFieldsEnabled(false);
        setCancelable(!saveState.submitting);
        observeSave();
        loadPets(argumentPetId);
    }

    private void updateRepeatUntilVisibility(String frequency) {
        if (repeatUntilLayout != null) {
            if ("Once".equalsIgnoreCase(frequency)) {
                repeatUntilLayout.setVisibility(View.GONE);
                if (repeatUntilInput != null) repeatUntilInput.setText("");
            } else {
                repeatUntilLayout.setVisibility(View.VISIBLE);
            }
        }
    }

    private void updatePetLabel() {
        if (selectPetLabel != null) {
            int count = selectedPetIds.size();
            if (count == 0) {
                selectPetLabel.setText("Select Pet (None selected)");
            } else if (count == 1) {
                selectPetLabel.setText("Select Pet (1 selected)");
            } else {
                selectPetLabel.setText("Select Pet (" + count + " selected)");
            }
        }
    }

    private void loadPets(String requestedPetId) {
        addButton.setEnabled(false);
        View expectedPetsView = formView;
        new PetRepository(requireContext()).list(result -> {
            if (!isAdded() || getView() != expectedPetsView) return;
            if (!result.isSuccess() || result.getData() == null) {
                showLoadFailure();
                return;
            }
            if (result.getData().isEmpty()) {
                Toast.makeText(requireContext(), "Add a pet before creating a task", Toast.LENGTH_LONG).show();
                dismiss();
                return;
            }
            pets = result.getData();

            if (restoredDraft != null && restoredDraft.getBoolean("draft_loaded")) {
                restoreDraft();
                finishLoading();
            } else if (editingTaskId != null) {
                View expectedView = formView;
                taskRepository.get(editingTaskId, details -> {
                    if (!isAdded() || getView() != expectedView) return;
                    if (!details.isSuccess() || details.getData() == null) {
                        showLoadFailure();
                        return;
                    }
                    TaskDto task = details.getData();
                    taskName.setText(task.title);
                    notesInput.setText(task.notes);
                    dateInput.setText(displayDate(task.start_date));
                    timeInput.setText(displayTime(task.task_time));
                    String frequency = "once".equals(task.repeat_type) ? "Once"
                            : "weekly".equals(task.repeat_type) ? "Every week"
                            : "monthly".equals(task.repeat_type) ? "Every month" : "Every day";
                    frequencyInput.setText(frequency, false);
                    updateRepeatUntilVisibility(frequency);
                    repeatUntilInput.setText(displayDate(task.repeat_until));
                    selectedPetIds.clear();
                    if (task.pets != null) for (PetDto pet : task.pets) selectedPetIds.add(pet.id);
                    formView.findViewById(R.id.tv_task_series_notice).setVisibility(
                            "once".equals(task.repeat_type) ? View.GONE : View.VISIBLE);
                    finishLoading();
                });
            } else {
                selectedPetIds.clear();
                if (requestedPetId != null) {
                    for (PetDto pet : pets) if (requestedPetId.equals(pet.id)) selectedPetIds.add(pet.id);
                }
                if (selectedPetIds.isEmpty()) selectedPetIds.add(pets.get(0).id);
                finishLoading();
            }
        });
    }

    private void submit() {
        if (saveState.submitting || !detailsLoaded) return;

        String title = value(taskName);
        String notes = value(notesInput);
        String date = parseDate(value(dateInput));
        String time = parseTime(value(timeInput));
        String frequency = value(frequencyInput);
        String repeatUntil = parseDate(value(repeatUntilInput));

        if (selectedPetIds.isEmpty()) {
            showValidation("Please select at least one pet");
            return;
        }
        if (title.isEmpty()) {
            showValidation("Please enter a task name");
            return;
        }
        if (date == null) {
            showValidation("Please select a valid date");
            return;
        }
        if (time == null) {
            showValidation("Please select a valid time");
            return;
        }

        String repeat;
        if ("Every day".equalsIgnoreCase(frequency)) {
            repeat = "daily";
        } else if ("Every week".equalsIgnoreCase(frequency)) {
            repeat = "weekly";
        } else if ("Every month".equalsIgnoreCase(frequency)) {
            repeat = "monthly";
        } else if ("Once".equalsIgnoreCase(frequency)) {
            repeat = "once";
            repeatUntil = null;
        } else {
            showValidation("Please select a valid frequency");
            return;
        }

        if (repeatUntil != null) {
            LocalDate startDateObj = DateUtils.parse(date);
            LocalDate untilDateObj = DateUtils.parse(repeatUntil);
            if (startDateObj != null && untilDateObj != null && untilDateObj.isBefore(startDateObj)) {
                showValidation("Repeat until date cannot be before start date");
                return;
            }
        }

        setCancelable(false);
        setFieldsEnabled(false);
        if (addButton != null) {
            addButton.setEnabled(false);
            addButton.setText(R.string.task_saving);
        }

        List<String> petIds = new ArrayList<>(selectedPetIds);
        TaskCreateRequest request = new TaskCreateRequest(
                title,
                notes.isEmpty() ? null : notes,
                date,
                time,
                repeat,
                repeatUntil,
                petIds
        );

        saveState.save(taskRepository, editingTaskId, request);
    }

    private void observeSave() {
        saveState.result.observe(getViewLifecycleOwner(), result -> {
            if (result == null) return;
            saveState.result.setValue(null);
            setCancelable(true);
            if (result.isSuccess()) {
                Toast.makeText(requireContext(), R.string.task_saved, Toast.LENGTH_SHORT).show();
                getParentFragmentManager().setFragmentResult("task_changed", new Bundle());
                dismiss();
            } else {
                addButton.setEnabled(detailsLoaded);
                addButton.setText(editingTaskId == null ? R.string.task_add : R.string.task_save);
                setFieldsEnabled(detailsLoaded);
                showValidation(result.getMessage() == null ? getString(R.string.task_save_failed) : result.getMessage());
            }
        });
    }

    private void setFieldsEnabled(boolean enabled) {
        taskName.setEnabled(enabled);
        notesInput.setEnabled(enabled);
        dateInput.setEnabled(enabled);
        timeInput.setEnabled(enabled);
        frequencyInput.setEnabled(enabled);
        repeatUntilInput.setEnabled(enabled);
    }

    private void showLoadFailure() {
        addButton.setEnabled(true);
        addButton.setText(R.string.task_retry);
        showValidation(getString(R.string.task_load_failed));
    }

    private void finishLoading() {
        detailsLoaded = true;
        petAdapter.setData(pets, selectedPetIds);
        updatePetLabel();
        addButton.setEnabled(!saveState.submitting);
        setFieldsEnabled(!saveState.submitting);
        addButton.setText(saveState.submitting ? R.string.task_saving
                : editingTaskId == null ? R.string.task_add : R.string.task_save);
    }

    private String displayDate(String date) {
        if (date == null || date.length() < 10) return "";
        LocalDate parsed = DateUtils.parse(date.substring(0, 10));
        return parsed == null ? "" : parsed.format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy"));
    }

    private String displayTime(String time) {
        if (time == null || time.length() < 5) return "";
        try {
            return java.time.LocalTime.parse(time.substring(0, 5)).format(
                    java.time.format.DateTimeFormatter.ofPattern("hh:mm a", Locale.US));
        } catch (java.time.format.DateTimeParseException ignored) {
            return "";
        }
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle out) {
        super.onSaveInstanceState(out);
        out.putBoolean("draft_loaded", detailsLoaded);
        if (!detailsLoaded || formView == null) return;
        out.putString("draft_title", value(taskName));
        out.putString("draft_notes", value(notesInput));
        out.putString("draft_date", value(dateInput));
        out.putString("draft_time", value(timeInput));
        out.putString("draft_frequency", value(frequencyInput));
        out.putString("draft_until", value(repeatUntilInput));
        out.putStringArrayList("draft_pets", new ArrayList<>(selectedPetIds));
        out.putBoolean("draft_series", formView.findViewById(R.id.tv_task_series_notice).getVisibility() == View.VISIBLE);
    }

    private void restoreDraft() {
        taskName.setText(restoredDraft.getString("draft_title"));
        notesInput.setText(restoredDraft.getString("draft_notes"));
        dateInput.setText(restoredDraft.getString("draft_date"));
        timeInput.setText(restoredDraft.getString("draft_time"));
        String frequency = restoredDraft.getString("draft_frequency");
        frequencyInput.setText(frequency, false);
        updateRepeatUntilVisibility(frequency);
        repeatUntilInput.setText(restoredDraft.getString("draft_until"));
        selectedPetIds.clear();
        ArrayList<String> ids = restoredDraft.getStringArrayList("draft_pets");
        if (ids != null) selectedPetIds.addAll(ids);
        formView.findViewById(R.id.tv_task_series_notice).setVisibility(
                restoredDraft.getBoolean("draft_series") ? View.VISIBLE : View.GONE);
        restoredDraft = null;
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        formView = null;
        taskName = notesInput = dateInput = timeInput = repeatUntilInput = null;
        frequencyInput = null;
        repeatUntilLayout = null;
        selectPetLabel = null;
        addButton = null;
        if (recyclerPets != null) recyclerPets.setAdapter(null);
        recyclerPets = null;
        petAdapter = null;
    }

    private String value(TextView field) {
        return field == null || field.getText() == null ? "" : field.getText().toString().trim();
    }

    private void showValidation(String message) {
        if (isAdded()) Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
    }

    private String parseDate(String value) {
        if (value == null || value.isEmpty()) return null;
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
        if (value == null || value.isEmpty()) return null;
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
        String currentVal = value(dateInput);
        if (!currentVal.isEmpty()) {
            try {
                Date d = new SimpleDateFormat("dd/MM/yyyy", Locale.US).parse(currentVal);
                if (d != null) c.setTime(d);
            } catch (Exception ignored) {}
        }
        new DatePickerDialog(requireContext(),
                (v, year, month, day) -> dateInput.setText(String.format(Locale.US, "%02d/%02d/%04d", day, month + 1, year)),
                c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)).show();
    }

    private void showRepeatUntilPicker() {
        Calendar c = Calendar.getInstance();
        String currentVal = value(repeatUntilInput);
        if (!currentVal.isEmpty()) {
            try {
                Date d = new SimpleDateFormat("dd/MM/yyyy", Locale.US).parse(currentVal);
                if (d != null) c.setTime(d);
            } catch (Exception ignored) {}
        } else {
            // Default picker to start date or 1 month ahead
            String startVal = value(dateInput);
            if (!startVal.isEmpty()) {
                try {
                    Date d = new SimpleDateFormat("dd/MM/yyyy", Locale.US).parse(startVal);
                    if (d != null) {
                        c.setTime(d);
                        c.add(Calendar.MONTH, 1);
                    }
                } catch (Exception ignored) {}
            }
        }
        DatePickerDialog dialog = new DatePickerDialog(requireContext(),
                (v, year, month, day) -> repeatUntilInput.setText(String.format(Locale.US, "%02d/%02d/%04d", day, month + 1, year)),
                c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH));
        dialog.setButton(DatePickerDialog.BUTTON_NEUTRAL, "Clear", (d, which) -> {
            if (repeatUntilInput != null) repeatUntilInput.setText("");
        });
        dialog.show();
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
