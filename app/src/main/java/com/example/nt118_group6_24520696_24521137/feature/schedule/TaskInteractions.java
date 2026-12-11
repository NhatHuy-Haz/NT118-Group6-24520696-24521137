package com.example.nt118_group6_24520696_24521137.feature.schedule;

import com.example.nt118_group6_24520696_24521137.R;
import android.os.Bundle;
import android.view.View;
import android.widget.CheckBox;
import android.widget.PopupMenu;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.DefaultLifecycleObserver;
import androidx.lifecycle.LifecycleOwner;

import com.example.nt118_group6_24520696_24521137.data.remote.dto.Task.TaskDto;
import com.example.nt118_group6_24520696_24521137.data.repository.TaskRepository;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

/** Shared card actions; completion belongs exclusively to the checkbox. */
public final class TaskInteractions {
    private TaskInteractions() {}

    public static void bind(Fragment owner, View root, View card, CheckBox check, TaskDto task,
                     TaskRepository repository, Runnable refresh) {
        View.OnClickListener edit = v -> {
            if (!check.isEnabled()) return;
            if (owner.getParentFragmentManager().findFragmentByTag("task_editor") != null) return;
            schedule_add editor = new schedule_add();
            Bundle args = new Bundle();
            args.putString("task_id", task.id);
            editor.setArguments(args);
            editor.show(owner.getParentFragmentManager(), "task_editor");
        };
        View.OnLongClickListener options = v -> {
            if (!check.isEnabled()) return true;
            PopupMenu menu = new PopupMenu(v.getContext(), v);
            menu.getMenu().add(R.string.task_delete);
            menu.setOnMenuItemClickListener(item -> {
                confirmDelete(owner, task, repository, refresh);
                return true;
            });
            menu.show();
            owner.getViewLifecycleOwner().getLifecycle().addObserver(new DefaultLifecycleObserver() {
                @Override public void onDestroy(LifecycleOwner lifecycleOwner) {
                    menu.dismiss();
                }
            });
            return true;
        };
        root.setOnClickListener(edit);
        root.setOnLongClickListener(options);
        card.setOnClickListener(edit);
        card.setOnLongClickListener(options);
        // Consume a hold on the tick without turning it into a card action or a click.
        check.setOnLongClickListener(v -> true);
    }

    private static void confirmDelete(Fragment owner, TaskDto task, TaskRepository repository,
                                      Runnable refresh) {
        String message = owner.getString(R.string.task_delete_confirmation, task.title);
        if (!"once".equals(task.repeat_type)) {
            message += "\n\n" + owner.getString(R.string.task_delete_series);
        }
        if (task.pets != null && task.pets.size() > 1) {
            message += "\n\n" + owner.getString(R.string.task_delete_all_pets);
        }
        AlertDialog dialog = new MaterialAlertDialogBuilder(owner.requireContext())
                .setTitle(R.string.task_delete)
                .setMessage(message)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.task_delete, null)
                .create();
        View ownerView = owner.getView();
        dialog.setOnShowListener(ignored -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            if (!v.isEnabled()) return;
            v.setEnabled(false);
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setText(R.string.task_deleting);
            dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setEnabled(false);
            dialog.setCancelable(false);
            repository.delete(task.id, result -> {
                if (!owner.isAdded() || owner.getView() != ownerView) return;
                if (result.isSuccess()) {
                    dialog.dismiss();
                    refresh.run();
                    owner.getParentFragmentManager().setFragmentResult("task_changed", new Bundle());
                } else {
                    v.setEnabled(true);
                    dialog.getButton(AlertDialog.BUTTON_POSITIVE).setText(R.string.task_delete);
                    dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setEnabled(true);
                    dialog.setCancelable(true);
                    Toast.makeText(owner.requireContext(), result.getMessage() == null
                            ? owner.getString(R.string.task_delete_failed) : result.getMessage(), Toast.LENGTH_LONG).show();
                }
            });
        }));
        owner.getViewLifecycleOwner().getLifecycle().addObserver(new DefaultLifecycleObserver() {
            @Override public void onDestroy(LifecycleOwner lifecycleOwner) {
                dialog.dismiss();
            }
        });
        dialog.show();
    }
}
