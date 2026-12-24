package com.maymi.keyboard;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.provider.Telephony;
import android.telephony.SmsMessage;
import android.util.Log;

public final class SmsOtpReceiver extends BroadcastReceiver {
    private static final String TAG = "MayMiOtp";

    @Override
    public void onReceive(Context context, Intent intent) {
        if (context == null || intent == null || !Telephony.Sms.Intents.SMS_RECEIVED_ACTION.equals(intent.getAction())) {
            return;
        }
        try {
            Bundle extras = intent.getExtras();
            if (extras == null) return;
            Object[] pdus = (Object[]) extras.get("pdus");
            if (pdus == null || pdus.length == 0) return;
            String format = extras.getString("format");

            StringBuilder sender = new StringBuilder();
            StringBuilder body = new StringBuilder();
            for (Object item : pdus) {
                if (!(item instanceof byte[])) continue;
                SmsMessage message = Build.VERSION.SDK_INT >= 23
                        ? SmsMessage.createFromPdu((byte[]) item, format)
                        : SmsMessage.createFromPdu((byte[]) item);
                if (message != null) {
                    if (sender.length() == 0 && message.getDisplayOriginatingAddress() != null) {
                        sender.append(message.getDisplayOriginatingAddress());
                    }
                    if (message.getMessageBody() != null) {
                        body.append(message.getMessageBody()).append(' ');
                    }
                }
            }

            String code = OtpCodeParser.extract(sender.toString(), body.toString());
            if (code != null) {
                long receivedAt = System.currentTimeMillis();
                SmsOtpStore.save(context, code, receivedAt);
                MayMiImeService.notifyOtpUpdated(code);
            }
        } catch (Exception e) {
            Log.w(TAG, "Failed to parse incoming SMS PDU", e);
        }
    }
}
