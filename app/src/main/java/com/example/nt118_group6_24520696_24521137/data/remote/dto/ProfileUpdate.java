package com.example.nt118_group6_24520696_24521137.data.remote.dto;

public class ProfileUpdate {
 public String fullName;
 public String phone;
 public String gender;
 public String dateOfBirth;

 public ProfileUpdate(String n, String p, String g, String d) {
  fullName = n;
  phone = p;
  gender = g;
  dateOfBirth = d;
 }
}