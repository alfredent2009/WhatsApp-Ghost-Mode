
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
    private LinearLayout notificationList;

    private SharedPreferences settings;
    private SharedPreferences data;

    private static final String PREFS = "GhostModeSettings";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        if (android.os.Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)
                != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            requestPermissions(
                new String[]{android.Manifest.permission.POST_NOTIFICATIONS},
                1001
            );
        }if (checkSelfPermission(Manifest.permission.READ_CONTACTS)
        != PackageManager.PERMISSION_GRANTED) {

    requestPermissions(
        new String[]{Manifest.permission.READ_CONTACTS},
        100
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
        version.setText("VERSION 2.2");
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

        addHeading("NOTIFICATION MANAGEMENT");

        addToggle("Manage message notifications",
            "manage_messages");

        addToggle("Manage call notifications",
            "manage_calls");

        addToggle("Manage group mention notifications",
            "manage_mentions");

        addToggle("Show message previews",
            "show_previews");

        addHeading("NOTIFICATION HISTORY");

        Button refreshButton = new Button(this);
        refreshButton.setText("REFRESH NOTIFICATIONS");
        refreshButton.setOnClickListener(v -> loadNotifications());

        Button clearButton = new Button(this);
        clearButton.setText("CLEAR NOTIFICATION HISTORY");
        clearButton.setOnClickListener(v -> {
            data.edit().putString("notifications", "[]").apply();
            loadNotifications();
        });

        notificationList = new LinearLayout(this);
        notificationList.setOrientation(LinearLayout.VERTICAL);

        TextView notice = new TextView(this);
        notice.setText(
            "Note: Ghost Mode manages notifications on your phone. " +
            "It cannot stop WhatsApp from receiving messages or calls."
        );
        notice.setTextColor(Color.LTGRAY);
        notice.setTextSize(13);
        notice.setPadding(8, 20, 8, 20);

        layout.addView(title);
        layout.addView(subtitle);
        layout.addView(version);
        layout.addView(accessButton);
        layout.addView(refreshButton);
        layout.addView(clearButton);
        layout.addView(notificationList);
        layout.addView(notice);

        scroll.addView(layout);
        setContentView(scroll);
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

        boolean defaultValue = false;

        checkBox.setChecked(
            settings.getBoolean(key, defaultValue)
        );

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

        if (notificationList == null) {
            return;
        }

        notificationList.removeAllViews();

        String saved = data.getString("notifications", "[]");

        try {
            JSONArray messages = new JSONArray(saved);

            if (messages.length() == 0) {
                addMessage("No notifications saved yet.");
                return;
            }

            boolean showPreviews =
                settings.getBoolean("show_previews", true);

            for (int i = messages.length() - 1; i >= 0; i--) {

                JSONObject item = messages.getJSONObject(i);

                String sender = item.optString(
                    "sender", "Unknown sender"
                );

                String message = item.optString(
                    "message", ""
                );

                String time = item.optString(
                    "time", "Time unavailable"
                );

                String type = item.optString(
                    "type", "MESSAGE"
                );

                String content =
                    "TYPE: " + type +
                    "\nSENDER: " + sender;

                if (showPreviews && !message.isEmpty()) {
                    content += "\nMESSAGE: " + message;
                } else {
                    content += "\nMESSAGE: Preview hidden";
                }

                content += "\nRECEIVED: " + time;

                addMessage(content);
            }

        } catch (Exception e) {
            addMessage("Could not load notifications.");
        }
    }

    private void addMessage(String content) {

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

        notificationList.addView(item, params);
    }
}
	
