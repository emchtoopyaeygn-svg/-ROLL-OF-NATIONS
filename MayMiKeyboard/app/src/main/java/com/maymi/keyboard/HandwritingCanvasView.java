package com.maymi.keyboard;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.DashPathEffect;
import android.view.MotionEvent;
import android.view.View;
import com.google.mlkit.vision.digitalink.recognition.Ink;
import java.util.ArrayList;
import java.util.List;

/** Captures ordered touch strokes for on-device ML Kit Digital Ink recognition. */
public final class HandwritingCanvasView extends View {
    private final Paint inkPaint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint backgroundPaint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint guidePaint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint borderPaint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final List<Ink.Stroke> strokes=new ArrayList<>();
    private final List<Path> paths=new ArrayList<>();
    private final List<Ink.Stroke> redoStrokes=new ArrayList<>();
    private final List<Path> redoPaths=new ArrayList<>();
    private Ink.Builder inkBuilder=Ink.builder();
    private Ink.Stroke.Builder activeStroke;
    private Path activePath;
    private Runnable onStrokeStarted;
    private Runnable onStrokeEnded;

    public void setOnStrokeStartedListener(Runnable listener){
        onStrokeStarted=listener;
    }
    public void setOnStrokeEndedListener(Runnable listener){
        onStrokeEnded=listener;
    }

