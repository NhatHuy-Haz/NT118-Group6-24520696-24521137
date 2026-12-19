package com.example.nt118_group6_24520696_24521137.feature.home;

import org.junit.Test;

import java.util.List;
import java.util.Map;

import static org.junit.Assert.*;

public class ChatSessionStateTest {

    @Test
    public void retryResendsFailedMessageWithoutDuplicatingOutgoing() {
        ChatSessionState state = new ChatSessionState();
        state.syncOwner("user-1");

        ChatSessionState.SendPlan first = state.prepareSend("What is Heheh allergy?", false, "jwt-1");
        assertEquals(ChatSessionState.SendOutcome.SEND, first.outcome);
        assertTrue(first.appendedNewOutgoing);
        assertTrue(state.loading);
        assertEquals(1, state.transcript.size());

        state.onError(503, "Pawly is temporarily unavailable. Please try again in a moment.");
        assertFalse(state.loading);
        assertEquals("What is Heheh allergy?", state.failedMessage);
        assertEquals("Pawly is temporarily unavailable. Please try again in a moment.", state.lastError);
        assertEquals(1, state.transcript.size());

        ChatSessionState.SendPlan retry = state.prepareSend("", true, "jwt-1");
        assertEquals(ChatSessionState.SendOutcome.SEND, retry.outcome);
        assertFalse(retry.appendedNewOutgoing);
        assertEquals("What is Heheh allergy?", retry.message);
        assertTrue(state.loading);
        assertNull(state.lastError);
        assertEquals(1, state.transcript.size());

        state.onSuccess("No allergies recorded in the app for Heheh.");
        assertFalse(state.loading);
        assertNull(state.failedMessage);
        assertNull(state.lastError);
        assertEquals(2, state.transcript.size());
        assertEquals("You ? What is Heheh allergy?", state.transcript.get(0));
        assertEquals("Pawly ? No allergies recorded in the app for Heheh.", state.transcript.get(1));
    }

    @Test
    public void newDraftAfterErrorReplacesFailedMessage() {
        ChatSessionState state = new ChatSessionState();
        state.syncOwner("user-1");

        state.prepareSend("First question", false, "jwt-1");
        state.onError(429, "Too many requests");

        ChatSessionState.SendPlan next = state.prepareSend("Second question", false, "jwt-1");
        assertEquals(ChatSessionState.SendOutcome.SEND, next.outcome);
        assertTrue(next.appendedNewOutgoing);
        assertEquals("Second question", next.message);
        assertEquals(2, state.transcript.size());
    }

    @Test
    public void longTranscriptCapsAtFortyAndHistoryCapsAtThreePairs() {
        ChatSessionState state = new ChatSessionState();
        state.syncOwner("user-1");

        for (int i = 1; i <= 25; i++) {
            state.prepareSend("Q" + i, false, "jwt-1");
            state.onSuccess("A" + i);
        }
        assertEquals(ChatSessionState.MAX_TRANSCRIPT, state.transcript.size());
        assertEquals("You ? Q6", state.transcript.get(0));
        assertEquals("Pawly ? A25", state.transcript.get(39));

        List<Map<String, String>> history = state.buildHistory();
        assertEquals(3, history.size());
        assertEquals("Q23", history.get(0).get("message"));
        assertEquals("A25", history.get(2).get("reply"));
    }

    @Test
    public void sessionExpiryClearsTranscriptAndBlocksSends() {
        ChatSessionState state = new ChatSessionState();
        state.syncOwner("user-1");
        state.prepareSend("Hello", false, "jwt-1");
        state.onError(401, "Please sign in again.");

        assertTrue(state.expired);
        assertFalse(state.loading);
        assertTrue(state.transcript.isEmpty());
        assertNull(state.failedMessage);

        ChatSessionState.SendPlan blocked = state.prepareSend("Retry", false, "jwt-1");
        assertEquals(ChatSessionState.SendOutcome.NO_OP, blocked.outcome);
    }

    @Test
    public void accountSwitchClearsHistoryAndRotatesSession() {
        ChatSessionState state = new ChatSessionState();
        state.syncOwner("user-1");
        String firstSession = state.session;
        state.prepareSend("Private pet question", false, "jwt-1");
        state.onSuccess("Private reply");
        assertEquals(2, state.transcript.size());

        boolean sameOwner = state.syncOwner("user-2");
        assertFalse(sameOwner);
        assertTrue(state.transcript.isEmpty());
        assertNull(state.failedMessage);
        assertNull(state.lastError);
        assertFalse(state.expired);
        assertNotEquals(firstSession, state.session);
    }

    @Test
    public void parseErrorHandlesFlatAndNestedPayloads() {
        assertEquals("Please sign in again.", ChatSessionState.parseError(401, "{\"error\":\"ignored\"}"));
        assertEquals("Chat provider is not configured.",
                ChatSessionState.parseError(503, "{\"error\":\"Chat provider is not configured.\"}"));
        assertEquals("Token is invalid or has expired",
                ChatSessionState.parseError(403, "{\"success\":false,\"error\":{\"code\":\"TOKEN_INVALID\",\"message\":\"Token is invalid or has expired\"}}"));
        assertEquals("Too many requests. Try again in a moment.",
                ChatSessionState.parseError(429, "not-json"));
        assertEquals("Pawly is unavailable. Please try again.",
                ChatSessionState.parseError(500, "{\"error\":\"\"}"));
    }
}

