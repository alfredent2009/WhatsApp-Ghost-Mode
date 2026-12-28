package com.ghostmode.whatsapp;

import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import android.util.Log;

public class WhatsAppNotificationService extends NotificationListenerService {

    private static final String TAG = "GhostMode";

    @Override
    public void onNotificationPosted(StatusBarNotification sbn) {
        if ("com.whatsapp".equals(sbn.getPackageName())) {
            Log.d(TAG, "WhatsApp notification detected");
        }
    }

    @Override
    public void onNotificationRemoved(StatusBarNotification sbn) {
        if ("com.whatsapp".equals(sbn.getPackageName())) {
            Log.d(TAG, "WhatsApp notification removed");
        }
    }
}
