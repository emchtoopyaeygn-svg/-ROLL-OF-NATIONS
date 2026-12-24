package com.maymi.keyboard;

import static org.junit.Assert.*;

import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.content.res.ColorStateList;
import android.widget.LinearLayout;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ServiceController;
import org.robolectric.annotation.Config;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class MayMiThemeBorderTest {
    @Test public void lightDarkSystemAndLiquidGlassUseCrispSingleBorders() throws Exception {
        ServiceController<MayMiImeService> controller =
                Robolectric.buildService(MayMiImeService.class).create();
        try {
            MayMiImeService service=controller.get();
            LinearLayout panel=new LinearLayout(service);
            setField(service,"panel",panel);
            Method applyFrame=MayMiImeService.class.getDeclaredMethod("applyPanelFrame");
            applyFrame.setAccessible(true);
            Method createKey=MayMiImeService.class.getDeclaredMethod(
                    "create3DKeyBackground",int.class,int.class,int.class,boolean.class);
            createKey.setAccessible(true);
            int density=Math.round(service.getResources().getDisplayMetrics().density);
            int expectedWidth=Math.max(2,Math.round(1.2f*service.getResources().getDisplayMetrics().density));
            int expectedFrameWidth=Math.max(2,Math.round(1.5f*service.getResources().getDisplayMetrics().density));

            assertTheme(service,panel,applyFrame,createKey,false,Color.BLACK,
                    0xFFE2E8F0,0xFF94A3B8,0xFF64748B,expectedWidth,expectedFrameWidth);
            // System light/dark resolve to the same palette as their active UI mode.
            assertTheme(service,panel,applyFrame,createKey,false,Color.BLACK,
                    0xFFE2E8F0,0xFF94A3B8,0xFF64748B,expectedWidth,expectedFrameWidth);
            assertTheme(service,panel,applyFrame,createKey,false,Color.WHITE,
                    0xFF111622,0xFF475569,0xFF5B677D,expectedWidth,expectedFrameWidth);
            assertTheme(service,panel,applyFrame,createKey,true,Color.WHITE,
                    0xCC121724,0x80FFFFFF,0x73FFFFFF,expectedWidth,expectedFrameWidth);
        } finally {
            controller.destroy();
        }
    }

    private static void assertTheme(MayMiImeService service,LinearLayout panel,
            Method applyFrame,Method createKey,boolean liquid,int ink,int fill,
            int frameColor,int keyColor,int keyWidth,int frameWidth) throws Exception {
        setField(service,"liquidGlassTheme",liquid);
        setField(service,"ink",ink);
        applyFrame.invoke(service);
        assertTrue(panel.getClipToOutline());
        assertTrue(panel.getBackground() instanceof GradientDrawable);
        GradientDrawable frame=(GradientDrawable)panel.getBackground();
        assertEquals(fill,frame.getColor().getDefaultColor());
        assertEquals(frameWidth,frame.getStrokeWidth());
        assertEquals(frameColor,frame.getStrokeColor().getDefaultColor());

        LayerDrawable key=(LayerDrawable)createKey.invoke(service,0xFF333333,0,0,false);
        assertEquals("Only the top face should own a border",2,key.getNumberOfLayers());
        GradientDrawable depth=(GradientDrawable)key.getDrawable(0);
        GradientDrawable face=(GradientDrawable)key.getDrawable(1);
        assertEquals("Depth lip must not have a competing stroke",0,depth.getStrokeWidth());
        assertEquals(keyWidth,face.getStrokeWidth());
        assertEquals(keyColor,face.getStrokeColor().getDefaultColor());
        assertEquals(Math.max(2,Math.round(3.5f*service.getResources().getDisplayMetrics().density)),
                key.getLayerInsetBottom(1));
    }

    private static void setField(Object target,String name,Object value) throws Exception {
        Field field=target.getClass().getDeclaredField(name);
        field.setAccessible(true);
        field.set(target,value);
    }
}
