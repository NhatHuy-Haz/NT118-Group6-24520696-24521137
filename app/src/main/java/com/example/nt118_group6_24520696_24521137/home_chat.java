package com.example.nt118_group6_24520696_24521137;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;

public class home_chat extends Fragment {

    private EditText etChatInput;
    private ScrollView scrollChat;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_home_chat, container, false);

        View btnBack = view.findViewById(R.id.btn_back);
        View btnSend = view.findViewById(R.id.btn_send);
        TextView chipSuggestionAppointment = view.findViewById(R.id.chip_suggestion_appointment);
        etChatInput = view.findViewById(R.id.et_chat_input);
        scrollChat = view.findViewById(R.id.scroll_chat);

        // --- XỬ LÝ PADDING TỰ ĐỘNG THEO BÀN PHÍM (GIỐNG PROFILE_USER_EDIT) ---
        ViewCompat.setOnApplyWindowInsetsListener(view, (v, insets) -> {
            Insets imeInsets = insets.getInsets(WindowInsetsCompat.Type.ime());
            int imeHeight = imeInsets.bottom; // Chiều cao bàn phím

            // Nếu mở bàn phím -> paddingBottom đẩy đúng chiều cao bàn phím
            // Nếu đóng bàn phím -> paddingBottom = 0 (giữ nguyên layout XML ban đầu)
            v.setPadding(
                    v.getPaddingLeft(),
                    v.getPaddingTop(),
                    v.getPaddingRight(),
                    imeHeight
            );

            // Tự động cuộn xuống tin nhắn mới khi mở bàn phím
            if (imeHeight > 0 && scrollChat != null) {
                scrollChat.postDelayed(() -> scrollChat.fullScroll(View.FOCUS_DOWN), 100);
            }

            return insets;
        });

        // Mũi tên Quay về -> Trở lại Home
        if (btnBack != null) {
            btnBack.setOnClickListener(v -> Navigation.findNavController(v).popBackStack());
        }

        // Bấm gợi ý câu hỏi
        if (chipSuggestionAppointment != null) {
            chipSuggestionAppointment.setOnClickListener(v -> {
                String suggestionText = chipSuggestionAppointment.getText().toString();
                if (etChatInput != null) {
                    etChatInput.setText(suggestionText);
                    etChatInput.setSelection(suggestionText.length());
                }
            });
        }

        // Nút Gửi tin nhắn
        if (btnSend != null) {
            btnSend.setOnClickListener(v -> sendMessage());
        }

        return view;
    }

    private void sendMessage() {
        if (etChatInput == null) return;
        String userMessage = etChatInput.getText().toString().trim();
        if (!userMessage.isEmpty()) {
            Toast.makeText(requireContext(), "Sending: " + userMessage, Toast.LENGTH_SHORT).show();
            etChatInput.setText("");
        }
    }
}