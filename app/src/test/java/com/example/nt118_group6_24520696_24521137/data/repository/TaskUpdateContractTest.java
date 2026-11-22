package com.example.nt118_group6_24520696_24521137.data.repository;

import com.example.nt118_group6_24520696_24521137.data.remote.api.TaskApi;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.Task.TaskCreateRequest;
import com.google.gson.JsonObject;

import org.junit.Test;

import java.util.Arrays;

import okhttp3.Request;
import okio.Buffer;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

import static org.junit.Assert.*;

public class TaskUpdateContractTest {
    private final TaskApi api = new Retrofit.Builder()
            .baseUrl("https://example.invalid/v1/")
            .addConverterFactory(GsonConverterFactory.create()).build().create(TaskApi.class);

    @Test
    public void editUsesOriginalIdAndExplicitlyClearsOptionalFields() throws Exception {
        TaskCreateRequest task = new TaskCreateRequest("Care", null, "2026-11-17", "09:30",
                "once", null, Arrays.asList("pet-one", "pet-two"));
        Request request = api.update("Bearer test", "original-task-id", TaskRepository.updateBody(task)).request();
        assertEquals("PATCH", request.method());
        assertEquals("/v1/tasks/original-task-id", request.url().encodedPath());
        Buffer buffer = new Buffer();
        request.body().writeTo(buffer);
        JsonObject payload = com.google.gson.JsonParser.parseString(buffer.readUtf8()).getAsJsonObject();
        assertTrue(payload.has("notes"));
        assertTrue(payload.get("notes").isJsonNull());
        assertTrue(payload.has("repeat_until"));
        assertTrue(payload.get("repeat_until").isJsonNull());
        assertEquals(2, payload.getAsJsonArray("pet_ids").size());
        assertFalse(payload.has("completed"));
        assertFalse(payload.has("occurrence_date"));
    }

    @Test
    public void editPreservesSavedScheduleAndPets() throws Exception {
        TaskCreateRequest task = new TaskCreateRequest("Care", "Instructions", "2026-11-17", "09:30",
                "weekly", "2027-01-01", Arrays.asList("pet-two", "pet-three"));
        Buffer buffer = new Buffer();
        TaskRepository.updateBody(task).writeTo(buffer);
        JsonObject body = com.google.gson.JsonParser.parseString(buffer.readUtf8()).getAsJsonObject();
        assertEquals("Instructions", body.get("notes").getAsString());
        assertEquals("2026-11-17", body.get("start_date").getAsString());
        assertEquals("09:30", body.get("task_time").getAsString());
        assertEquals("weekly", body.get("repeat_type").getAsString());
        assertEquals("2027-01-01", body.get("repeat_until").getAsString());
        assertEquals("pet-two", body.getAsJsonArray("pet_ids").get(0).getAsString());
        assertEquals("pet-three", body.getAsJsonArray("pet_ids").get(1).getAsString());
    }

    @Test
    public void deleteTargetsWholeTaskRatherThanAnOccurrence() {
        Request request = api.delete("Bearer test", "original-task-id").request();
        assertEquals("DELETE", request.method());
        assertEquals("/v1/tasks/original-task-id", request.url().encodedPath());
    }
}
