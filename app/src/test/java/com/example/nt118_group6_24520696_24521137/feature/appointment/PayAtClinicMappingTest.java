package com.example.nt118_group6_24520696_24521137.feature.appointment;

import com.example.nt118_group6_24520696_24521137.data.remote.dto.AppointmentDto;
import com.google.gson.Gson;

import org.junit.Test;

import java.util.Collections;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class PayAtClinicMappingTest {
    private final Gson gson = new Gson();

    @Test
    public void payAtClinicDtoMapsUnpaidAndCompletedPaid() {
        long futureMs = System.currentTimeMillis() + 86_400_000L;
        String unpaidJson = "{"
                + "\"id\":\"appt-1\","
                + "\"booking_code\":\"#PT-1001\","
                + "\"status\":\"CONFIRMED\","
                + "\"payment_method\":\"Pay at Clinic\","
                + "\"payment_status\":\"UNPAID\","
                + "\"transaction_id\":null,"
                + "\"starts_at_ms\":" + futureMs
                + "}";
        AppointmentDto unpaid = gson.fromJson(unpaidJson, AppointmentDto.class);
        assertEquals("CONFIRMED", unpaid.getStatus());
        assertEquals("Pay at Clinic", unpaid.getPaymentMethod());
        assertEquals("UNPAID", unpaid.getPaymentStatus());
        assertNull(unpaid.getTransactionId());

        List<AppointmentDto> upcoming = AppointmentTimeline.forTab(
                Collections.singletonList(unpaid), System.currentTimeMillis(), false);
        assertEquals(1, upcoming.size());

        String completedJson = "{"
                + "\"id\":\"appt-1\","
                + "\"booking_code\":\"#PT-1001\","
                + "\"status\":\"COMPLETED\","
                + "\"payment_method\":\"Pay at Clinic\","
                + "\"payment_status\":\"PAID\","
                + "\"transaction_id\":null,"
                + "\"starts_at_ms\":" + futureMs
                + "}";
        AppointmentDto completed = gson.fromJson(completedJson, AppointmentDto.class);
        assertEquals("COMPLETED", completed.getStatus());
        assertEquals("Pay at Clinic", completed.getPaymentMethod());
        assertEquals("PAID", completed.getPaymentStatus());
        assertNull(completed.getTransactionId());

        long now = System.currentTimeMillis();
        assertTrue(AppointmentTimeline.forTab(Collections.singletonList(completed), now, false).isEmpty());
        List<AppointmentDto> history = AppointmentTimeline.forTab(
                Collections.singletonList(completed), now, true);
        assertEquals(1, history.size());
        assertEquals("PAID", history.get(0).getPaymentStatus());
    }
}

