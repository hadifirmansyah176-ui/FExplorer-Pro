package com.abangr.apphider;

import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;

public class NotifService extends NotificationListenerService {
    private Prefs prefs;
    @Override public void onNotificationPosted(StatusBarNotification sbn) {
        if (prefs == null) prefs = new Prefs(this);
        String p = sbn.getPackageName();
        if (prefs.in("notif", p) || prefs.in("hidden", p)) {
            try { cancelNotification(sbn.getKey()); } catch (Exception ignored) { }
        }
    }
}
