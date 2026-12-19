package com.example.nt118_group6_24520696_24521137.data.remote.dto.Pet;

import java.util.List;

public class AllergiesRequest {
    public List<String> allergies;

    public AllergiesRequest(List<String> values) {
        allergies = values;
    }
}