package com.ghostmode.whatsapp;


import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;
import android.os.Bundle;
import android.content.SharedPreferences;
import android.util.Log;
import android.provider.ContactsContract;
import android.database.Cursor;
import android.net.Uri;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class WhatsAppNotificationService extends NotificationListenerService {

    private static final String TAG = "GhostMode";
    private static final String PREFS = "GhostModeData";
    private static final String SETTINGS = "GhostModeSettings";
    private static final String KEY_MESSAGES = "notifications";

    @Override
    public void onNotificationPosted(StatusBarNotification sbn) {

        if (!"com.whatsapp".equals(sbn.getPackageName())) {
            return;
        }

        Notification notification = sbn.getNotification();
        Bundle extras = notification.extras;

        String title = "Unknown sender";
        String message = "";

        if (extras != null) {
            CharSequence extractedTitle =
                extras.getCharSequence(Notification.EXTRA_TITLE);

            CharSequence extractedText =
                extras.getCharSequence(Notification.EXTRA_TEXT);

            if (extractedTitle != null) {
                title = extractedTitle.toString();
            }

            if (extractedText != null) {
                message = extractedText.toString();
            }
        }

        String type = "MESSAGE";

        if (Notification.CATEGORY_CALL.equals(notification.category)
                || isCallNotification(title, message)) {
            type = "CALL";
        } else if (isMentionNotification(title, message)) {
            type = "MENTION";
        }

        SharedPreferences settings = getSharedPreferences(
            SETTINGS, MODE_PRIVATE
        );

        boolean suppress;

        if ("CALL".equals(type)) {
            suppress = settings.getBoolean("manage_calls", false);
        } else if ("MENTION".equals(type)) {
            suppress = settings.getBoolean("manage_mentions", false);
        } else {
            suppress = settings.getBoolean("manage_messages", false);
        }

        String phone = "";
        String contactStatus = "UNAVAILABLE";

        if (looksLikePhoneNumber(title)) {
            phone = title;

            contactStatus = isSavedContact(phone)
                ? "SAVED CONTACT"
                : "UNKNOWN NUMBER";
        }

        String time = new SimpleDateFormat(
            "yyyy-MM-dd HH:mm:ss",
            Locale.getDefault()
        ).format(new Date());

        SharedPreferences prefs = getSharedPreferences(
            PREFS, MODE_PRIVATE
        );

        try {
            JSONArray notifications = new JSONArray(
                prefs.getString(KEY_MESSAGES, "[]")
            );

            JSONObject item = new JSONObject();
            item.put("sender", title);
            item.put("message", message);
            item.put("time", time);
            item.put("type", type);
            item.put("phone", phone);
            item.put("contactStatus", contactStatus);

            notifications.put(item);

            JSONArray saved = new JSONArray();

            int start = Math.max(0, notifications.length() - 100);

            for (int i = start; i < notifications.length(); i++) {
                saved.put(notifications.getJSONObject(i));
            }

            prefs.edit()
                .putString(KEY_MESSAGES, saved.toString())
                .apply();

            Log.d(TAG, "Saved WhatsApp notification: " + type);
            showGhostAlert(type, title, message);

            if (suppress) {
                cancelNotification(sbn.getKey());
                Log.d(TAG, "Notification dismissed: " + type);
            }

        } catch (Exception e) {
            Log.e(TAG, "Notification processing error", e);
        }
    }

    private boolean looksLikePhoneNumber(String value) {

        if (value == null) {
            return false;
        }

        String digits = value.replaceAll("[^0-9]", "");

        return digits.length() >= 7 && digits.length() <= 15;
    }

    private boolean isSavedContact(String phone) {

        try {
            Uri lookupUri = Uri.withAppendedPath(
                ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
                Uri.encode(phone)
            );

            try (Cursor cursor = getContentResolver().query(
                lookupUri,
                new String[]{ContactsContract.PhoneLookup._ID},
                null,
                null,
                null
            )) {
                return cursor != null && cursor.moveToFirst();
            }

        } catch (Exception e) {
            Log.e(TAG, "Contact lookup failed", e);
            return false;
        }
    }

    private boolean isCallNotification(String title, String message) {

        String content = (title + " " + message)
            .toLowerCase(Locale.ROOT);

        return content.contains("incoming call")
            || content.contains("missed call")
            || content.contains("voice call")
            || content.contains("video call")
            || content.contains("calling");
    }

    private boolean isMentionNotification(String title, String message) {

        String content = (title + " " + message)
            .toLowerCase(Locale.ROOT);

        return content.contains("mentioned you")
            || content.contains("mentioned you in")
            || content.contains("@");
    }

    private void showGhostAlert(String type, String sender, String message) {
        String channelId = "ghost_alerts";

        NotificationManager manager =
            (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);

        NotificationChannel channel = new NotificationChannel(
            channelId, "Ghost Mode Alerts",
            NotificationManager.IMPORTANCE_DEFAULT
        );
        manager.createNotificationChannel(channel);

        Notification alert = new Notification.Builder(this, channelId)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("WhatsApp " + type + ": " + sender)
            .setContentText(message.isEmpty() ? "New WhatsApp activity detected" : message)
            .setAutoCancel(true)
            .build();

        manager.notify((int) System.currentTimeMillis(), alert);
    }

}
