package com.example.nt118_group6_24520696_24521137;

import org.junit.Test;

import static org.junit.Assert.*;

/**
 * Example local unit test, which will execute on the development machine (host).
 *
 * @see <a href="http://d.android.com/tools/testing">Testing documentation</a>
 */
public class ExampleUnitTest {
    @Test
    public void addition_isCorrect() {
        assertEquals(4, 2 + 2);
    }

    @Test
    public void testRegisterRequestGsonSerialization() {
        com.google.gson.Gson gson = new com.google.gson.Gson();
        com.example.nt118_group6_24520696_24521137.data.remote.dto.Authen.RegisterRequest request =
                new com.example.nt118_group6_24520696_24521137.data.remote.dto.Authen.RegisterRequest("Name", "test@test.com", "pass1234", "MALE", "2000-01-01");
        gson.toJson(request);
    }
}