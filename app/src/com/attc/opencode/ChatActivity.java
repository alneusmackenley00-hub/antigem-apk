package com.attc.opencode;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

public class ChatActivity extends Activity {

    private static final String API = "http://127.0.0.1:8797/v1/messages";
    private static final int MAX_TOKENS = 2048;

    private final JSONArray history = new JSONArray();
    private final Handler main = new Handler(Looper.getMainLooper());

    private LinearLayout messages;
    private ScrollView scroll;
    private EditText input;
    private Button send;
    private TextView status;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        startBackend();
        buildUi();
    }

    private void startBackend() {
        try {
            startService(new Intent(this, TerminalService.class));
        } catch (Exception ignored) {
        }
        try {
            ZenProxy.get(this).start();
        } catch (Exception ignored) {
        }
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    private void buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(12), dp(12), dp(12), dp(12));

        TextView title = new TextView(this);
        title.setText("Chat");
        title.setTextSize(22f);
        title.setGravity(Gravity.CENTER_VERTICAL);
        title.setPadding(dp(4), dp(4), dp(4), dp(10));
        root.addView(title, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        scroll = new ScrollView(this);
        messages = new LinearLayout(this);
        messages.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(messages, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        status = new TextView(this);
        status.setTextSize(12f);
        status.setPadding(dp(4), dp(6), dp(4), dp(6));
        status.setText("Démarrage…");
        root.addView(status, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.BOTTOM);

        input = new EditText(this);
        input.setHint("Écris ton message…");
        input.setInputType(InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        input.setMaxLines(5);
        bar.addView(input, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        send = new Button(this);
        send.setText("Envoyer");
        send.setOnClickListener(v -> onSend());
        LinearLayout.LayoutParams sendParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sendParams.setMargins(dp(8), 0, 0, 0);
        bar.addView(send, sendParams);

        root.addView(bar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        setContentView(root);
        addBubble("Bonjour 👋 Pose-moi ta question.", false);
        setStatus("Prêt");
    }

    private void onSend() {
        if (input == null || send == null) {
            return;
        }
        String text = input.getText().toString().trim();
        if (text.isEmpty()) {
            return;
        }
        input.setText("");
        addBubble(text, true);
        appendHistory("user", text);
        send.setEnabled(false);
        setStatus("Réflexion…");
        Thread worker = new Thread(() -> callApi(), "chat-api");
        worker.start();
    }

    private void appendHistory(String role, String content) {
        try {
            JSONObject msg = new JSONObject();
            msg.put("role", role);
            msg.put("content", content);
            history.put(msg);
        } catch (Exception ignored) {
        }
    }

    private void callApi() {
        String reply;
        try {
            JSONObject body = new JSONObject();
            body.put("model", "");
            body.put("max_tokens", MAX_TOKENS);
            body.put("stream", false);
            body.put("messages", history);

            HttpURLConnection conn = (HttpURLConnection) new URL(API).openConnection();
            conn.setConnectTimeout(15000);
            conn.setReadTimeout(120000);
            conn.setRequestMethod("POST");
            conn.setRequestProperty("Content-Type", "application/json");
            conn.setRequestProperty("anthropic-version", "2023-06-01");
            conn.setDoOutput(true);

            byte[] payload = body.toString().getBytes(StandardCharsets.UTF_8);
            conn.setFixedLengthStreamingMode(payload.length);
            try (OutputStream out = conn.getOutputStream()) {
                out.write(payload);
            }

            int code = conn.getResponseCode();
            InputStream stream = code >= 400 ? conn.getErrorStream() : conn.getInputStream();
            String raw = readAll(stream);
            conn.disconnect();

            if (code < 200 || code >= 300) {
                reply = "Erreur API (" + code + ")";
            } else {
                JSONObject resp = new JSONObject(raw);
                reply = extractText(resp);
                if (reply.trim().isEmpty()) {
                    reply = "Réponse vide.";
                }
            }
        } catch (Exception e) {
            reply = "Erreur : " + e.getClass().getSimpleName();
        }

        final String answer = reply;
        main.post(() -> {
            appendHistory("assistant", answer);
            addBubble(answer, false);
            if (send != null) {
                send.setEnabled(true);
            }
            setStatus("Prêt");
        });
    }

    private static String extractText(JSONObject resp) {
        StringBuilder sb = new StringBuilder();
        JSONArray content = resp.optJSONArray("content");
        if (content != null) {
            for (int i = 0; i < content.length(); i++) {
                JSONObject block = content.optJSONObject(i);
                if (block == null) {
                    continue;
                }
                if ("text".equals(block.optString("type", "text"))) {
                    if (sb.length() > 0) {
                        sb.append('\n');
                    }
                    sb.append(block.optString("text", ""));
                }
            }
        }
        return sb.toString();
    }

    private static String readAll(InputStream in) throws Exception {
        if (in == null) {
            return "";
        }
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        int read;
        while ((read = in.read(buffer)) != -1) {
            out.write(buffer, 0, read);
        }
        in.close();
        return new String(out.toByteArray(), StandardCharsets.UTF_8);
    }

    private void addBubble(String text, boolean user) {
        if (messages == null) {
            return;
        }
        TextView bubble = new TextView(this);
        bubble.setText(text);
        bubble.setTextSize(16f);
        bubble.setPadding(dp(12), dp(10), dp(12), dp(10));
        bubble.setTextIsSelectable(true);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.setMargins(dp(4), dp(4), dp(4), dp(4));
        params.gravity = user ? Gravity.END : Gravity.START;
        messages.addView(bubble, params);
        scroll.post(() -> scroll.fullScroll(View.FOCUS_DOWN));
    }

    private void setStatus(String text) {
        if (status != null) {
            status.setText(text);
        }
    }
}
