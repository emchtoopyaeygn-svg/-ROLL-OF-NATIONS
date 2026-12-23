package com.maymi.keyboard;

import org.junit.Test;
import static org.junit.Assert.*;

public class EmojiPickerDataTest {
    @Test
    public void providesEightCategoriesAndAtLeastFourHundredEmojis() {
        assertEquals(8, EmojiPickerData.CATEGORY_ICONS.length);
        assertEquals(8, EmojiPickerData.CATEGORY_NAMES.length);
        assertEquals(8, EmojiPickerData.EMOJIS.length);
        int total = 0;
        for (int category = 1; category < EmojiPickerData.EMOJIS.length; category++) {
            assertTrue("Category " + category + " must not be empty",
                    EmojiPickerData.EMOJIS[category].length > 0);
            total += EmojiPickerData.EMOJIS[category].length;
        }
        assertTrue("Expected 400+ emojis, got " + total, total >= 400);
    }

    @Test
    public void containsAllUnicode16EmojiInTheirRequestedCategories() {
        assertContains(1, "🫩");
        assertContains(2, "🫆");
        assertContains(3, "🫟");
        assertContains(4, "🪾");
        assertContains(5, "🫜");
        assertContains(6, "🪉");
        assertContains(6, "🪏");
        assertContains(7, "🇨🇶");
    }

    private static void assertContains(int category, String emoji) {
        assertTrue("Missing " + emoji + " from category " + category,
                java.util.Arrays.asList(EmojiPickerData.EMOJIS[category]).contains(emoji));
    }

    @Test
    public void recentCategoryIsReservedForUserHistory() {
        assertEquals(0, EmojiPickerData.EMOJIS[0].length);
        assertEquals("🕒", EmojiPickerData.CATEGORY_ICONS[0]);
    }
}
