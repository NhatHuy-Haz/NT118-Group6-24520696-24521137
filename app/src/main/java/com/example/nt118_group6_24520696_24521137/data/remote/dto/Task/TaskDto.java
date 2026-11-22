package com.example.nt118_group6_24520696_24521137.data.remote.dto;

import com.google.gson.annotations.SerializedName;
import java.util.List;
import java.util.StringJoiner;

public class TaskDto {
    public String id, title, notes, start_date, task_time, repeat_type, repeat_until, occurrence_date;
    public boolean completed;
    public List<PetDto> pets;
    public String getPetName() { return pets != null && !pets.isEmpty() ? pets.get(0).name : ""; }
    public String getPetNames() {
        if (pets == null || pets.isEmpty()) return "";
        StringJoiner names = new StringJoiner(", " );
        for (PetDto pet : pets) if (pet != null && pet.name != null && !pet.name.isEmpty()) names.add(pet.name);
        return names.toString();
    }
}
