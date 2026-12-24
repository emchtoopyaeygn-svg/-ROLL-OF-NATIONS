package com.maymi.keyboard;

import static org.junit.Assert.assertNotNull;

import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.TextView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.List;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class MayMiCrashSafetyTest {
    private static void collect(View view,List<View> keys){
        if(view.getVisibility()==View.GONE)return;
        if(view.getContentDescription()!=null
                ||(view instanceof TextView&&((TextView)view).getText()!=null&&((TextView)view).getText().length()>0)){
            keys.add(view);
        }
        if(view instanceof ViewGroup){
            ViewGroup group=(ViewGroup)view;
            for(int i=0;i<group.getChildCount();i++)collect(group.getChildAt(i),keys);
        }
    }
    private static void tap(View view){
        view.layout(0,0,220,100);
        long now=android.os.SystemClock.uptimeMillis();
        view.dispatchTouchEvent(MotionEvent.obtain(now,now,MotionEvent.ACTION_DOWN,110,50,0));
        view.dispatchTouchEvent(MotionEvent.obtain(now,now+35,MotionEvent.ACTION_UP,110,50,0));
    }

    private static boolean isEffectivelyVisible(View view,View root){
        View current=view;
        while(current!=null&&current!=root){
            if(current.getVisibility()!=View.VISIBLE)return false;
            android.view.ViewParent parent=current.getParent();
            current=parent instanceof View?(View)parent:null;
        }
        return current==root;
    }
    @Test public void lifecycleAndEveryVisibleKeyboardControlSurviveTouch() {
        MayMiImeService service=Robolectric.buildService(MayMiImeService.class).create().get();
        // Robolectric's create() invokes the real Service.onCreate lifecycle callback.
        View root=service.onCreateInputView();
        assertNotNull(root);
        service.onStartInputView(new EditorInfo(),false);
        root=service.onCreateInputView();
        List<View> controls=new ArrayList<>();
        collect(root,controls);
        if(controls.isEmpty())throw new AssertionError("No keyboard controls were rendered");
        for(View control:controls){
            if(!isEffectivelyVisible(control,root))continue;
            try{tap(control);}
            catch(Throwable failure){
                String description=String.valueOf(control.getContentDescription());
                throw new AssertionError("Touch crashed for keyboard control: "+description,failure);
            }
        }
        assertNotNull("IME must retain a keyboard root after all touches",service.onCreateInputView());
    }
}
