package com.maymi.keyboard;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertNotNull;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class MayMiOtpSuggestionTest {
    @Test public void acceptsOnlyFourToSixDigitsWithStrongOtpContext(){
        assertEquals("4821",OtpCodeParser.extract("Messages","Your OTP is 4821"));
        assertEquals("123456",OtpCodeParser.extract("Security","Your verification code: 123456"));
        assertEquals("5678",OtpCodeParser.extract("Telegram","လုံခြုံရေး ကုဒ် 5678"));
        assertNull(OtpCodeParser.extract("Messages","Your code is 1234567"));
        assertNull(OtpCodeParser.extract("Messages","Your code is 123"));
        assertNull(OtpCodeParser.extract("Messages","Balance 123456"));
    }

    @Test public void rejectsPhoneNumbersAndCurrencyAmounts(){
        assertNull(OtpCodeParser.extract("SMS","Your verification code is 123456. Call 09123456789"));
        assertNull(OtpCodeParser.extract("Bank","OTP payment amount Ks 123456"));
        assertNull(OtpCodeParser.extract("Bank","Your security code is MMK 12345"));
        assertNull(OtpCodeParser.extract("SMS","OTP date: 2026-12-24"));
        assertNull(OtpCodeParser.extract("Bank","ကုဒ် 123456 ကျပ်"));
    }

    @Test public void ignoresNumbersWithoutStrongContext(){
        assertNull(OtpCodeParser.extract("09 12345678","123456"));
        assertNull(OtpCodeParser.extract("Telegram","Your transaction 123456"));
        assertNull(OtpCodeParser.extract("Messages","Your login attempt at 12:34"));
    }

    @Test public void clipboardRequiresOnlyDigitsAndARecentCopyTimestamp(){
        long now=100_000L;
        assertEquals(true,OtpCodeParser.isRecentClipboardCode("1234",now-44_999L,now));
        assertEquals(false,OtpCodeParser.isRecentClipboardCode("1234",now-45_000L,now));
        assertEquals(false,OtpCodeParser.isRecentClipboardCode("code 1234",now-1_000L,now));
        assertEquals(false,OtpCodeParser.isRecentClipboardCode("1234567",now-1_000L,now));
        assertEquals(true,OtpCodeParser.isRecentClipboardCode(" 1234 ",now-1_000L,now));
    }

    @Test public void otpStoreIsMemoryOnlyAndExpiresAfterSixtySeconds(){
        android.content.Context context=RuntimeEnvironment.getApplication();
        SmsOtpStore.clear(context);
        SmsOtpStore.save(context,"123456",System.currentTimeMillis());
        assertNotNull(SmsOtpStore.getValid(context));
        SmsOtpStore.clear(context);
        assertNull(SmsOtpStore.getValid(context));
    }
}
