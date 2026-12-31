
package com.ghostmode.whatsapp;

import android.app.Activity;
import android.Manifest;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.graphics.Color;
import android.view.Gravity;
import android.content.Intent;
import android.provider.Settings;
import android.content.SharedPreferences;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.ScrollView;

import org.json.JSONArray;
import org.json.JSONObject;

public class MainActivity extends Activity {

    private LinearLayout layout;
    private LinearLayout messagesList;
    private LinearLayout unknownList;
    private LinearLayout callsList;
    private LinearLayout mentionsList;

    private TextView dashboard;
    private SharedPreferences settings;
    private SharedPreferences data;

    private static final String PREFS = "GhostModeSettings";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        if (android.os.Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(
                new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1001
            );
        }

        if (checkSelfPermission(Manifest.permission.READ_CONTACTS)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(
                new String[]{Manifest.permission.READ_CONTACTS}, 100
            );
        }

        settings = getSharedPreferences(PREFS, MODE_PRIVATE);
        data = getSharedPreferences("GhostModeData", MODE_PRIVATE);

        ScrollView scroll = new ScrollView(this);

        layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(25, 30, 25, 30);
        layout.setBackgroundColor(Color.rgb(15, 25, 22));

        TextView title = new TextView(this);
        title.setText("WHATSAPP GHOST MODE");
        title.setTextSize(25);
        title.setTextColor(Color.WHITE);
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, 10, 0, 10);

        TextView subtitle = new TextView(this);
        subtitle.setText("Your privacy. Your control.");
        subtitle.setTextSize(16);
        subtitle.setTextColor(Color.rgb(50, 220, 140));
        subtitle.setGravity(Gravity.CENTER);

        TextView version = new TextView(this);
        version.setText("FINAL PLANNED UPDATE - VERSION 2.4");
        version.setTextSize(14);
        version.setTextColor(Color.LTGRAY);
        version.setGravity(Gravity.CENTER);
        version.setPadding(0, 8, 0, 20);

        Button accessButton = new Button(this);
        accessButton.setText("ENABLE NOTIFICATION ACCESS");
        accessButton.setOnClickListener(v -> {
            startActivity(new Intent(
                Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS
            ));
        });

        Button emojiAccessibilityButton = new Button(this);
        emojiAccessibilityButton.setText("ENABLE EMOJI ACCESSIBILITY");
        emojiAccessibilityButton.setOnClickListener(v -> {
            startActivity(new Intent(
                Settings.ACTION_ACCESSIBILITY_SETTINGS
            ));
        });

        layout.addView(accessButton);
        layout.addView(emojiAccessibilityButton);

        addHeading("NOTIFICATION MANAGEMENT");
        addToggle("Manage message notifications", "manage_messages");
        addToggle("Manage call notifications", "manage_calls");
        addToggle("Manage group mention notifications", "manage_mentions");
        addToggle("Show message previews", "show_previews");
        addToggle("AI Auto-Reply", "ai_auto_reply");
        addHeading("GHOST MODE DASHBOARD");

        dashboard = new TextView(this);
        dashboard.setTextColor(Color.WHITE);
        dashboard.setTextSize(15);
        dashboard.setPadding(16, 16, 16, 16);
        dashboard.setBackgroundColor(Color.rgb(30, 45, 39));
        layout.addView(dashboard);

        Button refreshButton = new Button(this);
        refreshButton.setText("REFRESH DASHBOARD");
        refreshButton.setOnClickListener(v -> loadNotifications());

        Button clearButton = new Button(this);
        clearButton.setText("CLEAR NOTIFICATION HISTORY");
        clearButton.setOnClickListener(v -> {
            data.edit().putString("notifications", "[]").apply();
            loadNotifications();
        });

        layout.addView(accessButton);
        layout.addView(refreshButton);
        layout.addView(clearButton);

        addHeading("MESSAGES");
        messagesList = createSection();

        addHeading("UNKNOWN SENDERS");
        unknownList = createSection();

        addHeading("CALLS");
        callsList = createSection();

        addHeading("GROUP MENTIONS");
        mentionsList = createSection();

        TextView notice = new TextView(this);
        notice.setText(
            "IMPORTANT: Ghost Mode manages notifications on your phone. " +
            "It cannot stop WhatsApp from receiving messages or calls. " +
            "Some sender and notification types may not be identifiable."
        );
        notice.setTextColor(Color.LTGRAY);
        notice.setTextSize(13);
        notice.setPadding(8, 20, 8, 20);
        layout.addView(notice);

        scroll.addView(layout);
        setContentView(scroll);
    }

    private LinearLayout createSection() {
        LinearLayout section = new LinearLayout(this);
        section.setOrientation(LinearLayout.VERTICAL);
        layout.addView(section);
        return section;
    }

    private void addHeading(String text) {
        TextView heading = new TextView(this);
        heading.setText(text);
        heading.setTextSize(18);
        heading.setTextColor(Color.rgb(50, 220, 140));
        heading.setPadding(0, 25, 0, 10);
        layout.addView(heading);
    }

    private void addToggle(String label, String key) {
        CheckBox checkBox = new CheckBox(this);
        checkBox.setText(label);
        checkBox.setTextColor(Color.WHITE);
        checkBox.setTextSize(15);

        checkBox.setChecked(settings.getBoolean(key, false));

        checkBox.setOnCheckedChangeListener((button, checked) -> {
            settings.edit().putBoolean(key, checked).apply();
        });

        layout.addView(checkBox);
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadNotifications();
    }

    private void loadNotifications() {
        if (messagesList == null) return;

        messagesList.removeAllViews();
        unknownList.removeAllViews();
        callsList.removeAllViews();
        mentionsList.removeAllViews();

        String saved = data.getString("notifications", "[]");

        int messageCount = 0;
        int unknownCount = 0;
        int callCount = 0;
        int mentionCount = 0;

        try {
            JSONArray notifications = new JSONArray(saved);
            boolean showPreviews =
                settings.getBoolean("show_previews", true);

            for (int i = notifications.length() - 1; i >= 0; i--) {
                JSONObject item = notifications.getJSONObject(i);

                String sender = item.optString("sender", "Unknown sender");
                String message = item.optString("message", "");
                String time = item.optString("time", "Time unavailable");
                String type = item.optString("type", "MESSAGE");
                String contactStatus =
                    item.optString("contactStatus", "UNAVAILABLE");

                String content =
                    "SENDER: " + sender +
                    "\nMESSAGE: " +
                    (showPreviews && !message.isEmpty()
                        ? message : "Preview hidden") +
                    "\nRECEIVED: " + time;

                if ("CALL".equals(type)) {
                    addMessageTo(callsList, content);
                    callCount++;
                } else if ("MENTION".equals(type)) {
                    addMessageTo(mentionsList, content);
                    mentionCount++;
                } else {
                    addMessageTo(messagesList, content);
                    messageCount++;
                }

                if ("UNKNOWN NUMBER".equals(contactStatus)) {
                    addMessageTo(unknownList,
                        "SENDER: " + sender +
                        "\nPHONE: " + item.optString("phone", "Unavailable") +
                        "\nRECEIVED: " + time);
                    unknownCount++;
                }
            }

            if (messageCount == 0) addMessageTo(messagesList, "No messages saved.");
            if (unknownCount == 0) addMessageTo(unknownList, "No unknown senders found.");
            if (callCount == 0) addMessageTo(callsList, "No calls saved.");
            if (mentionCount == 0) addMessageTo(mentionsList, "No group mentions saved.");

            dashboard.setText(
                "MESSAGES: " + messageCount +
                "\nUNKNOWN SENDERS: " + unknownCount +
                "\nCALLS: " + callCount +
                "\nGROUP MENTIONS: " + mentionCount +
                "\nTOTAL: " + notifications.length()
            );

        } catch (Exception e) {
            dashboard.setText("Could not load dashboard.");
            addMessageTo(messagesList, "Could not load notification history.");
        }
    }

    private void addMessageTo(LinearLayout section, String content) {
        TextView item = new TextView(this);
        item.setText(content);
        item.setTextSize(14);
        item.setTextColor(Color.WHITE);
        item.setPadding(16, 18, 16, 18);
        item.setBackgroundColor(Color.rgb(30, 45, 39));

        LinearLayout.LayoutParams params =
            new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            );

        params.setMargins(0, 8, 0, 8);
        section.addView(item, params);
    }
}

