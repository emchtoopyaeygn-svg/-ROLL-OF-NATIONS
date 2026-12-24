package com.maymi.keyboard;

import android.app.Notification;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import android.os.Bundle;
import android.text.TextUtils;

/** Reads OTP-bearing message notifications when HyperOS suppresses background SMS broadcasts. */
public final class MayMiNotificationOtpService extends NotificationListenerService {
    @Override public void onNotificationPosted(StatusBarNotification sbn){
        if(sbn==null||sbn.getNotification()==null)return;
        try{
            Notification notification=sbn.getNotification();
            Bundle extras=notification.extras;
            if(extras==null)return;
            CharSequence title=extras.getCharSequence(Notification.EXTRA_TITLE);
            CharSequence text=extras.getCharSequence(Notification.EXTRA_BIG_TEXT);
            if(TextUtils.isEmpty(text))text=extras.getCharSequence(Notification.EXTRA_TEXT);
            if(TextUtils.isEmpty(text)){
                CharSequence[] lines=extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES);
                if(lines!=null)text=TextUtils.join(" ",lines);
            }
            String code=OtpCodeParser.extract(title==null?"":title.toString(),text==null?"":text.toString());
            if(code!=null)SmsOtpStore.save(getApplicationContext(),code,System.currentTimeMillis());
        }catch(Throwable ignored){
            // Notification content can vary by app and Android version.
        }
    }
}
