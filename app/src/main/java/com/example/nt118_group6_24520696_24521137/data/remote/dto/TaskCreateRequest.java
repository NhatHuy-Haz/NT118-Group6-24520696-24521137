package com.example.nt118_group6_24520696_24521137.data.remote.dto;
import java.util.List;
public class TaskCreateRequest {
 public String title, notes, start_date, task_time, repeat_type, repeat_until; public List<String> pet_ids;
 public TaskCreateRequest(String title,String notes,String date,String time,String repeat,String until,List<String> pets){this.title=title;this.notes=notes;start_date=date;task_time=time;repeat_type=repeat;repeat_until=until;pet_ids=pets;}
}
