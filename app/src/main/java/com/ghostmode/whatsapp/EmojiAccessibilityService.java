package com.ghostmode.whatsapp;

import android.accessibilityservice.AccessibilityService;
import android.view.accessibility.AccessibilityEvent;
import android.util.Log;

public class EmojiAccessibilityService extends AccessibilityService {

    private static final String TAG = "EmojiAccessibility";

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        if (event == null) return;

        CharSequence packageName = event.getPackageName();

        if (packageName != null) {
            Log.d(TAG, "WhatsApp interface event: " + packageName);
        }
    }

    @Override
    public void onInterrupt() {
        Log.d(TAG, "Emoji Accessibility interrupted.");
    }
}
