package com.example.nt118_group6_24520696_24521137.feature.home;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

class ChatSessionState {
    static final String PREFIX_YOU = "You ? ";
    static final String PREFIX_PAWLY = "Pawly ? ";
    static final int MAX_TRANSCRIPT = 40;
    static final int MAX_HISTORY_TURNS = 3;
    static final int MAX_REPLY_HISTORY_CHARS = 4000;

    enum SendOutcome {
        NO_OP,
        EXPIRED,
        SEND
    }

    static final class SendPlan {
        final SendOutcome outcome;
        final String message;
        final boolean appendedNewOutgoing;

        SendPlan(SendOutcome outcome, String message, boolean appendedNewOutgoing) {
            this.outcome = outcome;
            this.message = message;
            this.appendedNewOutgoing = appendedNewOutgoing;
        }
    }

    String session = UUID.randomUUID().toString();
    ArrayList<String> transcript = new ArrayList<>();
    String owner = "";
    String failedMessage;
    String lastError;
    boolean expired;
    boolean loading;

    boolean syncOwner(String currentOwner) {
        String normalized = currentOwner == null ? "" : currentOwner;
        if (!Objects.equals(normalized, owner)) {
            clear();
            owner = normalized;
            return false;
        }
        return true;
    }

    void clear() {
        transcript.clear();
        expired = false;
        loading = false;
        failedMessage = null;
        lastError = null;
        session = UUID.randomUUID().toString();
    }

    SendPlan prepareSend(String rawDraft, boolean retry, String token) {
        if (loading || expired) {
            return new SendPlan(SendOutcome.NO_OP, null, false);
        }
        String draft = rawDraft == null ? "" : rawDraft.trim();
        if (!retry && !draft.isEmpty() && !draft.equals(failedMessage)) {
            failedMessage = null;
            lastError = null;
        }
        String userMessage = retry || failedMessage != null ? failedMessage : draft;
        if (userMessage == null || userMessage.isEmpty()) {
            return new SendPlan(SendOutcome.NO_OP, null, false);
        }
        if (token == null || token.trim().isEmpty()) {
            expired = true;
            return new SendPlan(SendOutcome.EXPIRED, null, false);
        }
        boolean appended = false;
        if (failedMessage == null) {
            appendLine(PREFIX_YOU + userMessage);
            appended = true;
        }
        failedMessage = userMessage;
        lastError = null;
        loading = true;
        return new SendPlan(SendOutcome.SEND, userMessage, appended);
    }

    void onSuccess(String reply) {
        loading = false;
        failedMessage = null;
        lastError = null;
        appendLine(PREFIX_PAWLY + reply);
    }

    void onError(int code, String message) {
        loading = false;
        if (code == 401) {
            clear();
            expired = true;
        } else {
            lastError = (message == null || message.trim().isEmpty())
                    ? "Pawly is unavailable. Please try again."
                    : message.trim();
        }
    }

    void appendLine(String line) {
        transcript.add(line);
        while (transcript.size() > MAX_TRANSCRIPT) {
            transcript.remove(0);
        }
    }

    List<Map<String, String>> buildHistory() {
        ArrayList<Map<String, String>> history = new ArrayList<>();
        for (int i = 1; i < transcript.size(); i++) {
            String previous = transcript.get(i - 1);
            String current = transcript.get(i);
            if (previous.startsWith(PREFIX_YOU) && current.startsWith(PREFIX_PAWLY)) {
                Map<String, String> turn = new HashMap<>();
                turn.put("message", previous.substring(PREFIX_YOU.length()));
                int end = Math.min(current.length(), PREFIX_PAWLY.length() + MAX_REPLY_HISTORY_CHARS);
                turn.put("reply", current.substring(PREFIX_PAWLY.length(), end));
                history.add(turn);
            }
        }
        int start = Math.max(0, history.size() - MAX_HISTORY_TURNS);
        return new ArrayList<>(history.subList(start, history.size()));
    }

    static String parseError(int code, String rawBody) {
        if (code == 401) {
            return "Please sign in again.";
        }
        String fallback = code == 429
                ? "Too many requests. Try again in a moment."
                : "Pawly is unavailable. Please try again.";
        if (rawBody == null || rawBody.trim().isEmpty()) {
            return fallback;
        }
        try {
            JsonElement root = JsonParser.parseString(rawBody);
            if (!root.isJsonObject()) {
                return fallback;
            }
            JsonObject obj = root.getAsJsonObject();
            if (!obj.has("error") || obj.get("error").isJsonNull()) {
                return fallback;
            }
            JsonElement errorEl = obj.get("error");
            if (errorEl.isJsonPrimitive()) {
                String msg = errorEl.getAsString().trim();
                return msg.isEmpty() ? fallback : msg;
            }
            if (errorEl.isJsonObject()) {
                JsonObject nested = errorEl.getAsJsonObject();
                if (nested.has("message") && nested.get("message").isJsonPrimitive()) {
                    String msg = nested.get("message").getAsString().trim();
                    return msg.isEmpty() ? fallback : msg;
                }
            }
            return fallback;
        } catch (RuntimeException ignored) {
            return fallback;
        }
    }
}

