package com.example.nt118_group6_24520696_24521137.data.local;

import android.content.Context;
import android.content.ContextWrapper;
import android.content.SharedPreferences;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.example.nt118_group6_24520696_24521137.data.remote.dto.Authen.SendOtpResponse;
import com.google.gson.Gson;
import com.google.gson.JsonObject;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.time.Instant;

import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class OtpSessionStoreTest {
    private Context isolatedContext;
    private OtpSessionStore store;
    private final String email = "otp-regression@example.invalid";

    @Before public void setUp() {
        isolatedContext = new ContextWrapper(InstrumentationRegistry.getInstrumentation().getTargetContext()) {
            @Override public Context getApplicationContext() { return this; }
            @Override public SharedPreferences getSharedPreferences(String name, int mode) {
                return super.getSharedPreferences("regression_" + name, mode);
            }
        };
        store = new OtpSessionStore(isolatedContext);
        isolatedContext.getSharedPreferences("pettie_otp", Context.MODE_PRIVATE).edit().clear().commit();
    }

    @After public void tearDown() {
        isolatedContext.getSharedPreferences("pettie_otp", Context.MODE_PRIVATE).edit().clear().commit();
    }

    private SendOtpResponse issued(long issuedAt, long ttlMillis) {
        JsonObject data = new JsonObject();
        data.addProperty("email", email);
        data.addProperty("issued_at", Instant.ofEpochMilli(issuedAt).toString());
        data.addProperty("expires_at", Instant.ofEpochMilli(issuedAt + ttlMillis).toString());
        data.addProperty("resend_after", 60);
        return new Gson().fromJson(data, SendOtpResponse.class);
    }

    @Test public void reopeningKeepsOriginalExpiryAndSeparateCooldown() {
        long issuedAt = System.currentTimeMillis() - 61000;
        assertTrue(store.save(issued(issuedAt, 120000)));
        OtpSessionStore reopened = new OtpSessionStore(isolatedContext);
        assertEquals(issuedAt + 120000, reopened.getExpiresAt(email));
        assertEquals(issuedAt + 60000, reopened.getResendAt(email));
        assertTrue(reopened.getResendAt(email) < System.currentTimeMillis());
        assertTrue(reopened.getExpiresAt(email) > System.currentTimeMillis());
        assertEquals(0, reopened.getExpiresAt("other@example.invalid"));
    }

    @Test public void expiredDeadlineIsNeverRenewedAndInvalidResponseKeepsExistingState() {
        long issuedAt = System.currentTimeMillis() - 121000;
        assertTrue(store.save(issued(issuedAt, 120000)));
        assertFalse(store.save(issued(System.currentTimeMillis(), 300000)));
        assertFalse(store.save(null));
        assertEquals(issuedAt + 120000, new OtpSessionStore(isolatedContext).getExpiresAt(email));
        assertTrue(store.getExpiresAt(email) < System.currentTimeMillis());
    }

    @Test public void successfulResendReplacesDeadlineAndVerificationClearsIt() {
        long issuedAt = System.currentTimeMillis() - 61000;
        assertTrue(store.save(issued(issuedAt, 120000)));
        long resentAt = System.currentTimeMillis();
        assertTrue(store.save(issued(resentAt, 120000)));
        assertEquals(resentAt + 120000, store.getExpiresAt(email));
        store.clear(email);
        assertEquals(0, store.getExpiresAt(email));
        assertEquals(0, store.getResendAt(email));
    }
}
