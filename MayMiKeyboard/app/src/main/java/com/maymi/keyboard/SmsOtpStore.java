package com.maymi.keyboard;

/** Process-local OTP handoff. Nothing is written to disk, so codes cannot survive a process restart. */
final class SmsOtpStore {
    private static final long TTL_MS=60_000L;
    private static volatile String code;
    private static volatile long timestamp;
    static final class Otp {
        final String code; final long timestamp;
        Otp(String code,long timestamp){this.code=code;this.timestamp=timestamp;}
    }
    private SmsOtpStore(){}
    static synchronized void save(android.content.Context context,String value,long receivedAt){
        if(value==null||!value.matches("\\d{4,6}")||receivedAt<=0L)return;
        long age=System.currentTimeMillis()-receivedAt;
        if(age<0L||age>=TTL_MS)return;
        code=value;timestamp=receivedAt;
        MayMiImeService.notifySmsOtpReceived(value,receivedAt);
    }
    static Otp getValid(android.content.Context context){
        String current=code;long received=timestamp;
        long age=System.currentTimeMillis()-received;
        if(current==null||received<=0L||age<0L||age>=TTL_MS){clear(context);return null;}
        return new Otp(current,received);
    }
    static synchronized void clear(android.content.Context context){code=null;timestamp=0L;}
    static void clearLegacyDiskCache(android.content.Context context){
        context.getApplicationContext().getSharedPreferences("maymi_sms_otp",android.content.Context.MODE_PRIVATE)
                .edit().clear().apply();
    }
}
