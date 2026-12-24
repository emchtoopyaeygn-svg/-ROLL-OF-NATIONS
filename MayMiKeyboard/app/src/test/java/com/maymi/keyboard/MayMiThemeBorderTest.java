package com.maymi.keyboard;

import static org.junit.Assert.*;

import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.PixelFormat;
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

            assertTheme(service,panel,applyFrame,createKey,false,Color.BLACK,0xFFE2E8F0);
            // System light/dark resolve to the same palette as their active UI mode.
            assertTheme(service,panel,applyFrame,createKey,false,Color.BLACK,0xFFE2E8F0);
            assertTheme(service,panel,applyFrame,createKey,false,Color.WHITE,0xFF111622);
            assertTheme(service,panel,applyFrame,createKey,true,Color.WHITE,0xCC121724);
        } finally {
            controller.destroy();
        }
    }

    private static void assertTheme(MayMiImeService service,LinearLayout panel,
            Method applyFrame,Method createKey,boolean liquid,int ink,int fill) throws Exception {
        setField(service,"liquidGlassTheme",liquid);
        setField(service,"ink",ink);
        applyFrame.invoke(service);
        assertTrue(panel.getClipToOutline());
        assertTrue(panel.getBackground() instanceof GradientDrawable);
        GradientDrawable frame=(GradientDrawable)panel.getBackground();
        assertEquals(fill,frame.getColor().getDefaultColor());

        Drawable key=(Drawable)createKey.invoke(service,0xFF333333,0,0,false);
        if(liquid){
            // Premium Liquid Glass deliberately uses its own Canvas drawable,
            // not the legacy two-layer GradientDrawable keycap.
            assertEquals("PremiumLiquidGlassKeyDrawable",key.getClass().getSimpleName());
            assertEquals(PixelFormat.TRANSLUCENT,key.getOpacity());
        }else{
            // All non-premium themes retain the original 3D two-layer keycap.
            assertTrue(key instanceof LayerDrawable);
            LayerDrawable layers=(LayerDrawable)key;
            assertEquals("Only the top face should own a border",2,layers.getNumberOfLayers());
            assertTrue(layers.getDrawable(0) instanceof GradientDrawable);
            assertTrue(layers.getDrawable(1) instanceof GradientDrawable);
            assertEquals(Math.max(2,Math.round(3.5f*service.getResources().getDisplayMetrics().density)),
                    layers.getLayerInsetBottom(1));
        }
    }

    private static void setField(Object target,String name,Object value) throws Exception {
        Field field=target.getClass().getDeclaredField(name);
        field.setAccessible(true);
        field.set(target,value);
    }
}
