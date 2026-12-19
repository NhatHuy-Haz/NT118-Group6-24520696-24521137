package com.example.nt118_group6_24520696_24521137.feature.home;

import com.example.nt118_group6_24520696_24521137.R;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.InputFilter;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;

import com.example.nt118_group6_24520696_24521137.data.local.SessionManager;
import com.example.nt118_group6_24520696_24521137.data.remote.api.RetrofitClient;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;

import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;
import retrofit2.http.Body;
import retrofit2.http.Header;
import retrofit2.http.POST;

public class home_chat extends Fragment {

    interface ChatApi {
        @POST("chat")
        Call<Map<String, String>> ask(@Header("Authorization") String token, @Body Map<String, Object> request);
    }

    private static final int HEADER_CHILD_COUNT = 2;

    private final ChatSessionState state = new ChatSessionState();
    private Call<Map<String, String>> pending;
    private LinearLayout messages;
    private View loadingBubble;
    private View errorBubble;
    private TextView status;
    private View send;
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
        send = btnSend;
        messages = view.findViewById(R.id.layout_chat_content);
        status = view.findViewById(R.id.chat_status);

        etChatInput.setFilters(new InputFilter[]{new InputFilter.LengthFilter(1000)});

        String currentOwner = new SessionManager(requireContext()).chatIdentity();
        state.syncOwner(currentOwner);

        if (savedInstanceState != null
                && !state.owner.isEmpty()
                && state.owner.equals(savedInstanceState.getString("owner"))) {
            state.expired = savedInstanceState.getBoolean("expired");
            state.failedMessage = savedInstanceState.getString("failedMessage");
            state.lastError = savedInstanceState.getString("lastError");
            state.session = savedInstanceState.getString("session", state.session);
            ArrayList<String> saved = savedInstanceState.getStringArrayList("transcript");
            if (saved != null) {
                state.transcript = saved;
            }
        }

        for (String line : state.transcript) {
            display(line);
        }
        if (state.failedMessage != null) {
            showErrorBubble(state.lastError != null ? state.lastError : "Message interrupted. Please try again.");
        }
        if (state.expired) {
            showExpired();
        }

        status.setOnClickListener(v -> {
            if (state.expired && checkOwner()) {
                new SessionManager(requireContext()).clearSession();
                Navigation.findNavController(v).navigate(R.id.auth_login, null,
                        new androidx.navigation.NavOptions.Builder().setPopUpTo(R.id.nav_graph, true).build());
            }
        });

        ViewCompat.setOnApplyWindowInsetsListener(view, (v, insets) -> {
            Insets imeInsets = insets.getInsets(WindowInsetsCompat.Type.ime());
            int imeHeight = imeInsets.bottom;
            v.setPadding(v.getPaddingLeft(), v.getPaddingTop(), v.getPaddingRight(), imeHeight);
            if (imeHeight > 0) {
                scrollToBottom();
            }
            return insets;
        });

        if (btnBack != null) {
            btnBack.setOnClickListener(v -> Navigation.findNavController(v).popBackStack());
        }

        if (chipSuggestionAppointment != null) {
            chipSuggestionAppointment.setOnClickListener(v -> {
                String suggestionText = chipSuggestionAppointment.getText().toString();
                if (etChatInput != null) {
                    etChatInput.setText(suggestionText);
                    etChatInput.setSelection(suggestionText.length());
                }
            });
        }

        if (btnSend != null) {
            btnSend.setOnClickListener(v -> sendMessage(false));
        }

