package com.maymi.keyboard;

import android.app.Notification;
import android.os.Bundle;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import android.text.TextUtils;
import android.util.Log;

/** Reads OTP-bearing message notifications when HyperOS suppresses background SMS broadcasts. */
public final class MayMiNotificationOtpService extends NotificationListenerService {
    private static final String TAG = "MayMiOtp";

    @Override
    public void onNotificationPosted(StatusBarNotification sbn) {
        if (sbn == null || sbn.getNotification() == null) return;
        try {
            Notification notification = sbn.getNotification();
            if ((notification.flags & Notification.FLAG_GROUP_SUMMARY) != 0) return;

            Bundle extras = notification.extras;
            if (extras == null) return;

            CharSequence title = extras.getCharSequence(Notification.EXTRA_TITLE);
            CharSequence text = extras.getCharSequence(Notification.EXTRA_BIG_TEXT);
            if (TextUtils.isEmpty(text)) {
                text = extras.getCharSequence(Notification.EXTRA_TEXT);
            }
            if (TextUtils.isEmpty(text)) {
                CharSequence[] lines = extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES);
                if (lines != null) {
                    text = TextUtils.join(" ", lines);
                }
            }

            String code = OtpCodeParser.extract(
                    title == null ? "" : title.toString(),
                    text == null ? "" : text.toString()
            );
            if (code != null) {
                SmsOtpStore.save(getApplicationContext(), code, System.currentTimeMillis());
                MayMiImeService.notifyOtpUpdated(code);
            }
        } catch (Exception e) {
            Log.w(TAG, "Failed to parse OTP from notification", e);
        }
    }
}
