package com.example.nt118_group6_24520696_24521137;

import android.app.DownloadManager;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;

public class health_test extends Fragment {

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_health_test, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        // Nút Back
        View btnBack = view.findViewById(R.id.btn_back);
        if (btnBack != null) {
            btnBack.setOnClickListener(v -> Navigation.findNavController(view).navigateUp());
        }

        // Chuyển Tab
        TextView btnTabMedication = view.findViewById(R.id.btn_tab_medication);
        if (btnTabMedication != null) {
            btnTabMedication.setOnClickListener(v ->
                    Navigation.findNavController(view).navigate(R.id.action_health_test_to_health_medication)
            );
        }

        // BẮT SỰ KIỆN RIÊNG TỪNG NÚT BẤM (PREVIEW / DOWNLOAD)
        View btnPreviewPdf1 = view.findViewById(R.id.btn_preview_pdf_1);
        View btnDownloadPdf1 = view.findViewById(R.id.btn_download_pdf_1);

        if (btnPreviewPdf1 != null) {
            btnPreviewPdf1.setOnClickListener(v ->
                    previewFile("https://example.com/files/Milo_CBC_followup.pdf", "application/pdf")
            );
        }

        if (btnDownloadPdf1 != null) {
            btnDownloadPdf1.setOnClickListener(v ->
                    downloadFile(requireContext(), "https://example.com/files/Milo_CBC_followup.pdf", "Milo_CBC_followup.pdf")
            );
        }

        View btnPreviewImg2 = view.findViewById(R.id.btn_preview_img_2);
        View btnDownloadImg2 = view.findViewById(R.id.btn_download_img_2);

        if (btnPreviewImg2 != null) {
            btnPreviewImg2.setOnClickListener(v ->
                    previewFile("https://example.com/files/Abdominal_Xray_AP.jpg", "image/*")
            );
        }

        if (btnDownloadImg2 != null) {
            btnDownloadImg2.setOnClickListener(v ->
                    downloadFile(requireContext(), "https://example.com/files/Abdominal_Xray_AP.jpg", "Abdominal_Xray_AP.jpg")
            );
        }
    }

    private void previewFile(String fileUrl, String mimeType) {
        try {
            Intent intent = new Intent(Intent.ACTION_VIEW);
            intent.setDataAndType(Uri.parse(fileUrl), mimeType);
            intent.setFlags(Intent.FLAG_ACTIVITY_NO_HISTORY | Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(intent, "Open file with"));
        } catch (Exception e) {
            Toast.makeText(requireContext(), "No app found to open file", Toast.LENGTH_SHORT).show();
        }
    }

    private void downloadFile(Context context, String fileUrl, String fileName) {
        try {
            DownloadManager.Request request = new DownloadManager.Request(Uri.parse(fileUrl));
            request.setTitle("Downloading " + fileName);
            request.setDescription("Downloading file to device...");
            request.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
            request.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName);

            DownloadManager downloadManager = (DownloadManager) context.getSystemService(Context.DOWNLOAD_SERVICE);
            if (downloadManager != null) {
                downloadManager.enqueue(request);
                Toast.makeText(context, "Downloading " + fileName, Toast.LENGTH_SHORT).show();
            }
        } catch (Exception e) {
            Toast.makeText(context, "Download failed: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }
}