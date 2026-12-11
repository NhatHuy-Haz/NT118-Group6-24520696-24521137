package com.example.nt118_group6_24520696_24521137.feature.payment;

import com.example.nt118_group6_24520696_24521137.MainActivity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

/**
 * Điểm đích của deep link pettie://payment-result?... do backend redirect về sau
 * khi Stripe Checkout hoàn tất. Activity này chuyển kết quả sang MainActivity rồi kết thúc.
 */
public class PaymentResultActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        forward(getIntent());
        finish();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        forward(intent);
        finish();
    }

    private void forward(Intent source) {
        Uri data = source == null ? null : source.getData();
        String status = data == null ? null : data.getQueryParameter("status");
        String appointmentId = data == null ? null : data.getQueryParameter("appointmentId");
        String method = data == null ? null : data.getQueryParameter("method");

        Intent main = new Intent(this, MainActivity.class);
        main.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        main.putExtra("payment_result_status", status == null ? "success" : status);
        main.putExtra("payment_result_appointment_id", appointmentId);
        main.putExtra("payment_result_method", method);
        startActivity(main);

        if (status != null && !"success".equalsIgnoreCase(status)) {
            Toast.makeText(this, "Payment was cancelled or not completed", Toast.LENGTH_LONG).show();
        }
    }
}
