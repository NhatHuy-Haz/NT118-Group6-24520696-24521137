package com.example.nt118_group6_24520696_24521137.data.repository;

import android.content.Context;
import com.example.nt118_group6_24520696_24521137.feature.schedule.Reminders;

import com.example.nt118_group6_24520696_24521137.data.local.SessionManager;
import com.example.nt118_group6_24520696_24521137.data.remote.api.*;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.*;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.Task.TaskCreateRequest;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.Task.TaskDto;
import com.google.gson.Gson;

import java.util.*;

import retrofit2.*;

public class TaskRepository {

 public interface Callback<T> {
  void onResult(Resource<T> r);
 }

 private final Context context;
 private static long revision;
 private final TaskApi api;
 private final SessionManager session;
 private final Gson gson = new Gson();

 public TaskRepository(Context c) {
  context = c.getApplicationContext();
  api = RetrofitClient.getInstance().create(TaskApi.class);
  session = new SessionManager(c);
 }

 private String token() {
  return "Bearer " + session.getToken();
 }

 private <T> void enqueue(Call<ApiResponse<T>> call, Callback<T> cb) {
  call.enqueue(new retrofit2.Callback<ApiResponse<T>>() {
   @Override
   public void onResponse(Call<ApiResponse<T>> c, Response<ApiResponse<T>> r) {
    if (r.isSuccessful() && r.body() != null && r.body().isSuccess()) {
     cb.onResult(Resource.success(r.body().getData(), r.body().getMessage()));
    } else {
     String message = "Unable to complete task request";
     try {
      if (r.errorBody() != null) {
       ApiResponse<?> error = gson.fromJson(
               r.errorBody().charStream(),
               ApiResponse.class
       );
       if (error != null
               && error.getError() != null
               && error.getError().getMessage() != null) {
        message = error.getError().getMessage();
       }
      }
     } catch (Exception ignored) {
     }
     cb.onResult(Resource.error(message, "HTTP_ERROR"));
    }
   }

   @Override
   public void onFailure(Call<ApiResponse<T>> c, Throwable e) {
    cb.onResult(Resource.error(
            e.getMessage() == null ? "Cannot connect to server" : e.getMessage(),
            "NETWORK_ERROR"
    ));
   }
  });
 }

 public void syncReminders() {
  String accountToken = token();
  long request = ++revision;
  enqueue(api.reminders(accountToken), result -> {
   if (request == revision && accountToken.equals(token()) && result.isSuccess() && result.getData() != null)
    Reminders.replace(context, result.getData());
  });
 }

 public void list(String date, String petId, String status, Callback<List<TaskDto>> cb) {
  String requestedToken = token();
  enqueue(api.list(token(), date, petId, status), r -> {
   if (requestedToken.equals(token()) && r.isSuccess()) {
    syncReminders();
   }
   cb.onResult(r);
  });
 }

 public void listOverdue(String beforeDate, String petId, Callback<List<TaskDto>> cb) {
  enqueue(api.list(token(), beforeDate, petId, "overdue"), cb);
 }

 public void create(TaskCreateRequest b, Callback<TaskDto> cb) {
  String requestedToken = token();
  enqueue(api.create(token(), b), r -> {
   if (requestedToken.equals(token()) && r.isSuccess()) {
    Reminders.save(context, r.getData());
    syncReminders();
   }
   cb.onResult(r);
  });
 }

 public void get(String id, Callback<TaskDto> cb) {
  enqueue(api.get(token(), id), cb);
 }

 public void update(String id, TaskCreateRequest body, Callback<TaskDto> cb) {
  String requestedToken = token();
  enqueue(api.update(token(), id, updateBody(body)), r -> {
   if (requestedToken.equals(token()) && r.isSuccess()) {
    Reminders.save(context, r.getData());
    syncReminders();
   }
   cb.onResult(r);
  });
 }

 static okhttp3.RequestBody updateBody(TaskCreateRequest body) {
  com.google.gson.JsonObject json = new Gson().toJsonTree(body).getAsJsonObject();
  // PATCH distinguishes an explicit clear from an omitted field.
  if (body.notes == null) json.add("notes", com.google.gson.JsonNull.INSTANCE);
  if (body.repeat_until == null) json.add("repeat_until", com.google.gson.JsonNull.INSTANCE);
  // A raw JSON body keeps explicit nulls even though the shared Gson converter omits them.
  return okhttp3.RequestBody.create(okhttp3.MediaType.get("application/json; charset=utf-8"), json.toString());
 }

 public void delete(String id, Callback<TaskDto> cb) {
  String requestedToken = token();
  enqueue(api.delete(token(), id), r -> {
   if (requestedToken.equals(token()) && r.isSuccess()) {
    Reminders.remove(context, id);
    syncReminders();
   }
   cb.onResult(r);
  });
 }

 public void complete(String id, String date, Callback<TaskDto> cb) {
  String requestedToken = token();
  enqueue(api.complete(token(), id, date), r -> {
   if (requestedToken.equals(token()) && r.isSuccess()) {
    Reminders.complete(context, id, date, true);
    syncReminders();
   }
   cb.onResult(r);
  });
 }

 public void uncomplete(String id, String date, Callback<TaskDto> cb) {
  String requestedToken = token();
  enqueue(api.uncomplete(token(), id, date), r -> {
   if (requestedToken.equals(token()) && r.isSuccess()) {
    Reminders.complete(context, id, date, false);
    syncReminders();
   }
   cb.onResult(r);
  });
 }
}
