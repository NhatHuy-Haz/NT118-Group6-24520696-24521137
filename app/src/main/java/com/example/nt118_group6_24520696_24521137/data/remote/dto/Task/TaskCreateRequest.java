package com.example.nt118_group6_24520696_24521137.data.remote.dto.Task;

import java.util.List;

public class TaskCreateRequest {
 public String title;
 public String notes;
 public String start_date;
 public String task_time;
 public String repeat_type;
 public String repeat_until;
 public List<String> pet_ids;

 public TaskCreateRequest(
         String title,
         String notes,
         String date,
         String time,
         String repeat,
         String until,
         List<String> pets
 ) {
  this.title = title;
  this.notes = notes;
  start_date = date;
  task_time = time;
  repeat_type = repeat;
  repeat_until = until;
  pet_ids = pets;
 }
}