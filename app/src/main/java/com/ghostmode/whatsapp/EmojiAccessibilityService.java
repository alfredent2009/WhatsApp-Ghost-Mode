package com.ghostmode.whatsapp;

import android.accessibilityservice.AccessibilityService;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.os.Bundle;
import android.util.Log;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.List;

public class EmojiAccessibilityService extends AccessibilityService {

    private static final String TAG = "EmojiAccessibility";
    private static final String SETTINGS = "GhostModeSettings";

    private boolean processing = false;

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        if (event == null || event.getPackageName() == null) return;

        String pkg = event.getPackageName().toString();

        if (!pkg.equals("com.whatsapp")
                && !pkg.equals("com.whatsapp.w4b")) return;

        if (processing) return;

        SharedPreferences prefs =
            getSharedPreferences(SETTINGS, MODE_PRIVATE);

        String queued = prefs.getString("pending_ai_replies", "[]");

        try {
            JSONArray queue = new JSONArray(queued);
            if (queue.length() == 0) return;

            AccessibilityNodeInfo root = getRootInActiveWindow();
            if (root == null) return;

            processing = true;

            try {
                for (int i = 0; i < queue.length(); i++) {
                    JSONObject item = queue.optJSONObject(i);
                    if (item == null) continue;

                    if (!pkg.equals(item.optString("package"))) continue;

                    String sender = item.optString("sender");
                    String reply = item.optString("reply");
                    String fingerprint = item.optString("fingerprint");

                    if (sender.isEmpty() || reply.isEmpty()
                            || fingerprint.isEmpty()) continue;

                    if (!sendToVerifiedChat(
                            root, pkg, sender, reply)) continue;

                    prefs.edit()
                        .putString(
                            "last_ai_reply_fingerprint", fingerprint)
                        .putLong(
                            "last_ai_reply_time",
                            System.currentTimeMillis())
                        .apply();

                    JSONArray updated = new JSONArray();

                    for (int j = 0; j < queue.length(); j++) {
                        if (j != i) {
                            updated.put(queue.get(j));
                        }
                    }

                    prefs.edit()
                        .putString(
                            "pending_ai_replies", updated.toString())
                        .apply();

                    Log.d(TAG, "Emoji Accessibility reply sent to " + sender);
                    break;
                }
            } finally {
                processing = false;
            }

        } catch (Exception e) {
            processing = false;
            Log.e(TAG, "Pending reply processing failed.", e);
        }
    }

    private boolean sendToVerifiedChat(
            AccessibilityNodeInfo root,
            String pkg,
            String sender,
            String reply) {

        try {
            // Verify the exact conversation title.
            List<AccessibilityNodeInfo> titles =
                root.findAccessibilityNodeInfosByViewId(
                    pkg + ":id/conversation_contact_name");

            if (titles == null || titles.isEmpty()) {
                Log.d(TAG, "Conversation title unavailable; not sending.");
                return false;
            }

            boolean verified = false;

            for (AccessibilityNodeInfo title : titles) {
                if (title != null && title.getText() != null
                        && sender.equals(title.getText().toString().trim())) {
                    verified = true;
                    break;
                }
            }

            if (!verified) {
                Log.d(TAG, "Chat title does not match sender; not sending.");
                return false;
            }

            // Locate WhatsApp's message composer.
            List<AccessibilityNodeInfo> composers =
                root.findAccessibilityNodeInfosByViewId(
                    pkg + ":id/entry");

            if (composers == null || composers.isEmpty()) {
                Log.d(TAG, "Message composer unavailable.");
                return false;
            }

            AccessibilityNodeInfo composer = null;

            for (AccessibilityNodeInfo node : composers) {
                if (node != null && node.isEditable()) {
                    composer = node;
                    break;
                }
            }

            if (composer == null) {
                Log.d(TAG, "Editable composer not found.");
                return false;
            }

            Bundle text = new Bundle();
            text.putCharSequence(
                AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,
                reply);

            if (!composer.performAction(
                    AccessibilityNodeInfo.ACTION_SET_TEXT, text)) {
                Log.e(TAG, "Could not enter Emoji reply.");
                return false;
            }

            // Locate and click WhatsApp's send button.
            List<AccessibilityNodeInfo> buttons =
                root.findAccessibilityNodeInfosByViewId(
                    pkg + ":id/send");

            if (buttons == null || buttons.isEmpty()) {
                Log.d(TAG, "Send button unavailable; reply remains queued.");
                return false;
            }

            for (AccessibilityNodeInfo button : buttons) {
                if (button != null && button.isEnabled()
                        && button.performAction(
                            AccessibilityNodeInfo.ACTION_CLICK)) {
                    return true;
                }
            }

            Log.e(TAG, "Could not activate WhatsApp send button.");
            return false;

        } catch (Exception e) {
            Log.e(TAG, "Verified chat sending failed.", e);
            return false;
        }
    }

    @Override
    public void onInterrupt() {
        Log.d(TAG, "Emoji Accessibility interrupted.");
    }
}
