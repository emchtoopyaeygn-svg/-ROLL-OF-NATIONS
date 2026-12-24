package com.maymi.keyboard;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.provider.Telephony;
import android.telephony.SmsMessage;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class SmsOtpReceiver extends BroadcastReceiver {
    private static final Pattern CODE_PATTERN=Pattern.compile("(?<!\\\\d)(\\\\d{4,8})(?!\\\\d)");
    private static final Pattern KEYWORD_PATTERN=Pattern.compile(
            "(otp|\\\\bcode\\\\b|verification|\\\\bpin\\\\b|verify|ကုဒ်|လျှို့ဝှက်နံပါတ်|kbz|wave|\\\\bcb\\\\b|aya|uab|mytel|atom|mpt|ooredoo)",
            Pattern.CASE_INSENSITIVE|Pattern.UNICODE_CASE);
    @Override public void onReceive(Context context,Intent intent){
        if(intent==null||!Telephony.Sms.Intents.SMS_RECEIVED_ACTION.equals(intent.getAction()))return;
        try{
            Bundle extras=intent.getExtras();if(extras==null)return;
            Object[] pdus=(Object[])extras.get("pdus");if(pdus==null||pdus.length==0)return;
            String format=extras.getString("format");
            StringBuilder body=new StringBuilder();
            for(Object item:pdus){
                if(!(item instanceof byte[]))continue;
                SmsMessage message;
                if(android.os.Build.VERSION.SDK_INT>=23)message=SmsMessage.createFromPdu((byte[])item,format);
                else message=SmsMessage.createFromPdu((byte[])item);
                if(message!=null&&message.getMessageBody()!=null)body.append(message.getMessageBody()).append(' ');
            }
            String message=body.toString();
            if(!KEYWORD_PATTERN.matcher(message).find())return;
            Matcher matcher=CODE_PATTERN.matcher(message);
            if(matcher.find())SmsOtpStore.save(context,matcher.group(1),System.currentTimeMillis());
        }catch(Throwable ignored){
            // Ignore malformed or unsupported carrier PDUs; never crash the telephony process.
        }
    }
}
