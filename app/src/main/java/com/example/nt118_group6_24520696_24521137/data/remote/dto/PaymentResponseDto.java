package com.example.nt118_group6_24520696_24521137.data.remote.dto;

import com.google.gson.annotations.SerializedName;

public class PaymentResponseDto {

    @SerializedName("paymentMethod")
    public String paymentMethod;

    @SerializedName("paymentUrl")
    public String paymentUrl;

    @SerializedName("payUrl")
    public String payUrl;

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

    public String getPaymentUrl() {
        if (paymentUrl != null && !paymentUrl.trim().isEmpty()) {
            return paymentUrl;
        }
        if (payUrl != null && !payUrl.trim().isEmpty()) {
            return payUrl;
        }
        if (orderUrl != null && !orderUrl.trim().isEmpty()) {
            return orderUrl;
        }
        return "";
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
