package com.attc.opencode;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

/**
 * Full settings page of the Attc Code chat app: model, language, voice,
 * network, updates, history, theme and text size.
 */
public class SettingsActivity extends Activity {

    private static final String PREFS = "settings";

    private SharedPreferences prefs;
    private LinearLayout content;
    private final Handler main = new Handler(Looper.getMainLooper());

    private static final String[] MODELS = {
            "Big Pickle",
            "DeepSeek V4.1 Flash Free",
            "Flint 40B Free",
            "Hy4 flash Free",
            "Iceman Free",
            "MiMo-V2.6-Flash Free",
            "Nemotron 3.5 Lightning Free",
            "Nemotron 3.5 Super VL Free",
            "Seaglass Alpha Free",
            "Tidepool Alpha Free"
    };

    private static final String[] LANGUAGES = {"Français", "English", "Türkçe"};

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        buildUi();
    }

    private void buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFF0B0F14);

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(View.GRAVITY_CENTER_VERTICAL);
        header.setPadding(dp(16), dp(14), dp(16), dp(10));

        TextView title = new TextView(this);
        title.setText("Réglages");
        title.setTextColor(0xFFE6EDF3);
        title.setTextSize(20);
        title.setTypeface(android.graphics.Typeface.DEFAULT_BOLD, android.graphics.Typeface.BOLD);
        LinearLayout.LayoutParams titleParams = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        header.addView(title, titleParams);

        TextView close = new TextView(this);
        close.setText("\u00D7");
        close.setTextSize(24);
        close.setTextColor(0xFF9FB0BF);
        close.setPadding(dp(12), 0, dp(4), 0);
        close.setOnClickListener(v -> finish());
        header.addView(close);

        root.addView(header);

        ScrollView scroll = new ScrollView(this);
        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(16), dp(4), dp(16), dp(24));
        scroll.addView(content, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT, 1f));

        setContentView(root);
        render();
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    // ------------------------------------------------------------------ render

    private void render() {
        content.removeAllViews();
        addSection("Assistant IA");
        addModelRow(prefs.getString("model", "Flint 40B Free"));

        addSection("Langue");
        addLanguageRow("Français");
        addLanguageRow("English");
        addLanguageRow("Türkçe");

        addSection("Assistant vocal");
        CheckBox voice = new CheckBox(this);
        voice.setText("Écouter \"" + VoiceEngine.phrase(this) + "\"");
        voice.setChecked(prefs.getBoolean(VoiceEngine.KEY_ENABLED, false));
        voice.setTextColor(0xFFE6EDF3);
        voice.setOnCheckedChangeListener((v, checked) -> setVoiceEnabled(checked));
        content.addView(voice);
        content.addView(row("Microphone", v ->
                VoiceEngine.hasPermission(this)
                        ? "Accordé"
                        : "Non accordé"));

        addSection("Réseau");
        CheckBox fakeIp = new CheckBox(this);
        fakeIp.setText("Fake IP dans Ubuntu (pas de vrai VPN)");
        fakeIp.setChecked(VpnState.isEnabled(this));
        fakeIp.setTextColor(0xFFE6EDF3);
        fakeIp.setOnCheckedChangeListener((v, checked) -> {
            VpnState.setEnabled(this, checked);
            startService(new Intent(this, FakeVpnService.class)
                    .setAction(checked ? FakeVpnService.ACTION_START
                            : FakeVpnService.ACTION_STOP));
        });
        content.addView(fakeIp);
        content.addView(row("Adresse IP simulée", v ->
                VpnState.getSimulatedIp(this)));

        addSection("Mises à jour");
        content.addView(row("Vérifier la version", v -> checkUpdates()));
        content.addView(row("Effacer l'historique", v -> clearHistory()));

        addSection("Apparence");
        CheckBox theme = new CheckBox(this);
        theme.setText("Thème sombre");
        theme.setChecked(!"light".equals(prefs.getString("ui_theme", "dark")));
        theme.setTextColor(0xFFE6EDF3);
        theme.setOnCheckedChangeListener((v, checked) -> {
            prefs.edit().putString("ui_theme", checked ? "dark" : "light").apply();
            Toast.makeText(this, checked ? "Thème sombre activé" : "Thème clair activé",
                    Toast.LENGTH_SHORT).show();
        });
        content.addView(theme);
        addSizeRow();

        content.addView(new TextView(this)); // spacer
    }

    private void addSection(String title) {
        TextView view = new TextView(this);
        view.setText(title);
        view.setTextColor(0xFFE6EDF3);
        view.setTextSize(16);
        view.setTypeface(android.graphics.Typeface.DEFAULT_BOLD, android.graphics.Typeface.BOLD);
        view.setPadding(0, dp(18), 0, dp(4));
        content.addView(view);
    }

    private TextView row(String label, View.OnClickListener click) {
        TextView v = new TextView(this);
        v.setText(label);
        v.setTextColor(0xFF9FB0BF);
        v.setTextSize(14);
        v.setPadding(dp(4), dp(14), dp(4), dp(14));
        v.setOnClickListener(click);
        content.addView(v);
        return v;
    }

    private void addModelRow(String current) {
        for (String model : MODELS) {
            final String chosen = model;
            TextView v = new TextView(this);
            v.setText((chosen.equals(current) ? "\u2713  " : "\u2022  ") + chosen);
            v.setTextColor(chosen.equals(current) ? 0xFF00E5A0 : 0xFFE6EDF3);
            v.setTextSize(15);
            v.setPadding(dp(4), dp(12), dp(4), dp(12));
            v.setOnClickListener(vv -> {
                prefs.edit().putString("model", chosen).apply();
                Toast.makeText(SettingsActivity.this, "Modèle : " + chosen,
                        Toast.LENGTH_SHORT).show();
            });
            content.addView(v);
        }
    }

    private void addLanguageRow(String lang) {
        final String chosen = lang;
        TextView v = new TextView(this);
        v.setText((chosen.equals(prefs.getString("ui_lang", "Français")) ? "\u2713  " : "\u2022  ")
                + chosen);
        v.setTextColor(0xFF9FB0BF);
        v.setTextSize(14);
        v.setPadding(dp(4), dp(12), dp(4), dp(12));
        v.setOnClickListener(vv -> {
            prefs.edit().putString("ui_lang", chosen).apply();
            Toast.makeText(SettingsActivity.this, "Langue : " + chosen,
                    Toast.LENGTH_SHORT).show();
        });
        content.addView(v);
    }

    private void addSizeRow() {
        String current = prefs.getString("text_size", "medium");
        for (String size : new String[]{"small", "medium", "large"}) {
            final String chosen = size;
            TextView v = new TextView(this);
            v.setText("Taille du texte : "
                    + (chosen.equals(current) ? "Moyenne" : cap(chosen)));
            v.setTextColor(chosen.equals(current) ? 0xFF00E5A0 : 0xFFE6EDF3);
            v.setTextSize(14);
            v.setPadding(dp(4), dp(12), dp(4), dp(12));
            v.setOnClickListener(vv -> {
                prefs.edit().putString("text_size", chosen).apply();
                Toast.makeText(SettingsActivity.this, "Taille : " + cap(chosen),
                        Toast.LENGTH_SHORT).show();
            });
            content.addView(v);
        }
    }

    private String cap(String s) {
        if ("small".equals(s)) {
            return "Petite";
        }
        if ("large".equals(s)) {
            return "Grande";
        }
        return "Moyenne";
    }

    // -------------------------------------------------------------- actions

    private void setVoiceEnabled(boolean on) {
        prefs.edit().putBoolean(VoiceEngine.KEY_ENABLED, on).apply();
        startService(new Intent(this, TerminalService.class)
                .setAction(on ? TerminalService.ACTION_VOICE_ENABLE
                        : TerminalService.ACTION_VOICE_DISABLE));
    }

    private void checkUpdates() {
        Toast.makeText(this, "Vérification des mises à jour…", Toast.LENGTH_SHORT).show();
        Updater.check(this, new Updater.Listener() {
            @Override
            public void onResult(String message, boolean updateAvailable) {
                main.post(() -> Toast.makeText(SettingsActivity.this, message,
                        Toast.LENGTH_LONG).show());
            }
        });
    }

    private void clearHistory() {
        SessionStore.clear();
        Toast.makeText(this, "Historique effacé", Toast.LENGTH_SHORT).show();
    }
}