    public HandwritingCanvasView(Context context){
        super(context);
        setLayerType(View.LAYER_TYPE_SOFTWARE,null);
        inkPaint.setColor(Color.WHITE);
        inkPaint.setShadowLayer(4f,0f,1f,0xCC000000);
        inkPaint.setStyle(Paint.Style.STROKE);
        inkPaint.setStrokeWidth(8f);
        inkPaint.setStrokeCap(Paint.Cap.ROUND);
        inkPaint.setStrokeJoin(Paint.Join.ROUND);
        backgroundPaint.setColor(Color.rgb(248,250,252));
        backgroundPaint.setStyle(Paint.Style.FILL);
        guidePaint.setColor(Color.rgb(203,213,225));
        guidePaint.setStrokeWidth(1.5f);
        guidePaint.setStyle(Paint.Style.STROKE);
        borderPaint.setColor(Color.rgb(203,213,225));
        borderPaint.setStrokeWidth(dp(1));
        borderPaint.setStyle(Paint.Style.STROKE);
        guidePaint.setPathEffect(new DashPathEffect(new float[]{dp(5),dp(4)},0));
        setBackgroundColor(Color.TRANSPARENT);
        setFocusable(true);
    }
    public void setThemeColors(int foreground,int surface){
        boolean liquid=surface==0xCC141B29;
        boolean dark=liquid||surface==Color.rgb(22,22,24);
        inkPaint.setColor(liquid?Color.WHITE:(dark?Color.WHITE:Color.rgb(15,23,42)));
        inkPaint.clearShadowLayer();
        if(liquid)inkPaint.setShadowLayer(4f,0f,1f,0xCC000000);
        inkPaint.setStrokeWidth(8f);
        inkPaint.setStrokeCap(Paint.Cap.ROUND);
        inkPaint.setStrokeJoin(Paint.Join.ROUND);
        backgroundPaint.setColor(liquid?0x1FFFFFFF:(dark?Color.rgb(28,34,48):Color.rgb(248,250,252)));
        guidePaint.setColor(liquid?0x55FFFFFF:(dark?0x66FFFFFF:Color.rgb(203,213,225)));
        borderPaint.setColor(liquid?0x80FFFFFF:(dark?0x4DFFFFFF:Color.rgb(203,213,225)));
        invalidate();
    }
    @Override public boolean dispatchTouchEvent(MotionEvent event){
        if(getVisibility()!=View.VISIBLE||!isEnabled())return false;
        return super.dispatchTouchEvent(event);
    }
    @Override protected void onDraw(Canvas canvas){
        super.onDraw(canvas);
        canvas.drawRoundRect(new RectF(0,0,getWidth(),getHeight()),12,12,backgroundPaint);
        float mid=getHeight()*0.52f;
        canvas.drawLine(dp(12),mid,getWidth()-dp(12),mid,guidePaint);
        for(Path path:paths)canvas.drawPath(path,inkPaint);
        if(activePath!=null)canvas.drawPath(activePath,inkPaint);
        float inset=dp(0.5f);
        canvas.drawRoundRect(new RectF(inset,inset,getWidth()-inset,getHeight()-inset),12,12,borderPaint);
    }
    private float dp(float value){return value*getResources().getDisplayMetrics().density;}
    private void addPoint(float x,float y,long time){
        if(activeStroke!=null)activeStroke.addPoint(Ink.Point.create(x,y,time));
    }
    @Override public boolean onTouchEvent(MotionEvent event){
        if(getVisibility()!=View.VISIBLE||!isEnabled())return false;
        float x=event.getX(),y=event.getY();
        long time=event.getEventTime();
        switch(event.getActionMasked()){
            case MotionEvent.ACTION_DOWN:
                if(onStrokeStarted!=null)onStrokeStarted.run();
                activeStroke=Ink.Stroke.builder();
                activePath=new Path();
                activePath.moveTo(x,y);
                addPoint(x,y,time);
                invalidate();
                return true;
            case MotionEvent.ACTION_MOVE:
                if(activeStroke!=null){
                    for(int i=0;i<event.getHistorySize();i++){
                        float hx=event.getHistoricalX(i),hy=event.getHistoricalY(i);
                        addPoint(hx,hy,event.getHistoricalEventTime(i));
                        activePath.lineTo(hx,hy);
                    }
                    addPoint(x,y,time);
                    activePath.lineTo(x,y);
                    invalidate();
                }
                return true;
            case MotionEvent.ACTION_UP:
                if(activeStroke!=null){
                    addPoint(x,y,time);
                    activePath.lineTo(x,y);
                    Ink.Stroke completedStroke=activeStroke.build();
                    strokes.add(completedStroke);
                    inkBuilder.addStroke(completedStroke);
                    paths.add(new Path(activePath));
                    redoStrokes.clear();redoPaths.clear();
                    activeStroke=null;activePath=null;
                    invalidate();
                    if(onStrokeEnded!=null)onStrokeEnded.run();
                }
                performClick();
                return true;
            case MotionEvent.ACTION_CANCEL:
                // Discard the interrupted finger stroke, but preserve and re-recognize
                // any earlier completed strokes that still form the current character.
                activeStroke=null;activePath=null;invalidate();
                if(!strokes.isEmpty() && onStrokeEnded!=null)onStrokeEnded.run();
                return true;
        }
        return true;
    }
    @Override public boolean performClick(){super.performClick();return true;}
    public Ink getInk(){return inkBuilder.build();}
    public int getStrokeCount(){return strokes.size();}
    public void clear(){strokes.clear();paths.clear();redoStrokes.clear();redoPaths.clear();activeStroke=null;activePath=null;inkBuilder=Ink.builder();invalidate();}
    public void undo(){
        if(activeStroke!=null){
            activeStroke=null;
            activePath=null;
        }else if(!strokes.isEmpty()){
            redoStrokes.add(strokes.remove(strokes.size()-1));
            redoPaths.add(paths.remove(paths.size()-1));
            // Rebuild only the recognition builder. Keep the remaining drawing
            // paths visible; clear() here would erase every earlier stroke.
            inkBuilder=Ink.builder();
            for(Ink.Stroke stroke:strokes)inkBuilder.addStroke(stroke);
        }
        invalidate();
    }
    public void redo(){
        if(activeStroke!=null)return;
        if(!redoStrokes.isEmpty()){
            Ink.Stroke stroke=redoStrokes.remove(redoStrokes.size()-1);
            Path path=redoPaths.remove(redoPaths.size()-1);
            strokes.add(stroke);paths.add(path);inkBuilder.addStroke(stroke);
        }
        invalidate();
    }
}
