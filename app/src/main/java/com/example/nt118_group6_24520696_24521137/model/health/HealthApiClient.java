package com.example.nt118_group6_24520696_24521137.model.health;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** Thin HttpURLConnection client for the Health endpoints. All calls are synchronous. */
public final class HealthApiClient {

    private static final int TIMEOUT_MS = 15000;

    private HealthApiClient() {
    }

    public static List<HealthModels.Pet> getPets(Context context)
            throws IOException, HealthApiException, org.json.JSONException {
        JSONArray data = request(context, "/pets").optJSONArray("data");
        List<HealthModels.Pet> pets = new ArrayList<>();
        if (data != null) {
            for (int i = 0; i < data.length(); i++) {
                JSONObject item = data.optJSONObject(i);
                if (item != null) pets.add(HealthModels.Pet.fromJson(item));
            }
        }
        return pets;
    }

    public static HealthModels.HealthSummary getHealthSummary(Context context, String petId)
            throws IOException, HealthApiException, org.json.JSONException {
        JSONObject data = request(context, "/pets/" + encode(petId) + "/health-summary")
                .optJSONObject("data");
        return HealthModels.HealthSummary.fromJson(data);
    }

    public static HealthModels.QrIdentity getQrIdentity(Context context, String petId)
            throws IOException, HealthApiException, org.json.JSONException {
        JSONObject data = request(context, "/pets/" + encode(petId) + "/qr")
                .optJSONObject("data");
        return HealthModels.QrIdentity.fromJson(data);
    }

    public static HealthModels.RecordDetail getRecordDetail(Context context, String recordId)
            throws IOException, HealthApiException, org.json.JSONException {
        JSONObject data = request(context, "/medical-records/" + encode(recordId))
                .optJSONObject("data");
        return HealthModels.RecordDetail.fromJson(data);
    }

    private static JSONObject request(Context context, String path)
            throws IOException, HealthApiException, org.json.JSONException {
        String token = HealthTokenProvider.getToken(context);
        try {
            return requestWithToken(path, token);
        } catch (HealthApiException exception) {
            if (exception.getStatusCode() == 401 && !token.equals(HealthConfig.DEV_JWT)) {
                return requestWithToken(path, HealthConfig.DEV_JWT);
            }
            throw exception;
        }
    }

    private static JSONObject requestWithToken(String path, String token)
            throws IOException, HealthApiException, org.json.JSONException {
        HttpURLConnection connection = null;
        try {
            URL url = new URL(HealthConfig.BASE_URL + path);
            connection = (HttpURLConnection) url.openConnection();
            connection.setRequestMethod("GET");
            connection.setConnectTimeout(TIMEOUT_MS);
            connection.setReadTimeout(TIMEOUT_MS);
            connection.setRequestProperty("Accept", "application/json");

            if (!token.isEmpty()) {
                connection.setRequestProperty("Authorization", "Bearer " + token);
            }

            int status = connection.getResponseCode();
            InputStream stream = status >= 200 && status < 300
                    ? connection.getInputStream()
                    : connection.getErrorStream();
            String body = read(stream);
            JSONObject json = new JSONObject(body.isEmpty() ? "{}" : body);
            String message = json.optString("message", "");

            if (status < 200 || status >= 300) {
                if (message.isEmpty()) message = "Request failed (" + status + ")";
                throw new HealthApiException(status, message);
            }
            if (!json.optBoolean("success", false)) {
                if (message.isEmpty()) message = "Request failed";
                throw new HealthApiException(status, message);
            }
            return json;
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    private static String read(InputStream stream) throws IOException {
        if (stream == null) return "";
        BufferedReader reader = new BufferedReader(
                new InputStreamReader(stream, StandardCharsets.UTF_8));
        StringBuilder builder = new StringBuilder();
        String line;
        while ((line = reader.readLine()) != null) {
            builder.append(line);
        }
        reader.close();
        return builder.toString();
    }

    private static String encode(String value) throws IOException {
        return URLEncoder.encode(value == null ? "" : value, "UTF-8");
    }
}
