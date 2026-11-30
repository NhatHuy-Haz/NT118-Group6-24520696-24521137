package com.example.nt118_group6_24520696_24521137.model.health;

import android.app.DownloadManager;
import android.content.ActivityNotFoundException;
import android.content.BroadcastReceiver;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.media.MediaScannerConnection;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.widget.Toast;

import androidx.core.content.FileProvider;

import com.example.nt118_group6_24520696_24521137.R;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.MultiFormatWriter;
import com.google.zxing.WriterException;
import com.google.zxing.common.BitMatrix;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;

/** File opening, downloading, QR generation and Gallery saving for Health screens. */
public final class HealthFileHelper {

    private static final int TIMEOUT_MS = 15000;

    private HealthFileHelper() {
    }

    public static String absoluteUrl(String fileUrl) {
        if (fileUrl == null || fileUrl.isEmpty()) return "";
        if (fileUrl.startsWith("http://") || fileUrl.startsWith("https://")) return fileUrl;
        if (fileUrl.startsWith("/")) return HealthConfig.FILE_BASE_URL + fileUrl;
        return HealthConfig.FILE_BASE_URL + "/" + fileUrl;
    }

    public static String mimeType(HealthModels.Attachment attachment) {
        if (attachment != null && !attachment.mimeType.isEmpty()) return attachment.mimeType;
        String name = attachment == null ? "" : attachment.fileName.toLowerCase(Locale.US);
        if (name.endsWith(".pdf")) return "application/pdf";
        if (name.endsWith(".jpg") || name.endsWith(".jpeg")) return "image/jpeg";
        if (name.endsWith(".png")) return "image/png";
        return "application/octet-stream";
    }

    public static boolean isImage(HealthModels.Attachment attachment) {
        String type = mimeType(attachment);
        if (type.startsWith("image/")) return true;
        String fileType = attachment == null ? "" : attachment.fileType.toLowerCase(Locale.US);
        return fileType.equals("jpg") || fileType.equals("jpeg") || fileType.equals("png");
    }

