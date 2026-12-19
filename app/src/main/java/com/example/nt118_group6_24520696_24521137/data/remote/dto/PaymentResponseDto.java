package com.example.nt118_group6_24520696_24521137.data.remote.dto;

import com.google.gson.annotations.SerializedName;

public class PaymentResponseDto {

    @SerializedName("paymentMethod")
    public String paymentMethod;

    @SerializedName("paymentUrl")
    public String paymentUrl;

    @SerializedName("checkoutUrl")
    public String checkoutUrl;

    @SerializedName("payUrl")
    public String payUrl;

    @SerializedName("sessionId")
    public String sessionId;

    @SerializedName("paymentStatus")
    public String paymentStatus;

    @SerializedName("appointment")
    public AppointmentDto appointment;

    @SerializedName("qrCodeUrl")
    public String qrCodeUrl;

    @SerializedName("deeplink")
    public String deeplink;

    @SerializedName("orderUrl")
    public String orderUrl;

    @SerializedName("qrCode")
    public String qrCode;

    @SerializedName("zpTransToken")
    public String zpTransToken;

    @SerializedName("transactionId")
    public String transactionId;

    @SerializedName("appointmentId")
    public String appointmentId;

    @SerializedName("bookingCode")
    public String bookingCode;

    @SerializedName("amount")
    public Double amount;

    public String getCheckoutUrl() {
        if (checkoutUrl != null && !checkoutUrl.trim().isEmpty()) {
            return checkoutUrl.trim();
        }
        return getPaymentUrl();
    }

    public String getPaymentUrl() {
        if (paymentUrl != null && !paymentUrl.trim().isEmpty()) {
            return paymentUrl.trim();
        }
        if (checkoutUrl != null && !checkoutUrl.trim().isEmpty()) {
            return checkoutUrl.trim();
        }
        if (payUrl != null && !payUrl.trim().isEmpty()) {
            return payUrl.trim();
        }
        if (orderUrl != null && !orderUrl.trim().isEmpty()) {
            return orderUrl.trim();
        }
        return "";
    }

    public AppointmentDto getAppointment() {
        return appointment;
    }

    public String getAppointmentId() {
        return appointmentId;
    }

    public String getBookingCode() {
        return bookingCode;
    }

    public String getPaymentMethod() {
        return paymentMethod;
    }

    public String getTransactionId() {
        return transactionId;
    }

    public Double getAmount() {
        return amount != null ? amount : 0.0;
    }
}
