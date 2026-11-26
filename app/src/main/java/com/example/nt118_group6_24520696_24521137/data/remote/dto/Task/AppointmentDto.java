<<<<<<< HEAD:app/src/main/java/com/example/nt118_group6_24520696_24521137/data/remote/dto/AppointmentDto.java
package com.example.nt118_group6_24520696_24521137.data.remote.dto;

import com.google.gson.annotations.SerializedName;
import java.io.Serializable;
=======
package com.example.nt118_group6_24520696_24521137.data.remote.dto.Task;
>>>>>>> 3ede55d53cf14f84dc5dad9cebeaad76e4820da7:app/src/main/java/com/example/nt118_group6_24520696_24521137/data/remote/dto/Task/AppointmentDto.java

public class AppointmentDto implements Serializable {
    public String id;

    @SerializedName("booking_code")
    public String booking_code;
    @SerializedName("bookingCode")
    public String bookingCode;

    @SerializedName("user_id")
    public String user_id;
    @SerializedName("userId")
    public String userId;

    @SerializedName("customer_name")
    public String customer_name;
    @SerializedName("customerName")
    public String customerName;

    @SerializedName("customer_email")
    public String customer_email;
    @SerializedName("customerEmail")
    public String customerEmail;

    @SerializedName("pet_id")
    public String pet_id;
    @SerializedName("petId")
    public String petId;

    @SerializedName("pet_name")
    public String pet_name;
    @SerializedName("petName")
    public String petName;

    @SerializedName("pet_avatar_url")
    public String pet_avatar_url;
    @SerializedName("petAvatarUrl")
    public String petAvatarUrl;

    @SerializedName("pet_breed")
    public String pet_breed;
    @SerializedName("petBreed")
    public String petBreed;

    @SerializedName("pet_health_id")
    public String pet_health_id;
    @SerializedName("petHealthId")
    public String petHealthId;

    @SerializedName("clinic_id")
    public String clinic_id;
    @SerializedName("clinicId")
    public String clinicId;

    @SerializedName("clinic_name")
    public String clinic_name;
    @SerializedName("clinicName")
    public String clinicName;

    @SerializedName("clinic_address")
    public String clinic_address;
    @SerializedName("clinicAddress")
    public String clinicAddress;

    @SerializedName("clinic_avatar_url")
    public String clinic_avatar_url;
    @SerializedName("clinicAvatarUrl")
    public String clinicAvatarUrl;

    @SerializedName("clinic_phone_number")
    public String clinic_phone_number;
    @SerializedName("clinicPhoneNumber")
    public String clinicPhoneNumber;

    @SerializedName("service_id")
    public String service_id;
    @SerializedName("serviceId")
    public String serviceId;

    @SerializedName("service_name")
    public String service_name;
    @SerializedName("serviceName")
    public String serviceName;

    @SerializedName("service_duration_minutes")
    public Integer service_duration_minutes;
    @SerializedName("serviceDurationMinutes")
    public Integer serviceDurationMinutes;

    @SerializedName("appointment_date")
    public String appointment_date;
    @SerializedName("appointmentDate")
    public String appointmentDate;

    @SerializedName("appointment_time")
    public String appointment_time;
    @SerializedName("appointmentTime")
    public String appointmentTime;

    public String status;

    @SerializedName("total_price")
    public Double total_price;
    @SerializedName("totalPrice")
    public Double totalPrice;

    @SerializedName("payment_method")
    public String payment_method;
    @SerializedName("paymentMethod")
    public String paymentMethod;

    @SerializedName("payment_status")
    public String payment_status;
    @SerializedName("paymentStatus")
    public String paymentStatus;

    @SerializedName("transaction_id")
    public String transaction_id;
    @SerializedName("transactionId")
    public String transactionId;

    @SerializedName("refund_amount")
    public Double refund_amount;
    @SerializedName("refundAmount")
    public Double refundAmount;

    @SerializedName("refund_method")
    public String refund_method;
    @SerializedName("refundMethod")
    public String refundMethod;

    @SerializedName("refund_message")
    public String refund_message;
    @SerializedName("refundMessage")
    public String refundMessage;

    @SerializedName("policy_message")
    public String policy_message;
    @SerializedName("policyMessage")
    public String policyMessage;

    @SerializedName("cancel_reason")
    public String cancel_reason;
    @SerializedName("cancelReason")
    public String cancelReason;

    @SerializedName("is_reviewed")
    public Boolean is_reviewed;
    @SerializedName("isReviewed")
    public Boolean isReviewed;

    @SerializedName("created_at")
    public String created_at;
    @SerializedName("createdAt")
    public String createdAt;

    @SerializedName("updated_at")
    public String updated_at;
    @SerializedName("updatedAt")
    public String updatedAt;

    // Backward-compatible fields
    public String title;
    public String notes;

    public String getId() {
        return id;
    }

    public String getBookingCode() {
        return bookingCode != null ? bookingCode : booking_code;
    }

    public String getCustomerName() {
        return customerName != null ? customerName : (customer_name != null ? customer_name : "");
    }

    public String getCustomerEmail() {
        return customerEmail != null ? customerEmail : (customer_email != null ? customer_email : "");
    }

    public String getPetId() {
        return petId != null ? petId : pet_id;
    }

    public String getPetName() {
        return petName != null ? petName : pet_name;
    }

    public String getPetAvatarUrl() {
        return petAvatarUrl != null ? petAvatarUrl : pet_avatar_url;
    }

    public String getClinicId() {
        return clinicId != null ? clinicId : clinic_id;
    }

    public String getClinicName() {
        return clinicName != null ? clinicName : clinic_name;
    }

    public String getClinicAddress() {
        return clinicAddress != null ? clinicAddress : clinic_address;
    }

    public String getClinicAvatarUrl() {
        return clinicAvatarUrl != null ? clinicAvatarUrl : clinic_avatar_url;
    }

    public String getServiceId() {
        return serviceId != null ? serviceId : service_id;
    }

    public String getServiceName() {
        if (serviceName != null) return serviceName;
        if (service_name != null) return service_name;
        return title;
    }

    public String getAppointmentDate() {
        return appointmentDate != null ? appointmentDate : appointment_date;
    }

    public String getAppointmentTime() {
        return appointmentTime != null ? appointmentTime : appointment_time;
    }

    public String getStatus() {
        return status;
    }

    public double getTotalPrice() {
        if (totalPrice != null) return totalPrice;
        if (total_price != null) return total_price;
        return 0.0;
    }

    public String getTransactionId() {
        return transactionId != null ? transactionId : transaction_id;
    }

    public String getPaymentMethod() {
        return paymentMethod != null ? paymentMethod : (payment_method != null ? payment_method : "MoMo Wallet");
    }

    public String getPaymentStatus() {
        return paymentStatus != null ? paymentStatus : (payment_status != null ? payment_status : "PAID");
    }

    public double getRefundAmount() {
        if (refundAmount != null) return refundAmount;
        if (refund_amount != null) return refund_amount;
        return 0.0;
    }

    public String getRefundMethod() {
        return refundMethod != null ? refundMethod : (refund_method != null ? refund_method : getPaymentMethod());
    }

    public String getRefundMessage() {
        return refundMessage != null ? refundMessage : refund_message;
    }

    public String getPolicyMessage() {
        return policyMessage != null ? policyMessage : policy_message;
    }

    public String getCancelReason() {
        return cancelReason != null ? cancelReason : cancel_reason;
    }

    public boolean isReviewed() {
        return Boolean.TRUE.equals(isReviewed) || Boolean.TRUE.equals(is_reviewed);
    }
}