    /**
     * Downloads the attachment into cacheDir and opens it through FileProvider so external
     * PDF/image viewers receive a readable content:// URI with the correct MIME type.
     */
    public static void openFile(Context context, HealthModels.Attachment attachment) {
        final Context app = context.getApplicationContext();
        final String url = attachment == null ? "" : absoluteUrl(attachment.fileUrl);
        if (url.isEmpty()) {
            Toast.makeText(app, R.string.health_record_not_found, Toast.LENGTH_SHORT).show();
            return;
        }

        Toast.makeText(app, R.string.health_opening_file, Toast.LENGTH_SHORT).show();
        new Thread(() -> {
            try {
                File directory = new File(app.getCacheDir(), "health");
                if (!directory.exists() && !directory.mkdirs()) {
                    throw new IllegalStateException("Cannot create cache directory");
                }
                String originalName = attachment.fileName.isEmpty()
                        ? "attachment" : safeFileName(attachment.fileName);
                String prefix = attachment.attachmentId.isEmpty() ? "health" : attachment.attachmentId;
                File file = new File(directory, prefix + "_" + originalName);
                if (!file.exists() || file.length() == 0) {
                    downloadToFile(url, file);
                }

                Uri uri = FileProvider.getUriForFile(
                        app, app.getPackageName() + ".fileprovider", file);
                Intent intent = new Intent(Intent.ACTION_VIEW);
                intent.setDataAndType(uri, mimeType(attachment));
                intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
                        | Intent.FLAG_ACTIVITY_NEW_TASK);
                new Handler(Looper.getMainLooper()).post(() -> {
                    try {
                        app.startActivity(intent);
                    } catch (ActivityNotFoundException exception) {
                        Toast.makeText(app, R.string.health_no_viewer, Toast.LENGTH_SHORT).show();
                    }
                });
            } catch (Exception exception) {
                new Handler(Looper.getMainLooper()).post(() ->
                        Toast.makeText(app, R.string.health_open_failed, Toast.LENGTH_SHORT).show());
            }
        }).start();
    }

    public static void downloadFile(Context context, HealthModels.Attachment attachment) {
        final Context app = context.getApplicationContext();
        final String url = attachment == null ? "" : absoluteUrl(attachment.fileUrl);
        if (url.isEmpty()) {
            Toast.makeText(app, R.string.health_download_failed, Toast.LENGTH_SHORT).show();
            return;
        }
        String fileName = attachment.fileName.isEmpty()
                ? "health-attachment" : safeFileName(attachment.fileName);

        DownloadManager.Request request = new DownloadManager.Request(Uri.parse(url));
        request.setTitle(fileName);
        request.setDescription(app.getString(R.string.health_downloading));
        request.setMimeType(mimeType(attachment));
        request.setNotificationVisibility(
                DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
        request.setDestinationInExternalPublicDir(
                Environment.DIRECTORY_DOWNLOADS, "Pettie/" + fileName);

        try {
            DownloadManager manager = (DownloadManager) app.getSystemService(Context.DOWNLOAD_SERVICE);
            if (manager == null) throw new IllegalStateException("DownloadManager unavailable");
            long downloadId = manager.enqueue(request);
            Toast.makeText(app, R.string.health_downloading, Toast.LENGTH_SHORT).show();
            registerDownloadReceiver(app, downloadId);
        } catch (Exception exception) {
            Toast.makeText(app, R.string.health_download_failed, Toast.LENGTH_SHORT).show();
        }
    }

    private static void registerDownloadReceiver(Context app, long downloadId) {
        BroadcastReceiver receiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                long completedId = intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1L);
                if (completedId != downloadId) return;
                try {
                    context.unregisterReceiver(this);
                } catch (IllegalArgumentException ignored) {
                    // Receiver was already unregistered.
                }
                int message = R.string.health_download_failed;
                DownloadManager manager =
                        (DownloadManager) context.getSystemService(Context.DOWNLOAD_SERVICE);
                if (manager != null) {
                    try (Cursor cursor = manager.query(
                            new DownloadManager.Query().setFilterById(downloadId))) {
                        if (cursor != null && cursor.moveToFirst()) {
                            int status = cursor.getInt(cursor.getColumnIndexOrThrow(
                                    DownloadManager.COLUMN_STATUS));
                            if (status == DownloadManager.STATUS_SUCCESSFUL) {
                                message = R.string.health_saved_downloads;
                            }
                        }
                    }
                }
                Toast.makeText(context, message, Toast.LENGTH_SHORT).show();
            }
        };
        IntentFilter filter = new IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            app.registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED);
        } else {
            app.registerReceiver(receiver, filter);
        }
    }

    private static void downloadToFile(String url, File file) throws Exception {
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) new URL(url).openConnection();
            connection.setConnectTimeout(TIMEOUT_MS);
            connection.setReadTimeout(TIMEOUT_MS);
            connection.setRequestMethod("GET");
            int status = connection.getResponseCode();
            if (status < 200 || status >= 300) {
                throw new IllegalStateException("File request failed: " + status);
            }
            try (InputStream input = new BufferedInputStream(connection.getInputStream());
                 BufferedOutputStream output = new BufferedOutputStream(new FileOutputStream(file))) {
                byte[] buffer = new byte[8192];
                int count;
                while ((count = input.read(buffer)) != -1) {
                    output.write(buffer, 0, count);
                }
                output.flush();
            }
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    public static Bitmap generateQr(String payload, int size) throws WriterException {
        if (payload == null || payload.isEmpty()) {
            throw new WriterException("QR payload is empty");
        }
        Map<EncodeHintType, Object> hints = new EnumMap<>(EncodeHintType.class);
        hints.put(EncodeHintType.CHARACTER_SET, "UTF-8");
        hints.put(EncodeHintType.MARGIN, 1);

        BitMatrix matrix = new MultiFormatWriter().encode(
                payload, BarcodeFormat.QR_CODE, size, size, hints);
        Bitmap bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        for (int x = 0; x < size; x++) {
            for (int y = 0; y < size; y++) {
                bitmap.setPixel(x, y, matrix.get(x, y) ? Color.BLACK : Color.WHITE);
            }
        }
        return bitmap;
    }

    /** Builds the exported card: pet name + QR image + ID line. */
    public static Bitmap createQrCardBitmap(String petName, Bitmap qrBitmap, String healthId) {
        int width = 720;
        int qrSize = width - 160;
        int qrTop = 96;
        int height = qrTop + qrSize + 96;
        Bitmap card = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(card);
        canvas.drawColor(Color.WHITE);

        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        paint.setColor(Color.parseColor("#1E293B"));
        paint.setTextSize(38f);
        String title = petName == null || petName.isEmpty() ? "Pet" : petName;
        canvas.drawText(title, width / 2f, 60f, paint);

        int qrLeft = (width - qrSize) / 2;
        canvas.drawBitmap(qrBitmap, null,
                new Rect(qrLeft, qrTop, qrLeft + qrSize, qrTop + qrSize), null);

        paint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.NORMAL));
        paint.setColor(Color.parseColor("#475569"));
        paint.setTextSize(28f);
        String id = healthId == null || healthId.isEmpty() ? "ID: -" : "ID: " + healthId;
        canvas.drawText(id, width / 2f, qrTop + qrSize + 54f, paint);
        return card;
    }

    public static boolean saveQrBitmap(Context context, Bitmap bitmap, String fileName) {
        if (bitmap == null) return false;
        String displayName = safeFileName(fileName) + ".png";
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            return saveQrToMediaStore(context, bitmap, displayName);
        }
        return saveQrToPublicPictures(context, bitmap, displayName);
    }

    private static boolean saveQrToPublicPictures(Context context, Bitmap bitmap, String displayName) {
        File directory = new File(Environment.getExternalStoragePublicDirectory(
                Environment.DIRECTORY_PICTURES), "Pettie");
        if (!directory.exists() && !directory.mkdirs()) return false;

        File file = new File(directory, displayName);
        try (FileOutputStream outputStream = new FileOutputStream(file)) {
            if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, outputStream)) {
                throw new IllegalStateException("Bitmap compression failed");
            }
            outputStream.flush();
        } catch (Exception exception) {
            //noinspection ResultOfMethodCallIgnored
            file.delete();
            return false;
        }

        MediaScannerConnection.scanFile(context,
                new String[]{file.getAbsolutePath()}, new String[]{"image/png"}, null);
        return true;
    }

    private static boolean saveQrToMediaStore(Context context, Bitmap bitmap, String displayName) {
        ContentValues values = new ContentValues();
        values.put(MediaStore.MediaColumns.DISPLAY_NAME, displayName);
        values.put(MediaStore.MediaColumns.MIME_TYPE, "image/png");
        values.put(MediaStore.MediaColumns.RELATIVE_PATH,
                Environment.DIRECTORY_PICTURES + "/Pettie");
        values.put(MediaStore.MediaColumns.IS_PENDING, 1);

        Uri uri = context.getContentResolver().insert(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values);
        if (uri == null) return false;

        try {
            android.os.ParcelFileDescriptor descriptor =
                    context.getContentResolver().openFileDescriptor(uri, "w");
            if (descriptor == null) throw new IllegalStateException("Cannot open output stream");
            try (FileOutputStream outputStream =
                         new FileOutputStream(descriptor.getFileDescriptor())) {
                if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, outputStream)) {
                    throw new IllegalStateException("Bitmap compression failed");
                }
                outputStream.flush();
            }
            descriptor.close();

            values.clear();
            values.put(MediaStore.MediaColumns.IS_PENDING, 0);
            context.getContentResolver().update(uri, values, null, null);
            return true;
        } catch (Exception exception) {
            context.getContentResolver().delete(uri, null, null);
            return false;
        }
    }

    private static String safeFileName(String fileName) {
        String safe = fileName == null ? "" : fileName.replaceAll("[^a-zA-Z0-9._-]", "_");
        return safe.isEmpty() ? "pettie-file" : safe;
    }
}
