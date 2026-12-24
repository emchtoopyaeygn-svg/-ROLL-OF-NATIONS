package com.maymi.keyboard;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.provider.Telephony;
import android.telephony.SmsMessage;

public final class SmsOtpReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context context,Intent intent){
        if(intent==null||!Telephony.Sms.Intents.SMS_RECEIVED_ACTION.equals(intent.getAction()))return;
        try{
            Bundle extras=intent.getExtras();if(extras==null)return;
            Object[] pdus=(Object[])extras.get("pdus");if(pdus==null||pdus.length==0)return;
            String format=extras.getString("format");
            StringBuilder body=new StringBuilder();
            for(Object item:pdus){
                if(!(item instanceof byte[]))continue;
                SmsMessage message=android.os.Build.VERSION.SDK_INT>=23
                        ?SmsMessage.createFromPdu((byte[])item,format):SmsMessage.createFromPdu((byte[])item);
                if(message!=null&&message.getMessageBody()!=null)body.append(message.getMessageBody()).append(' ');
            }
            String code=OtpCodeParser.extract("",body.toString());
            if(code!=null)SmsOtpStore.save(context,code,System.currentTimeMillis());
        }catch(Throwable ignored){
            // Ignore malformed or unsupported carrier PDUs; never crash the telephony process.
        }
    }
}
