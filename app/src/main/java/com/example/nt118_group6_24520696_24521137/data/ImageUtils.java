package com.example.nt118_group6_24520696_24521137.data;

import com.example.nt118_group6_24520696_24521137.BuildConfig;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.ImageDecoder;
import android.net.Uri;
import android.os.Build;
import android.provider.MediaStore;
import android.widget.ImageView;

import androidx.annotation.DrawableRes;
import androidx.fragment.app.Fragment;

import com.bumptech.glide.Glide;
import com.example.nt118_group6_24520696_24521137.R;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;

import okhttp3.MediaType;
import okhttp3.MultipartBody;
import okhttp3.RequestBody;

public final class ImageUtils {

    // Host của server, KHÔNG có /v1 và KHÔNG có dấu / ở cuối.
    private static final String HOST = BuildConfig.BACKEND_ORIGIN;

    private ImageUtils() {}

    public static String fullUrl(String u) {
        if (u == null || u.isEmpty() || u.startsWith("http")) return u;
        return HOST + (u.startsWith("/") ? u : "/" + u);
    }

    // Dùng ảnh mặc định của người dùng
    public static void loadAvatar(Fragment f, ImageView iv, String avatarUrl) {
        loadAvatar(f, iv, avatarUrl, R.drawable.avatar_default);
    }

    // Dùng ảnh mặc định tùy chọn (ví dụ ảnh mặc định của pet)
    public static void loadAvatar(Fragment f, ImageView iv, String avatarUrl,
                                  @DrawableRes int fallback) {
        if (avatarUrl == null || avatarUrl.trim().isEmpty()) {
            Glide.with(iv).clear(iv);
            iv.setImageResource(fallback);
            return;
        }
        Glide.with(f)
                .load(fullUrl(avatarUrl.trim()))
                .placeholder(fallback)
                .error(fallback)
                .centerCrop()
                .into(iv);
    }

    public static File compressToJpeg(Context ctx, Uri uri) {
        try {
            Bitmap bmp;
            if (Build.VERSION.SDK_INT >= 28) {
                ImageDecoder.Source src = ImageDecoder.createSource(ctx.getContentResolver(), uri);
                bmp = ImageDecoder.decodeBitmap(src, (decoder, info, s) -> {
                    int w = info.getSize().getWidth(), h = info.getSize().getHeight();
                    float scale = Math.min(1f, 2048f / Math.max(w, h));
                    decoder.setTargetSize(Math.round(w * scale), Math.round(h * scale));
                    decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
                });
            } else {
                Bitmap raw = MediaStore.Images.Media.getBitmap(ctx.getContentResolver(), uri);
                float scale = Math.min(1f, 2048f / Math.max(raw.getWidth(), raw.getHeight()));
                bmp = Bitmap.createScaledBitmap(raw, Math.round(raw.getWidth() * scale),
                        Math.round(raw.getHeight() * scale), true);
            }

            // Nén xuống dưới 2MB (giới hạn nhỏ nhất của backend là avatar user = 2MB)
            final int maxBytes = 2 * 1024 * 1024;
            int quality = 90;
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            bmp.compress(Bitmap.CompressFormat.JPEG, quality, baos);
            while (baos.size() > maxBytes && quality > 10) {
                baos.reset();
                quality -= 10;
                bmp.compress(Bitmap.CompressFormat.JPEG, quality, baos);
            }

            File out = new File(ctx.getCacheDir(), "avatar_" + System.currentTimeMillis() + ".jpg");
            try (FileOutputStream fos = new FileOutputStream(out)) {
                baos.writeTo(fos);
            }
            return out;
        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }

    public static MultipartBody.Part avatarPart(File f) {
        if (f == null) return null;
        RequestBody body = RequestBody.create(MediaType.parse("image/jpeg"), f);
        return MultipartBody.Part.createFormData("avatar", "avatar.jpg", body);
    }
    public static void loadAvatar(Context ctx, ImageView iv, String avatarUrl) {
        loadAvatar(ctx, iv, avatarUrl, R.drawable.avatar_default);
    }

    public static void loadAvatar(Context ctx, ImageView iv, String avatarUrl, @DrawableRes int fallback) {
        if (avatarUrl == null || avatarUrl.trim().isEmpty()) {
            Glide.with(iv).clear(iv);
            iv.setImageResource(fallback);
            return;
        }
        Glide.with(ctx)
                .load(fullUrl(avatarUrl.trim()))
                .placeholder(fallback)
                .error(fallback)
                .centerCrop()
                .into(iv);
    }

}
