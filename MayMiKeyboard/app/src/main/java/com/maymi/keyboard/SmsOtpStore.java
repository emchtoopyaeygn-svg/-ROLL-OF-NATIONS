package com.maymi.keyboard;

import android.content.Context;
import android.content.SharedPreferences;

final class SmsOtpStore {
    private static final String PREFS="maymi_sms_otp";
    private static final String CODE="latestOtpCode";
    private static final String TIME="latestOtpTimestamp";
    private static final long TTL_MS=90_000L;
    static final class Otp { final String code; final long timestamp; Otp(String c,long t){code=c;timestamp=t;} }
    private SmsOtpStore(){}
    static void save(Context context,String code,long timestamp){
        context.getApplicationContext().getSharedPreferences(PREFS,Context.MODE_PRIVATE).edit()
                .putString(CODE,code).putLong(TIME,timestamp).apply();
        MayMiImeService.notifySmsOtpReceived(code,timestamp);
    }
    static Otp getValid(Context context){
        SharedPreferences p=context.getApplicationContext().getSharedPreferences(PREFS,Context.MODE_PRIVATE);
        String code=p.getString(CODE,null);long timestamp=p.getLong(TIME,0L);
        long age=System.currentTimeMillis()-timestamp;
        if(code==null||!code.matches("\\d{4,8}")||timestamp<=0L||age<0L||age>=TTL_MS){clear(context);return null;}
        return new Otp(code,timestamp);
    }
    static void clear(Context context){
        context.getApplicationContext().getSharedPreferences(PREFS,Context.MODE_PRIVATE).edit().remove(CODE).remove(TIME).apply();
    }
}
