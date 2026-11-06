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

public class health_medication extends Fragment {

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_health_medication, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        // 1. Nút Back quay lại
        View btnBack = view.findViewById(R.id.btn_back);
        if (btnBack != null) {
            btnBack.setOnClickListener(v -> Navigation.findNavController(view).navigateUp());
        }

        // 2. Chuyển tab quay lại Test (health_test)
        TextView btnTabDiagnosis = view.findViewById(R.id.btn_tab_diagnosis);
        if (btnTabDiagnosis != null) {
            btnTabDiagnosis.setOnClickListener(v ->
                    Navigation.findNavController(view).navigate(R.id.action_health_medication_to_health_test)
            );
        }

        // 3. Bắt sự kiện click tách biệt cho nút Preview và Download
        View btnPreviewPdf = view.findViewById(R.id.btn_preview_medication_pdf);
        View btnDownloadPdf = view.findViewById(R.id.btn_download_medication_pdf);

        if (btnPreviewPdf != null) {
            btnPreviewPdf.setOnClickListener(v ->
                    previewFile("https://example.com/files/Medication.pdf", "application/pdf")
            );
        }

        if (btnDownloadPdf != null) {
            btnDownloadPdf.setOnClickListener(v ->
                    downloadFile(requireContext(), "https://example.com/files/Medication.pdf", "Medication.pdf")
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