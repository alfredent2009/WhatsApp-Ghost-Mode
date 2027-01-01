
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
import android.widget.Toast;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.ScrollView;
import android.widget.EditText;

import org.json.JSONArray;
import org.json.JSONObject;

public class MainActivity extends Activity {

    private LinearLayout layout;
    private LinearLayout messagesList;
    private LinearLayout unknownList;
    private LinearLayout callsList;
    private LinearLayout mentionsList;
    private LinearLayout restrictedList;
    private TextView restrictionStatus;

    private TextView dashboard;
    private SharedPreferences settings;
    private SharedPreferences data;

    private static final String PREFS = "GhostModeSettings";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        showHome();
    }

    private boolean isWhatsAppInstalled(String packageName) {
        return getPackageManager().getLaunchIntentForPackage(packageName) != null;
    }

    private void showHome() {
        messagesList = null;
        unknownList = null;
        callsList = null;
        mentionsList = null;
        restrictedList = null;
        dashboard = null;
        restrictionStatus = null;

        ScrollView scroll = new ScrollView(this);
        LinearLayout home = new LinearLayout(this);
        home.setOrientation(LinearLayout.VERTICAL);
        home.setPadding(25, 40, 25, 30);
        home.setBackgroundColor(Color.rgb(15, 25, 22));

        TextView title = new TextView(this);
        title.setText("EMOJI");
        title.setTextSize(30);
        title.setTextColor(Color.WHITE);
        title.setGravity(Gravity.CENTER);
        home.addView(title);

        TextView subtitle = new TextView(this);
        subtitle.setText("Choose your WhatsApp account dashboard");
        subtitle.setTextSize(16);
        subtitle.setTextColor(Color.rgb(50, 220, 140));
        subtitle.setGravity(Gravity.CENTER);
        subtitle.setPadding(0, 10, 0, 30);
        home.addView(subtitle);

        boolean messenger = isWhatsAppInstalled("com.whatsapp");
        boolean business = isWhatsAppInstalled("com.whatsapp.w4b");

        Button messengerButton = new Button(this);
        messengerButton.setText(messenger
            ? "WHATSAPP MESSENGER DASHBOARD"
            : "WHATSAPP MESSENGER NOT INSTALLED");
        messengerButton.setEnabled(messenger);
        messengerButton.setOnClickListener(v -> showDashboard(false));
        home.addView(messengerButton);

        Button businessButton = new Button(this);
        businessButton.setText(business
            ? "WHATSAPP BUSINESS DASHBOARD"
            : "WHATSAPP BUSINESS NOT INSTALLED");
        businessButton.setEnabled(business);
        businessButton.setOnClickListener(v -> showDashboard(true));
        home.addView(businessButton);

        TextView note = new TextView(this);
        note.setText(
            "App detection confirms installation only. " +
            "It does not verify the phone number registered in that app."
        );
        note.setTextColor(Color.LTGRAY);
        note.setTextSize(13);
        note.setPadding(0, 25, 0, 10);
        home.addView(note);

        scroll.addView(home);
        setContentView(scroll);
    }

    private void showDashboard(boolean business) {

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

        settings = getSharedPreferences(
            business ? "GhostModeBusinessSettings" : PREFS,
            MODE_PRIVATE
        );
        data = getSharedPreferences(
            business ? "GhostModeBusinessData" : "GhostModeData",
            MODE_PRIVATE
        );

        ScrollView scroll = new ScrollView(this);

        layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(25, 30, 25, 30);
        layout.setBackgroundColor(Color.rgb(15, 25, 22));
        Button backButton = new Button(this);
        backButton.setText("BACK TO EMOJI HOME");
        backButton.setOnClickListener(v -> showHome());
        layout.addView(backButton);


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

        addHeading("WHATSAPP ACCOUNT REGISTRATION & LINKING");

        TextView accountInfo = new TextView(this);
        accountInfo.setText(business
            ? "Register your WhatsApp Business phone number."
            : "Register your WhatsApp Messenger phone number.");
        accountInfo.setTextColor(Color.LTGRAY);
        accountInfo.setTextSize(14);
        layout.addView(accountInfo);

        EditText accountNumberInput = new EditText(this);
        accountNumberInput.setSingleLine(true);
        accountNumberInput.setInputType(android.text.InputType.TYPE_CLASS_PHONE);
        accountNumberInput.setHint("Phone number with country code");
        accountNumberInput.setTextColor(Color.WHITE);
        accountNumberInput.setHintTextColor(Color.LTGRAY);
        accountNumberInput.setText(settings.getString("account_phone_number", ""));
        layout.addView(accountNumberInput);

        TextView accountStatus = new TextView(this);
        accountStatus.setText(settings.getString("account_phone_number", "").isEmpty()
            ? "No number registered yet."
            : (settings.getBoolean("account_number_confirmed", false)
                ? "User-confirmed in WhatsApp (not server-verified): "
                : "Saved locally; confirmation pending: ")
                + settings.getString("account_phone_number", ""));
        accountStatus.setTextColor(Color.rgb(50, 220, 140));
        accountStatus.setTextSize(13);
        layout.addView(accountStatus);

        Button saveAccountButton = new Button(this);
        saveAccountButton.setText("SAVE ACCOUNT NUMBER");
        saveAccountButton.setOnClickListener(v -> {
            String number = accountNumberInput.getText().toString().trim();
            if (!number.matches("[+0-9][0-9+ ]{5,19}")) {
                Toast.makeText(this, "Enter a valid phone number with country code",
                    Toast.LENGTH_LONG).show();
                return;
            }
            settings.edit()
                .putString("account_phone_number", number)
                .putBoolean("account_number_confirmed", false)
                .apply();
            accountStatus.setText("Saved locally; confirmation pending: " + number);
            Toast.makeText(this, "Account number saved", Toast.LENGTH_SHORT).show();
        });
        layout.addView(saveAccountButton);

        Button openWhatsAppButton = new Button(this);
        openWhatsAppButton.setText("OPEN " + (business ? "WHATSAPP BUSINESS" : "WHATSAPP MESSENGER"));
        openWhatsAppButton.setOnClickListener(v -> {
            String packageName = business ? "com.whatsapp.w4b" : "com.whatsapp";
            Intent launchIntent = getPackageManager().getLaunchIntentForPackage(packageName);
            if (launchIntent != null) {
                startActivity(launchIntent);
            } else {
                Toast.makeText(this, "This WhatsApp app is not installed",
                    Toast.LENGTH_LONG).show();
            }
        });
        layout.addView(openWhatsAppButton);

        Button confirmAccountButton = new Button(this);
        confirmAccountButton.setText("I CONFIRMED THIS NUMBER IN WHATSAPP");
        confirmAccountButton.setOnClickListener(v -> {
            String savedNumber = settings.getString("account_phone_number", "");
            if (savedNumber.isEmpty()) {
                Toast.makeText(this, "Save the account number first",
                    Toast.LENGTH_LONG).show();
                return;
            }
            settings.edit().putBoolean("account_number_confirmed", true).apply();
            accountStatus.setText(
                "User-confirmed in WhatsApp (not server-verified): " + savedNumber
            );
            Toast.makeText(this, "Your confirmation was saved",
                Toast.LENGTH_SHORT).show();
        });
        layout.addView(confirmAccountButton);

        addHeading("NOTIFICATION MANAGEMENT");
        addToggle("Manage message notifications", "manage_messages");
        addToggle("Manage call notifications", "manage_calls");
        addToggle("Manage group mention notifications", "manage_mentions");
        addToggle("Show message previews", "show_previews");
        addToggle("AI Auto-Reply", "ai_auto_reply");

        addHeading("LOCAL SENDER RESTRICTIONS");

        TextView restrictionInfo = new TextView(this);
        restrictionInfo.setText(
            "Add a phone number to locally dismiss identifiable private-message notifications. " +
            "This does not block messages on WhatsApp servers."
        );
        restrictionInfo.setTextColor(Color.LTGRAY);
        restrictionInfo.setTextSize(13);
        layout.addView(restrictionInfo);

        EditText restrictionInput = new EditText(this);
        restrictionInput.setSingleLine(true);
        restrictionInput.setHint("Enter phone number with country code");
        restrictionInput.setTextColor(Color.WHITE);
        restrictionInput.setHintTextColor(Color.LTGRAY);
        layout.addView(restrictionInput);

        Button addRestrictionButton = new Button(this);
        addRestrictionButton.setText("RESTRICT NUMBER");
        addRestrictionButton.setOnClickListener(v -> {
            String number = restrictionInput.getText().toString()
                .replaceAll("[^0-9]", "");

            if (number.length() < 7 || number.length() > 15) {
                restrictionStatus.setText("Enter a valid phone number (7–15 digits).");
                return;
            }

            JSONArray numbers;
            try {
                numbers = new JSONArray(
                    settings.getString("restricted_numbers", "[]")
                );
            } catch (Exception e) {
                numbers = new JSONArray();
            }

            for (int i = 0; i < numbers.length(); i++) {
                if (number.equals(numbers.optString(i).replaceAll("[^0-9]", ""))) {
                    restrictionStatus.setText("That number is already restricted.");
                    return;
                }
            }

            numbers.put(number);
            settings.edit().putString("restricted_numbers", numbers.toString()).apply();
            restrictionInput.setText("");
            restrictionStatus.setText("Number added to local restrictions.");
            refreshRestrictedNumbers();
        });
        layout.addView(addRestrictionButton);

        restrictionStatus = new TextView(this);
        restrictionStatus.setTextColor(Color.rgb(50, 220, 140));
        restrictionStatus.setPadding(0, 8, 0, 8);
        layout.addView(restrictionStatus);

        restrictedList = createSection();
        refreshRestrictedNumbers();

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
        refreshRestrictedNumbers();
    }

    private void refreshRestrictedNumbers() {
        if (restrictedList == null) return;

        restrictedList.removeAllViews();

        JSONArray numbers;
        try {
            numbers = new JSONArray(
                settings.getString("restricted_numbers", "[]")
            );
        } catch (Exception e) {
            numbers = new JSONArray();
        }

        if (numbers.length() == 0) {
            addMessageTo(restrictedList, "No locally restricted numbers.");
            return;
        }

        for (int i = 0; i < numbers.length(); i++) {
            String number = numbers.optString(i);
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);

            TextView label = new TextView(this);
            label.setText(number);
            label.setTextColor(Color.WHITE);
            label.setTextSize(15);
            label.setLayoutParams(new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1
            ));

            Button remove = new Button(this);
            remove.setText("REMOVE");
            remove.setOnClickListener(v -> {
                JSONArray updated = new JSONArray();
                JSONArray current;
                try {
                    current = new JSONArray(
                        settings.getString("restricted_numbers", "[]")
                    );
                } catch (Exception e) {
                    current = new JSONArray();
                }

                for (int j = 0; j < current.length(); j++) {
                    String savedNumber = current.optString(j);
                    if (!number.equals(savedNumber)) updated.put(savedNumber);
                }

                settings.edit().putString(
                    "restricted_numbers", updated.toString()
                ).apply();
                refreshRestrictedNumbers();
            });

            row.addView(label);
            row.addView(remove);
            restrictedList.addView(row);
        }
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

