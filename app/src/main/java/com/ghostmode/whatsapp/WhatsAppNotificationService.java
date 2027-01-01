package com.ghostmode.whatsapp;

import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.RemoteInput;
import android.app.PendingIntent;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.Bundle;
import android.util.Log;
import android.provider.ContactsContract;
import android.database.Cursor;
import android.net.Uri;

import org.json.JSONArray;
import org.json.JSONObject;

import java.net.HttpURLConnection;
import java.net.URL;
import java.io.OutputStream;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class WhatsAppNotificationService extends NotificationListenerService {

    private static final String TAG = "GhostMode";
    private static final String PREFS = "GhostModeData";
    private static final String SETTINGS = "GhostModeSettings";
    private static final String KEY_MESSAGES = "notifications";
    private static final String AI_URL =
        "http://127.0.0.1:8080/v1/chat/completions";

    private static final ExecutorService AI_EXECUTOR =
        Executors.newSingleThreadExecutor();

    @Override
    public void onListenerConnected() {
        super.onListenerConnected();
        showGhostAlert("LISTENER CONNECTED", "Ghost Mode", "Android connected to notification listener", "", "DIAGNOSTIC");
    }

    @Override
    public void onNotificationPosted(StatusBarNotification sbn) {

        if (!"com.whatsapp".equals(sbn.getPackageName()) && !"com.whatsapp.w4b".equals(sbn.getPackageName())) {
            return;
        }
        showGhostAlert("LISTENER CHECK", "Ghost Mode", "WhatsApp notification reached Ghost Mode", "", "DIAGNOSTIC");

        Notification notification = sbn.getNotification();
        Bundle extras = notification.extras;

        if (extras == null) {
            return;
        }

        String title = "Unknown sender";
        String message = "";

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

        if (message.trim().isEmpty()) {
            CharSequence bigText =
                extras.getCharSequence(Notification.EXTRA_BIG_TEXT);
            if (bigText != null) {
                message = bigText.toString();
            }
        }

        if (message.trim().isEmpty() && Build.VERSION.SDK_INT >= 24) {
            android.os.Parcelable[] rawMessages =
                extras.getParcelableArray(Notification.EXTRA_MESSAGES);

            if (rawMessages != null) {
                for (int i = rawMessages.length - 1; i >= 0; i--) {
                    if (rawMessages[i] instanceof Bundle) {
                        CharSequence text =
                            ((Bundle) rawMessages[i]).getCharSequence("text");
                        if (text != null && !text.toString().trim().isEmpty()) {
                            message = text.toString();
                            break;
                        }
                    }
                }
            }
        }


        String type = detectType(notification, title, message);

        SharedPreferences settings = getSettingsForPackage(sbn.getPackageName());

        boolean suppress;

        if ("CALL".equals(type)) {
            suppress = settings.getBoolean("manage_calls", false);
        } else if ("MENTION".equals(type)) {
            suppress = settings.getBoolean("manage_mentions", false);
        } else {
            suppress = settings.getBoolean("manage_messages", false);
        }

        boolean hasGroupFlag =
            Build.VERSION.SDK_INT >= 24
                && extras.containsKey(
                    Notification.EXTRA_IS_GROUP_CONVERSATION
                );

        CharSequence conversationTitle =
            Build.VERSION.SDK_INT >= 24
                ? extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)
                : null;

        boolean hasConversationTitle =
            conversationTitle != null
                && !conversationTitle.toString().trim().isEmpty();

        boolean isGroupConversation =
            (hasGroupFlag && extras.getBoolean(
                Notification.EXTRA_IS_GROUP_CONVERSATION, false
            )) || (!hasGroupFlag && hasConversationTitle);

        boolean isPrivateConversation =
            hasGroupFlag
                ? !isGroupConversation
                : !hasConversationTitle
                    && !title.trim().isEmpty()
                    && !"New message".equalsIgnoreCase(title.trim());

        String phone = "";
        String contactStatus = isGroupConversation
            ? "GROUP CHAT"
            : "UNAVAILABLE";

        if (!isGroupConversation && looksLikePhoneNumber(title)) {
            phone = title;
            contactStatus = getContactStatus(phone);
        }

        boolean isRestricted = "MESSAGE".equals(type)
            && isPrivateConversation
            && !isGroupConversation
            && looksLikePhoneNumber(title)
            && isRestrictedNumber(settings, title);

        if ("MESSAGE".equals(type)) {
            suppress = "UNKNOWN NUMBER".equals(contactStatus)
                && settings.getBoolean("manage_messages", false);
        }

        String time = new SimpleDateFormat(
            "yyyy-MM-dd HH:mm:ss",
            Locale.getDefault()
        ).format(new Date());

        saveNotification(
            title, message, type, phone, contactStatus, time,
            sbn.getPackageName()
        );

        if (!"MESSAGE".equals(type)
                || "UNKNOWN NUMBER".equals(contactStatus)) {
            showGhostAlert(type, title, message, phone, contactStatus);
        }

        if (isRestricted) {
            suppress = true;
            Log.d(TAG, "Locally restricted sender notification detected.");
        }

        if (suppress && sbn.isClearable()) {
            cancelNotification(sbn.getKey());
            Log.d(TAG, "Notification dismissed: " + type);
        }

        if ("MESSAGE".equals(type)
                && settings.getBoolean("ai_auto_reply", false)) {
            StringBuilder diagnostic = new StringBuilder();
            diagnostic.append("Group flag: ").append(hasGroupFlag)
                .append(" | Is group: ").append(isGroupConversation);

            Notification.Action[] debugActions = notification.actions;
            diagnostic.append(" | Action count: ")
                .append(debugActions == null ? 0 : debugActions.length);

            if (debugActions != null) {
                for (int i = 0; i < debugActions.length; i++) {
                    Notification.Action a = debugActions[i];
                    if (a == null) continue;

                    RemoteInput[] inputs = a.getRemoteInputs();
                    diagnostic.append(" | A").append(i)
                        .append(": ").append(a.title)
                        .append(", intent=").append(a.actionIntent != null)
                        .append(", inputs=").append(inputs == null ? 0 : inputs.length);

                    if (inputs != null) {
                        for (RemoteInput input : inputs) {
                            if (input != null) {
                                diagnostic.append(", freeForm=")
                                    .append(input.getAllowFreeFormInput());
                            }
                        }
                    }
                }
            }

            diagnostic.append(" | Reply action: ")
                .append(findReplyActionForMessage(sbn, title, message, isGroupConversation) != null);
            showGhostAlert(
                "EMOJI CHECK", title, diagnostic.toString(), "", "DIAGNOSTIC"
            );
        }

        // Emoji only replies to explicitly identified private messages.
        if ("MESSAGE".equals(type)
                && isPrivateConversation
                && !isRestricted
                && settings.getBoolean("ai_auto_reply", false)
                && !message.trim().isEmpty()) {

            Notification.Action replyAction =
                findReplyActionForMessage(sbn, title, message, isGroupConversation);

            final String sender = title;
            final String incomingMessage = message;
            final String fingerprint =
                sbn.getPackageName() + "|"
                + sender.trim().toLowerCase(Locale.ROOT) + "|"
                + incomingMessage.trim().replaceAll("\\s+", " ")
                    .toLowerCase(Locale.ROOT);

            AI_EXECUTOR.execute(() ->
                generateAndSendReply(
                    replyAction, sender, incomingMessage,
                    fingerprint, sbn.getPackageName()
                )
            );
        }
    }

    private SharedPreferences getSettingsForPackage(String whatsappPackage) {
        String file = "com.whatsapp.w4b".equals(whatsappPackage)
            ? "GhostModeBusinessSettings"
            : SETTINGS;
        return getSharedPreferences(file, MODE_PRIVATE);
    }

    private SharedPreferences getDataForPackage(String whatsappPackage) {
        String file = "com.whatsapp.w4b".equals(whatsappPackage)
            ? "GhostModeBusinessData"
            : PREFS;
        return getSharedPreferences(file, MODE_PRIVATE);
    }

    private Notification.Action findReplyActionForMessage(
        StatusBarNotification posted,
        String sender,
        String message,
        boolean isGroup
    ) {
        if (isGroup) return null;

        Notification.Action direct = findReplyAction(posted.getNotification());
        if (direct != null) return direct;

        try {
            StatusBarNotification[] active = getActiveNotifications();
            if (active == null) return null;

            for (StatusBarNotification candidate : active) {
                if (candidate == null ||
                    !posted.getPackageName().equals(candidate.getPackageName())) continue;

                Notification n = candidate.getNotification();
                if (n == null || n.extras == null) continue;

                Bundle extras = n.extras;
                CharSequence t = extras.getCharSequence(Notification.EXTRA_TITLE);
                CharSequence m = extras.getCharSequence(Notification.EXTRA_TEXT);

                if (t == null || m == null ||
                    !sender.equals(t.toString()) ||
                    !message.equals(m.toString())) continue;

                boolean hasFlag = Build.VERSION.SDK_INT >= 24 &&
                    extras.containsKey(Notification.EXTRA_IS_GROUP_CONVERSATION);

                CharSequence conversationTitle = Build.VERSION.SDK_INT >= 24
                    ? extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE) : null;

                boolean hasConversationTitle = conversationTitle != null &&
                    !conversationTitle.toString().trim().isEmpty();

                boolean group = (hasFlag &&
                    extras.getBoolean(Notification.EXTRA_IS_GROUP_CONVERSATION, false))
                    || (!hasFlag && hasConversationTitle);

                if (group) continue;

                Notification.Action found = findReplyAction(n);
                if (found != null) return found;
            }
        } catch (Exception e) {
            Log.e(TAG, "Active notification search failed.", e);
        }

        return null;
    }

    private Notification.Action findReplyAction(
        Notification notification
    ) {
        Notification.Action[] actions = notification.actions;

        Log.d(TAG, "ACTION INSPECT: action count="
            + (actions == null ? "null" : actions.length));

        if (actions == null) {
            return null;
        }

        for (int i = 0; i < actions.length; i++) {
            Notification.Action action = actions[i];

            if (action == null) {
                Log.d(TAG, "ACTION INSPECT: action " + i + " is null");
                continue;
            }

            RemoteInput[] inputs = action.getRemoteInputs();

            Log.d(TAG, "ACTION INSPECT: action " + i
                + " title=" + action.title
                + " intent=" + (action.actionIntent != null)
                + " remoteInputs=" + (inputs == null ? "null" : inputs.length));

            if (action.actionIntent == null || inputs == null) {
                continue;
            }

            for (RemoteInput input : inputs) {
                if (input != null) {
                    Log.d(TAG, "ACTION INSPECT: input key="
                        + input.getResultKey()
                        + " freeForm=" + input.getAllowFreeFormInput());

                    Log.d(TAG, "Emoji found a WhatsApp reply input.");
                    return action;
                }
            }
        }

        return null;
    }

    private void generateAndSendReply(
        Notification.Action action,
        String sender,
        String incomingMessage,
        String fingerprint,
        String whatsappPackage
    ) {
        SharedPreferences prefs = getSettingsForPackage(whatsappPackage);

        String previous = prefs.getString(
            "last_ai_reply_fingerprint", ""
        );

        long previousTime = prefs.getLong(
            "last_ai_reply_time", 0
        );

        long now = System.currentTimeMillis();

        if (fingerprint.equals(previous)
                && now - previousTime < 30000) {
            Log.d(TAG, "Duplicate AI reply skipped.");
            return;
        }

        try {
            Log.d(TAG, "EMOJI: Starting AI request.");
            String reply = requestAIReply(sender, incomingMessage, whatsappPackage);

            if (reply == null || reply.trim().isEmpty()) {
                Log.e(TAG, "Emoji returned an empty reply.");
                return;
            }

            reply = reply.trim();
            Log.d(TAG, "EMOJI: AI response received.");

            // Preferred method: WhatsApp notification RemoteInput.
            if (action != null && action.actionIntent != null) {
                RemoteInput[] remoteInputs = action.getRemoteInputs();

                if (remoteInputs != null && remoteInputs.length > 0) {
                    Bundle results = new Bundle();
                    boolean added = false;

                    for (RemoteInput input : remoteInputs) {
                        if (input != null && input.getAllowFreeFormInput()) {
                            results.putCharSequence(
                                input.getResultKey(), reply
                            );
                            added = true;
                        }
                    }

                    if (added) {
                        android.content.Intent fillInIntent =
                            new android.content.Intent();

                        RemoteInput.addResultsToIntent(
                            remoteInputs, fillInIntent, results
                        );

                        try {
                            Log.d(TAG, "EMOJI: Sending through RemoteInput.");
                            action.actionIntent.send(
                                this, 0, fillInIntent
                            );

                            prefs.edit()
                                .putString("last_ai_reply_fingerprint", fingerprint)
                                .putLong("last_ai_reply_time", System.currentTimeMillis())
                                .apply();

                            Log.d(TAG, "Emoji WhatsApp reply sent.");
                            return;

                        } catch (Exception sendError) {
                            Log.e(TAG,
                                "RemoteInput failed; trying Accessibility queue.",
                                sendError);
                        }
                    }
                }
            }

            // Fallback: queue the reply for Emoji Accessibility.
            synchronized (prefs) {
                String queued = prefs.getString("pending_ai_replies", "[]");
                org.json.JSONArray queue =
                    new org.json.JSONArray(queued);

                boolean alreadyQueued = false;

                for (int i = 0; i < queue.length(); i++) {
                    org.json.JSONObject item = queue.optJSONObject(i);
                    if (item != null &&
                            fingerprint.equals(item.optString("fingerprint"))) {
                        alreadyQueued = true;
                        break;
                    }
                }

                if (!alreadyQueued) {
                    org.json.JSONObject item = new org.json.JSONObject();
                    item.put("sender", sender);
                    item.put("message", incomingMessage);
                    item.put("reply", reply);
                    item.put("fingerprint", fingerprint);
                    item.put("package", whatsappPackage);
                    item.put("created", System.currentTimeMillis());

                    queue.put(item);

                    prefs.edit()
                        .putString("pending_ai_replies", queue.toString())
                        .apply();

                    Log.d(TAG, "EMOJI: Reply queued for Accessibility.");
                } else {
                    Log.d(TAG, "Emoji reply already queued.");
                }
            }

        } catch (Exception e) {
            Log.e(TAG, "Emoji auto-reply failed", e);
        }
    }

    private String requestAIReply(
        String sender,
        String incomingMessage,
        String whatsappPackage
    ) throws Exception {

        HttpURLConnection connection = null;

        try {
            URL url = new URL(AI_URL);
            connection = (HttpURLConnection) url.openConnection();

            connection.setRequestMethod("POST");
            connection.setConnectTimeout(10000);
            connection.setReadTimeout(45000);
            connection.setDoOutput(true);
            connection.setRequestProperty(
                "Content-Type", "application/json"
            );

            JSONObject systemMessage = new JSONObject();
            systemMessage.put("role", "system");
            systemMessage.put(
                "content",
                "You are Emoji, a helpful and natural WhatsApp assistant. " +
                "Answer the sender's actual question directly and thoughtfully. " +
                "Use the recent conversation to understand follow-up questions. " +
                "When helping with a novel, give useful creative and writing advice. " +
                "Be friendly, clear and conversational. Match the sender's language. " +
                "Avoid generic greetings when a direct answer is needed. " +
                "Do not invent personal facts or claim to be the phone owner. " +
                "Do not add emojis unless they genuinely fit the reply."
            );

            JSONArray messages = new JSONArray();
            messages.put(systemMessage);

            SharedPreferences historyPrefs =
                getSettingsForPackage(whatsappPackage);

            String historyKey = "emoji_history_" +
                Integer.toHexString(
                    sender.trim().toLowerCase(Locale.ROOT).hashCode()
                );

            JSONArray history;
            try {
                history = new JSONArray(
                    historyPrefs.getString(historyKey, "[]")
                );
            } catch (Exception historyError) {
                history = new JSONArray();
            }

            // Keep only the latest three exchanges (six messages).
            int firstMessage = Math.max(0, history.length() - 6);
            for (int i = firstMessage; i < history.length(); i++) {
                JSONObject oldMessage = history.optJSONObject(i);
                if (oldMessage != null) {
                    messages.put(oldMessage);
                }
            }

            JSONObject userMessage = new JSONObject();
            userMessage.put("role", "user");
            userMessage.put("content", incomingMessage);
            messages.put(userMessage);

            JSONObject request = new JSONObject();
            request.put("model", "Qwen2.5-0.5B-Instruct");
            request.put("messages", messages);
            request.put("max_tokens", 180);
            request.put("temperature", 0.6);

            byte[] body = request.toString().getBytes(
                StandardCharsets.UTF_8
            );

            try (OutputStream output = connection.getOutputStream()) {
                output.write(body);
            }

            int status = connection.getResponseCode();

            if (status < 200 || status >= 300) {
                Log.e(TAG, "Local AI HTTP error: " + status);
                return null;
            }

            StringBuilder response = new StringBuilder();

            try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(
                    connection.getInputStream(),
                    StandardCharsets.UTF_8
                )
            )) {
                String line;
                while ((line = reader.readLine()) != null) {
                    response.append(line);
                }
            }

            JSONObject result =
                new JSONObject(response.toString());

            JSONArray choices = result.getJSONArray("choices");

            if (choices.length() == 0) {
                return null;
            }

            String reply = choices.getJSONObject(0)
                .getJSONObject("message")
                .optString("content", "").trim();

            if (!reply.isEmpty()) {
                // Save this exchange for the next message from this contact.
                history.put(userMessage);

                JSONObject assistantMessage = new JSONObject();
                assistantMessage.put("role", "assistant");
                assistantMessage.put("content", reply);
                history.put(assistantMessage);

                JSONArray recentHistory = new JSONArray();
                int keepFrom = Math.max(0, history.length() - 6);

                for (int i = keepFrom; i < history.length(); i++) {
                    recentHistory.put(history.get(i));
                }

                historyPrefs.edit()
                    .putString(historyKey, recentHistory.toString())
                    .apply();
            }

            return reply;

        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    private String detectType(
        Notification notification,
        String title,
        String message
    ) {
        if (Notification.CATEGORY_CALL.equals(notification.category)
                || isCallNotification(title, message)) {
            return "CALL";
        }

        if (isMentionNotification(title, message)) {
            return "MENTION";
        }

        return "MESSAGE";
    }

    private void saveNotification(
        String sender,
        String message,
        String type,
        String phone,
        String contactStatus,
        String time,
        String whatsappPackage
    ) {
        SharedPreferences prefs = getDataForPackage(whatsappPackage);

        try {
            JSONArray notifications = new JSONArray(
                prefs.getString(KEY_MESSAGES, "[]")
            );

            JSONObject item = new JSONObject();
            item.put("sender", sender);
            item.put("message", message);
            item.put("type", type);
            item.put("phone", phone);
            item.put("contactStatus", contactStatus);
            item.put("time", time);

            notifications.put(item);

            JSONArray saved = new JSONArray();
            int start = Math.max(0, notifications.length() - 100);

            for (int i = start; i < notifications.length(); i++) {
                saved.put(notifications.getJSONObject(i));
            }

            prefs.edit()
                .putString(KEY_MESSAGES, saved.toString())
                .apply();

            Log.d(TAG, "Saved notification: " + type);

        } catch (Exception e) {
            Log.e(TAG, "Could not save notification", e);
        }
    }

    private String normalizePhoneNumber(String value) {
        return value == null ? "" : value.replaceAll("[^0-9]", "");
    }

    private boolean isRestrictedNumber(
        SharedPreferences settings,
        String phone
    ) {
        String target = normalizePhoneNumber(phone);
        if (target.isEmpty()) return false;

        try {
            JSONArray numbers = new JSONArray(
                settings.getString("restricted_numbers", "[]")
            );

            for (int i = 0; i < numbers.length(); i++) {
                if (target.equals(normalizePhoneNumber(numbers.optString(i)))) {
                    return true;
                }
            }
        } catch (Exception e) {
            Log.e(TAG, "Could not read restricted numbers", e);
        }

        return false;
    }

    private boolean looksLikePhoneNumber(String value) {
        if (value == null) {
            return false;
        }

        String digits = value.replaceAll("[^0-9]", "");
        return digits.length() >= 7 && digits.length() <= 15;
    }

    private String getContactStatus(String phone) {
        try {
            Uri lookupUri = Uri.withAppendedPath(
                ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
                Uri.encode(phone)
            );

            try (Cursor cursor = getContentResolver().query(
                lookupUri,
                new String[]{ContactsContract.PhoneLookup._ID},
                null, null, null
            )) {
                if (cursor == null) {
                    return "UNAVAILABLE";
                }

                return cursor.moveToFirst()
                    ? "SAVED CONTACT"
                    : "UNKNOWN NUMBER";
            }
        } catch (Exception e) {
            Log.e(TAG, "Contact lookup failed", e);
            return "UNAVAILABLE";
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

    private void showGhostAlert(
        String type,
        String sender,
        String message,
        String phone,
        String contactStatus
    ) {
        try {
            String channelId = "ghost_alerts";

            NotificationManager manager =
                (NotificationManager) getSystemService(
                    Context.NOTIFICATION_SERVICE
                );

            if (Build.VERSION.SDK_INT >= 26) {
                NotificationChannel channel =
                    new NotificationChannel(
                        channelId,
                        "Ghost Mode Alerts",
                        NotificationManager.IMPORTANCE_DEFAULT
                    );

                manager.createNotificationChannel(channel);
            }

            Notification.Builder builder;

            if (Build.VERSION.SDK_INT >= 26) {
                builder = new Notification.Builder(this, channelId);
            } else {
                builder = new Notification.Builder(this);
                builder.setPriority(Notification.PRIORITY_DEFAULT);
            }

            String alertMessage = message.isEmpty()
                ? "New WhatsApp activity detected"
                : message;

            Notification alert = builder
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle(
                    "UNKNOWN NUMBER".equals(contactStatus)
                        ? ("CALL".equals(type)
                            ? "UNKNOWN NUMBER CALL"
                            : "UNKNOWN NUMBER MESSAGE")
                        : "WhatsApp " + type + ": " + sender
                )
                .setContentText(
                    "UNKNOWN NUMBER".equals(contactStatus)
                        ? ("Unknown number: " +
                            (phone.isEmpty() ? sender : phone))
                        : alertMessage
                )
                .setAutoCancel(true)
                .build();

            manager.notify(
                (int) (System.currentTimeMillis() & 0x7fffffff),
                alert
            );

        } catch (Exception e) {
            Log.e(TAG, "Could not show Ghost Mode alert", e);
        }
    }
}
