package com.example.nt118_group6_24520696_24521137.data.repository;

import android.content.Context;

import com.example.nt118_group6_24520696_24521137.data.ImageUtils;
import com.example.nt118_group6_24520696_24521137.data.local.SessionManager;
import com.example.nt118_group6_24520696_24521137.data.remote.api.PetApi;
import com.example.nt118_group6_24520696_24521137.data.remote.api.RetrofitClient;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.Pet.AllergiesRequest;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.Pet.AllergyDto;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.ApiResponse;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.Pet.PetDto;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.Pet.SpeciesDto;
import com.google.gson.Gson;

import java.io.File;
import java.util.List;

import okhttp3.MediaType;
import okhttp3.RequestBody;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class PetRepository {

 public interface C<T> {
  void r(Resource<T> x);
 }

 private final PetApi api;
 private final SessionManager s;
 private final Gson gson = new Gson();

 public PetRepository(Context c) {
  api = RetrofitClient.getInstance().create(PetApi.class);
  s = new SessionManager(c);
 }

 private String t() {
  return "Bearer " + s.getToken();
 }

 private RequestBody b(String v) {
  return RequestBody.create(MediaType.parse("text/plain"), v == null ? "" : v);
 }

 private String error(Response<?> r, String fallback) {
  try {
   if (r.errorBody() != null) {
    ApiResponse<?> e = gson.fromJson(r.errorBody().charStream(), ApiResponse.class);
    if (e != null && e.getError() != null && e.getError().getMessage() != null) {
     return e.getError().getMessage();
    }
   }
  } catch (Exception ignored) {
  }
  return fallback + " (HTTP " + r.code() + ")";
 }

 public void list(C<List<PetDto>> c) {
  api.pets(t()).enqueue(new Callback<ApiResponse<List<PetDto>>>() {
   @Override
   public void onResponse(Call<ApiResponse<List<PetDto>>> q, Response<ApiResponse<List<PetDto>>> r) {
    if (r.isSuccessful() && r.body() != null && r.body().isSuccess()) {
     c.r(Resource.success(r.body().getData(), r.body().getMessage()));
    } else {
     c.r(Resource.error("Unable to load pets", "HTTP_ERROR"));
    }
   }

   @Override
   public void onFailure(Call<ApiResponse<List<PetDto>>> q, Throwable e) {
    c.r(Resource.error("Cannot connect to server", "NETWORK_ERROR"));
   }
  });
 }

 public void get(String id, C<PetDto> c) {
  api.get(t(), id).enqueue(new Callback<ApiResponse<PetDto>>() {
   @Override
   public void onResponse(Call<ApiResponse<PetDto>> q, Response<ApiResponse<PetDto>> r) {
    if (r.isSuccessful() && r.body() != null && r.body().isSuccess()) {
     c.r(Resource.success(r.body().getData(), r.body().getMessage()));
    } else {
     c.r(Resource.error("Unable to load pet", "HTTP_ERROR"));
    }
   }

   @Override
   public void onFailure(Call<ApiResponse<PetDto>> q, Throwable e) {
    c.r(Resource.error("Cannot connect to server", "NETWORK_ERROR"));
   }
  });
 }

 public void allergies(String id, C<List<AllergyDto>> c) {
  api.allergies(t(), id).enqueue(new Callback<ApiResponse<List<AllergyDto>>>() {
   @Override
   public void onResponse(Call<ApiResponse<List<AllergyDto>>> q, Response<ApiResponse<List<AllergyDto>>> r) {
    if (r.isSuccessful() && r.body() != null && r.body().isSuccess()) {
     c.r(Resource.success(r.body().getData(), r.body().getMessage()));
    } else {
     c.r(Resource.error(error(r, "Unable to load allergies"), "HTTP_ERROR"));
    }
   }

   @Override
   public void onFailure(Call<ApiResponse<List<AllergyDto>>> q, Throwable e) {
    c.r(Resource.error(e.getMessage() == null ? "Cannot connect to server" : e.getMessage(), "NETWORK_ERROR"));
   }
  });
 }

 public void replaceAllergies(String id, List<String> values, C<List<AllergyDto>> c) {
  api.replaceAllergies(t(), id, new AllergiesRequest(values)).enqueue(new Callback<ApiResponse<List<AllergyDto>>>() {
   @Override
   public void onResponse(Call<ApiResponse<List<AllergyDto>>> q, Response<ApiResponse<List<AllergyDto>>> r) {
    if (r.isSuccessful() && r.body() != null && r.body().isSuccess()) {
     c.r(Resource.success(r.body().getData(), r.body().getMessage()));
    } else {
     c.r(Resource.error(error(r, "Unable to save allergies"), "HTTP_ERROR"));
    }
   }

   @Override
   public void onFailure(Call<ApiResponse<List<AllergyDto>>> q, Throwable e) {
    c.r(Resource.error(e.getMessage() == null ? "Cannot connect to server" : e.getMessage(), "NETWORK_ERROR"));
   }
  });
 }

 public void species(C<List<SpeciesDto>> c) {
  api.species(t()).enqueue(new Callback<ApiResponse<List<SpeciesDto>>>() {
   @Override
   public void onResponse(Call<ApiResponse<List<SpeciesDto>>> q, Response<ApiResponse<List<SpeciesDto>>> r) {
    if (r.isSuccessful() && r.body() != null && r.body().isSuccess()) {
     c.r(Resource.success(r.body().getData(), r.body().getMessage()));
    } else {
     c.r(Resource.error("Unable to load species", "HTTP_ERROR"));
    }
   }

   @Override
   public void onFailure(Call<ApiResponse<List<SpeciesDto>>> q, Throwable e) {
    c.r(Resource.error("Cannot connect to server", "NETWORK_ERROR"));
   }
  });
 }

 public void delete(String id, C<Object> c) {
  api.delete(t(), id).enqueue(new Callback<ApiResponse<Object>>() {
   @Override
   public void onResponse(Call<ApiResponse<Object>> q, Response<ApiResponse<Object>> r) {
    if (r.isSuccessful() && r.body() != null && r.body().isSuccess()) {
     c.r(Resource.success(r.body().getData(), r.body().getMessage()));
    } else {
     c.r(Resource.error(error(r, "Unable to delete pet"), "HTTP_ERROR"));
    }
   }

   @Override
   public void onFailure(Call<ApiResponse<Object>> q, Throwable e) {
    c.r(Resource.error(e.getMessage() == null ? "Cannot connect to server" : e.getMessage(), "NETWORK_ERROR"));
   }
  });
 }

 // UPDATE PET

 public void update(String id, int species, String name, String breed, String gender,
                    String dob, String weight, String visit, C<PetDto> c) {
  update(id, species, name, breed, gender, dob, weight, visit, null, c);
 }

 public void update(String id, int species, String name, String breed, String gender,
                    String dob, String weight, String visit, File avatar, C<PetDto> c) {
  update(id, species, name, breed, gender, dob, weight, visit, avatar, null, c);
 }

 public void update(String id, int species, String name, String breed, String gender,
                    String dob, String weight, String visit, File avatar, List<String> allergies, C<PetDto> c) {
  api.update(t(), id, b(String.valueOf(species)), b(name), b(breed), b(gender),
                  b(dob), b(weight), b(visit), allergies == null ? null : b(gson.toJson(allergies)), ImageUtils.avatarPart(avatar))
          .enqueue(new Callback<ApiResponse<PetDto>>() {
           @Override
           public void onResponse(Call<ApiResponse<PetDto>> q, Response<ApiResponse<PetDto>> r) {
            if (r.isSuccessful() && r.body() != null && r.body().isSuccess()) {
             c.r(Resource.success(r.body().getData(), r.body().getMessage()));
            } else {
             c.r(Resource.error(error(r, "Pet update failed"), "HTTP_ERROR"));
            }
           }

           @Override
           public void onFailure(Call<ApiResponse<PetDto>> q, Throwable e) {
            c.r(Resource.error(e.getMessage() == null ? "Cannot connect to server" : e.getMessage(), "NETWORK_ERROR"));
           }
          });
 }

 // CREATE PET
 public void create(int id, String n, String breed, String gender, String dob,
                    String weight, String visit, C<PetDto> c) {
  create(id, n, breed, gender, dob, weight, visit, null, c);
 }

 public void create(int id, String n, String breed, String gender, String dob,
                    String weight, String visit, File avatar, C<PetDto> c) {
  api.create(t(), b(String.valueOf(id)), b(n), b(breed), b(gender),
                  b(dob), b(weight), b(visit), ImageUtils.avatarPart(avatar))
          .enqueue(new Callback<ApiResponse<PetDto>>() {
           @Override
           public void onResponse(Call<ApiResponse<PetDto>> q, Response<ApiResponse<PetDto>> r) {
            if (r.isSuccessful() && r.body() != null && r.body().isSuccess()) {
             c.r(Resource.success(r.body().getData(), r.body().getMessage()));
            } else {
             c.r(Resource.error(error(r, "Pet data is invalid"), "HTTP_ERROR"));
            }
           }

           @Override
           public void onFailure(Call<ApiResponse<PetDto>> q, Throwable e) {
            c.r(Resource.error("Cannot connect to server", "NETWORK_ERROR"));
           }
          });
 }
}