        return view;
    }

    private void sendMessage(boolean retry) {
        if (etChatInput == null || pending != null) return;
        if (!checkOwner()) return;

        String draft = etChatInput.getText().toString();
        String token = new SessionManager(requireContext()).getToken();
        ChatSessionState.SendPlan plan = state.prepareSend(draft, retry, token);

        if (plan.outcome == ChatSessionState.SendOutcome.EXPIRED) {
            showExpired();
            return;
        }
        if (plan.outcome != ChatSessionState.SendOutcome.SEND) {
            return;
        }

        hideErrorBubble();
        if (plan.appendedNewOutgoing) {
            display(ChatSessionState.PREFIX_YOU + plan.message);
            trimOverflowViews();
        }
        if (!retry) {
            etChatInput.setText("");
        }

        send.setEnabled(false);
        send.setAlpha(0.5f);
        showLoadingBubble();

        Map<String, Object> body = new HashMap<>();
        body.put("message", plan.message);
        body.put("session", state.session);
        body.put("history", state.buildHistory());

        pending = RetrofitClient.getInstance().create(ChatApi.class).ask("Bearer " + token, body);
        pending.enqueue(new Callback<Map<String, String>>() {
            @Override
            public void onResponse(@NonNull Call<Map<String, String>> call, @NonNull Response<Map<String, String>> response) {
                String reply = response.isSuccessful() && response.body() != null ? response.body().get("reply") : null;
                boolean answered = reply != null && !reply.trim().isEmpty();
                int code = answered ? 200 : (response.isSuccessful() ? 502 : response.code());
                String payload = answered ? reply : chatError(response);
                finish(call, code, payload);
            }

            @Override
            public void onFailure(@NonNull Call<Map<String, String>> call, @NonNull Throwable error) {
                if (call.isCanceled()) return;
                finish(call, 0, "Could not reach Pawly. Check your connection and try again.");
            }
        });
    }

    private String chatError(Response<?> response) {
        String raw = null;
        try (ResponseBody body = response.errorBody()) {
            if (body != null) {
                raw = body.string();
            }
        } catch (IOException ignored) {
            raw = null;
        }
        return ChatSessionState.parseError(response.code(), raw);
    }

    private void finish(Call<Map<String, String>> call, int code, String payload) {
        if (call != pending || getView() == null) return;
        pending = null;
        hideLoadingBubble();
        send.setEnabled(true);
        send.setAlpha(1f);
        if (!checkOwner()) return;

        if (code == 401) {
            state.onError(401, payload);
            clearTranscriptViews();
            showExpired();
        } else if (code != 200) {
            state.onError(code, payload);
            showErrorBubble(state.lastError);
        } else {
            state.onSuccess(payload);
            display(ChatSessionState.PREFIX_PAWLY + payload);
            trimOverflowViews();
        }
    }

    private void showExpired() {
        state.expired = true;
        send.setEnabled(false);
        send.setAlpha(0.5f);
        status.setText("Session expired. Tap to sign in again.");
        status.setVisibility(View.VISIBLE);
    }

    private boolean checkOwner() {
        String current = new SessionManager(requireContext()).chatIdentity();
        if (!state.syncOwner(current)) {
            if (pending != null) {
                pending.cancel();
                pending = null;
            }
            clearTranscriptViews();
            return false;
        }
        return true;
    }

    private void clearTranscriptViews() {
        hideLoadingBubble();
        hideErrorBubble();
        if (messages != null) {
            while (messages.getChildCount() > HEADER_CHILD_COUNT) {
                messages.removeViewAt(HEADER_CHILD_COUNT);
            }
            if (messages.getChildCount() > 1) {
                messages.getChildAt(1).setVisibility(View.VISIBLE);
            }
        }
        if (etChatInput != null) {
            etChatInput.setText("");
        }
        if (status != null) {
            status.setVisibility(View.GONE);
        }
        if (send != null) {
            send.setEnabled(true);
            send.setAlpha(1f);
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        checkOwner();
    }

    private void trimOverflowViews() {
        if (messages == null) return;
        while (transcriptChildCount() > state.transcript.size()) {
            messages.removeViewAt(HEADER_CHILD_COUNT);
        }
    }

    private int transcriptChildCount() {
        if (messages == null) return 0;
        int transientCount = (loadingBubble != null ? 1 : 0) + (errorBubble != null ? 1 : 0);
        return Math.max(0, messages.getChildCount() - HEADER_CHILD_COUNT - transientCount);
    }

    private void display(String line) {
        if (messages == null) return;
        TextView text = new TextView(requireContext());
        boolean outgoing = line.startsWith(ChatSessionState.PREFIX_YOU);
        text.setText(outgoing
                ? line.substring(ChatSessionState.PREFIX_YOU.length())
                : line.replaceFirst("^Pawly \\? ", ""));
        if (messages.getChildCount() > 1) {
            messages.getChildAt(1).setVisibility(View.GONE);
        }
        float density = getResources().getDisplayMetrics().density;
        LinearLayout.LayoutParams bubble = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        bubble.gravity = outgoing ? Gravity.END : Gravity.START;
        bubble.topMargin = (int) (8 * density);
        text.setMaxWidth((int) (getResources().getDisplayMetrics().widthPixels * 0.76));
        GradientDrawable background = new GradientDrawable();
        background.setCornerRadius(16 * density);
        background.setColor(outgoing ? 0xff326f94 : 0xffe4edf3);
        text.setTextColor(outgoing ? 0xffffffff : 0xff1e293b);
        text.setBackground(background);
        text.setLayoutParams(bubble);
        text.setTextIsSelectable(true);
        text.setTextSize(16);
        int pad = (int) (12 * density);
        text.setPadding(pad, pad, pad, pad);

        int insertIndex = messages.getChildCount()
                - (loadingBubble != null ? 1 : 0)
                - (errorBubble != null ? 1 : 0);
        messages.addView(text, Math.max(HEADER_CHILD_COUNT, insertIndex));
        scrollToBottom();
    }

    private void showLoadingBubble() {
        if (messages == null) return;
        hideLoadingBubble();
        float density = getResources().getDisplayMetrics().density;
        LinearLayout bubble = new LinearLayout(requireContext());
        bubble.setOrientation(LinearLayout.HORIZONTAL);
        bubble.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        params.gravity = Gravity.START;
        params.topMargin = (int) (8 * density);
        bubble.setLayoutParams(params);

        GradientDrawable background = new GradientDrawable();
        background.setCornerRadius(16 * density);
        background.setColor(0xffe4edf3);
        bubble.setBackground(background);
        int pad = (int) (12 * density);
        bubble.setPadding(pad, pad, pad, pad);

        ProgressBar spinner = new ProgressBar(requireContext());
        spinner.setIndeterminate(true);
        int spinnerSize = (int) (18 * density);
        LinearLayout.LayoutParams spinnerParams = new LinearLayout.LayoutParams(spinnerSize, spinnerSize);
        spinnerParams.setMarginEnd((int) (8 * density));
        spinner.setLayoutParams(spinnerParams);

        TextView label = new TextView(requireContext());
        label.setText("Pawly is thinking...");
        label.setTextColor(0xff475569);
        label.setTextSize(15);

        bubble.addView(spinner);
        bubble.addView(label);
        loadingBubble = bubble;
        messages.addView(bubble);
        scrollToBottom();
    }

    private void hideLoadingBubble() {
        if (messages != null && loadingBubble != null) {
            messages.removeView(loadingBubble);
        }
        loadingBubble = null;
    }

    private void showErrorBubble(String reason) {
        if (messages == null) return;
        hideErrorBubble();
        float density = getResources().getDisplayMetrics().density;
        LinearLayout bubble = new LinearLayout(requireContext());
        bubble.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        params.gravity = Gravity.START;
        params.topMargin = (int) (8 * density);
        bubble.setLayoutParams(params);

        GradientDrawable background = new GradientDrawable();
        background.setCornerRadius(16 * density);
        background.setColor(0xfffee2e2);
        background.setStroke((int) density, 0xfffca5a5);
        bubble.setBackground(background);
        int pad = (int) (12 * density);
        bubble.setPadding(pad, pad, pad, pad);

        TextView msg = new TextView(requireContext());
        msg.setText(reason);
        msg.setTextColor(0xff991b1b);
        msg.setTextSize(15);
        msg.setMaxWidth((int) (getResources().getDisplayMetrics().widthPixels * 0.72));

        TextView retryBtn = new TextView(requireContext());
        retryBtn.setText("Retry");
        retryBtn.setTextColor(0xffb91c1c);
        retryBtn.setTextSize(14);
        retryBtn.setTypeface(retryBtn.getTypeface(), android.graphics.Typeface.BOLD);
        retryBtn.setClickable(true);
        retryBtn.setFocusable(true);
        GradientDrawable retryBg = new GradientDrawable();
        retryBg.setCornerRadius(12 * density);
        retryBg.setColor(0xffffffff);
        retryBg.setStroke((int) density, 0xffb91c1c);
        retryBtn.setBackground(retryBg);
        retryBtn.setPadding((int) (14 * density), (int) (6 * density), (int) (14 * density), (int) (6 * density));
        LinearLayout.LayoutParams retryParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        retryParams.topMargin = (int) (8 * density);
        retryBtn.setLayoutParams(retryParams);
        retryBtn.setOnClickListener(v -> sendMessage(true));

        bubble.addView(msg);
        bubble.addView(retryBtn);
        errorBubble = bubble;
        messages.addView(bubble);
        scrollToBottom();
    }

    private void hideErrorBubble() {
        if (messages != null && errorBubble != null) {
            messages.removeView(errorBubble);
        }
        errorBubble = null;
    }

    private void scrollToBottom() {
        if (scrollChat == null) return;
        scrollChat.post(() -> {
            if (scrollChat != null && messages != null) {
                scrollChat.scrollTo(0, Math.max(0, messages.getHeight()));
            }
        });
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putBoolean("expired", state.expired);
        outState.putString("owner", state.owner);
        outState.putString("failedMessage", state.failedMessage);
        outState.putString("lastError", state.lastError);
        outState.putString("session", state.session);
        outState.putStringArrayList("transcript", state.transcript);
    }

    @Override
    public void onDestroyView() {
        if (pending != null) {
            pending.cancel();
            pending = null;
            if (state.loading) {
                state.onError(0, "Message interrupted. Please try again.");
            }
        }
        loadingBubble = null;
        errorBubble = null;
        messages = null;
        status = null;
        send = null;
        etChatInput = null;
        scrollChat = null;
        super.onDestroyView();
    }
}
