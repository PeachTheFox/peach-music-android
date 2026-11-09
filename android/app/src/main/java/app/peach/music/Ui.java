package app.peach.music;

import android.content.*;
import android.animation.ValueAnimator;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.view.*;
import android.widget.*;
import android.util.LruCache;
import androidx.core.graphics.PathParser;
import java.io.File;
import java.util.concurrent.*;

final class Ui {
    static final int BG=Color.rgb(21,20,22),CARD=Color.rgb(35,32,36),RAISED=Color.rgb(47,40,46),TEXT=Color.rgb(247,239,241),MUTED=Color.rgb(167,153,162);
    static int PEACH=Color.rgb(247,173,153),PINK=Color.rgb(222,158,184);
    static int dp(Context c,float n){return Math.round(n*c.getResources().getDisplayMetrics().density);}
    static GradientDrawable background(int color,int radius,Context c){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(c,radius));return d;}
    static LinearLayout column(Context c){LinearLayout l=new LinearLayout(c);l.setOrientation(LinearLayout.VERTICAL);return l;}
    static LinearLayout row(Context c){LinearLayout l=new LinearLayout(c);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
    static TextView text(Context c,String s,int sp,int color){TextView t=new TextView(c);t.setText(s);t.setTextSize(sp);t.setTextColor(color);t.setFontFeatureSettings("kern");return t;}
    static TextView title(Context c,String s,int sp){TextView t=text(c,s,sp,TEXT);t.setTypeface(android.graphics.Typeface.DEFAULT,android.graphics.Typeface.BOLD);return t;}
    static TextView line(Context c,String s,int sp,int color){TextView t=text(c,s,sp,color);t.setSingleLine(true);t.setEllipsize(TextUtils.TruncateAt.END);return t;}
    static TextView button(Context c,String label,Runnable click){TextView b=text(c,label,14,PEACH);b.setGravity(Gravity.CENTER);b.setPadding(dp(c,16),dp(c,12),dp(c,16),dp(c,12));b.setMinHeight(dp(c,48));b.setBackground(background(RAISED,12,c));b.setOnClickListener(v->click.run());return b;}
    static Icon icon(Context c,String name,String description,Runnable click){Icon b=new Icon(c,name);b.setContentDescription(description);b.setLayoutParams(new LinearLayout.LayoutParams(dp(c,48),dp(c,48)));b.setOnClickListener(v->click.run());b.setFocusable(true);return b;}
    static void padding(View v,int x,int y){v.setPadding(dp(v.getContext(),x),dp(v.getContext(),y),dp(v.getContext(),x),dp(v.getContext(),y));}
    static String time(long ms){long sec=Math.max(0,ms/1000);return (sec/60)+":"+String.format(java.util.Locale.ROOT,"%02d",sec%60);}
    static void enter(View view,float offset){
        view.animate().cancel();view.setAlpha(1);view.setTranslationX(0);
        if(!ValueAnimator.areAnimatorsEnabled())return;
        view.setAlpha(.55f);view.setTranslationX(dp(view.getContext(),offset));
        view.animate().alpha(1).translationX(0).setDuration(160).setInterpolator(new android.view.animation.DecelerateInterpolator()).start();
    }
    static final class CheckRow extends LinearLayout implements Checkable {
        boolean checked;
        CheckRow(Context c){super(c);setGravity(Gravity.CENTER_VERTICAL);}
        public boolean isChecked(){return checked;}
        public void setChecked(boolean value){checked=value;}
        public void toggle(){setChecked(!checked);}
        @Override public void onInitializeAccessibilityNodeInfo(android.view.accessibility.AccessibilityNodeInfo info){
            super.onInitializeAccessibilityNodeInfo(info);info.setClassName(CheckBox.class.getName());info.setCheckable(true);info.setChecked(checked);
        }
    }
    static final class Icon extends View {
        String name;int color=TEXT;boolean active;
        final Paint p=new Paint(3);
        Icon(Context c,String n){super(c);name=n;setMinimumHeight(dp(c,48));setMinimumWidth(dp(c,48));}
        void state(String n,boolean a){name=n;active=a;invalidate();}
        @Override protected void onDraw(Canvas canvas){super.onDraw(canvas);canvas.save();float size=dp(getContext(),23),scale=size/24f;canvas.translate((getWidth()-size)/2,(getHeight()-size)/2);canvas.scale(scale,scale);
            p.setColor(active?PEACH:color);p.setStrokeWidth(1.7f);p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);p.setStyle(Paint.Style.STROKE);
            String path=switch(name){
                case "play"->"M8 5 L19 12 L8 19 Z";case "pause"->"M8 5 L8 19 M16 5 L16 19";
                case "next"->"M5 5 L15 12 L5 19 Z M19 5 L19 19";case "previous"->"M19 5 L9 12 L19 19 Z M5 5 L5 19";
                case "heart"->"M20.8 4.6 C18.5 2.4 14.9 3 12 6 C9.1 3 5.5 2.4 3.2 4.6 C-1 9 5 15 12 21 C19 15 25 9 20.8 4.6 Z";
                case "back"->"M15 5 L8 12 L15 19";case "down"->"M5 9 L12 16 L19 9";
                case "close"->"M6 6 L18 18 M6 18 L18 6";case "plus"->"M12 5 L12 19 M5 12 L19 12";
                case "shuffle"->"M3 6 L6 6 C11 6 13 18 18 18 L21 18 M18 15 L21 18 L18 21 M3 18 L6 18 C9 18 10 14 11 12 M13 9 C15 6 16 6 21 6 M18 3 L21 6 L18 9";
                case "repeat", "repeatOne"->"M20 7 L7 7 C3 7 3 9 3 12 M17 4 L20 7 L17 10 M4 17 L17 17 C21 17 21 15 21 12 M7 14 L4 17 L7 20";
                case "queue"->"M3 5 L20 5 M3 11 L15 11 M3 17 L11 17 M17 15 L22 18 L17 21 Z";
                case "tracks"->"M10 4 L20 2 L20 16 M10 4 L10 18 M10 8 L20 6 M10 18 C10 22 3 22 3 19 C3 16 10 15 10 18 M20 16 C20 20 13 20 13 17 C13 14 20 13 20 16";
                case "folder"->"M3 6 L9 6 L11 8 L21 8 L21 20 L3 20 Z";
                case "sort"->"M4 5 L20 5 M4 12 L15 12 M4 19 L9 19";
                case "edit"->"M4 16 L16 4 L20 8 L8 20 L3 21 Z M13 7 L17 11";
                case "image", "imageOff"->"M3 3 L21 3 L21 21 L3 21 Z M3 16 L9 10 L15 16 L18 13 L21 16 M15 7 L16 7";
                case "playlistAdd"->"M3 5 L20 5 M3 11 L14 11 M3 17 L11 17 M18 14 L18 22 M14 18 L22 18";
                case "delete"->"M3 6 L21 6 M9 6 L9 3 L15 3 L15 6 M6 6 L7 21 L17 21 L18 6 M10 10 L10 17 M14 10 L14 17";
                case "check"->"M4 12 L9 17 L20 6";
                case "settings"->"M12 3 L14 3 L15 6 L18 7 L21 6 L23 10 L20 12 L20 15 L22 17 L20 21 L17 20 L14 21 L13 24 L9 24 L8 21 L5 20 L2 21 L0 17 L3 15 L3 12 L0 10 L2 6 L5 7 L8 6 L9 3 Z";
                default->"";
            };
            if(name.equals("play")||(name.equals("heart")&&active))p.setStyle(Paint.Style.FILL);
            if(!path.isEmpty())canvas.drawPath(PathParser.createPathFromPathData(path),p);
            p.setStyle(Paint.Style.FILL);
            if(name.equals("more"))for(int y:new int[]{5,12,19})canvas.drawCircle(12,y,1.6f,p);
            if(name.equals("drag"))for(int x:new int[]{8,16})for(int y:new int[]{5,12,19})canvas.drawCircle(x,y,1.4f,p);
            if(name.equals("settings")){p.setStyle(Paint.Style.STROKE);canvas.drawCircle(11.5f,13.5f,3.5f,p);}
            if(name.equals("repeatOne")){p.setTextSize(8);canvas.drawText("1",10,14.5f,p);}
            if(name.equals("imageOff")){p.setStyle(Paint.Style.STROKE);canvas.drawLine(2,2,22,22,p);}
            canvas.restore();
        }
    }
    private static final ExecutorService images=Executors.newFixedThreadPool(2);
    private static final LruCache<String,Bitmap> cache=new LruCache<>(24*1024*1024){protected int sizeOf(String k,Bitmap b){return b.getAllocationByteCount();}};
    static final class Cover extends View {
        Bitmap bitmap;String key;boolean folder,checked,current,playing;float phase;
        ValueAnimator equalizer;final Paint p=new Paint(3);final RectF rect=new RectF();
        Cover(Context c){super(c);setContentDescription("Cover");}
        void playback(boolean current,boolean playing){
            boolean changed=this.current!=current||this.playing!=playing;
            this.current=current;this.playing=playing;syncAnimation();if(changed)invalidate();
        }
        void checked(boolean value){if(checked!=value){checked=value;invalidate();}}
        void syncAnimation(){
            boolean run=current&&playing&&isAttachedToWindow()&&isShown()&&getWindowVisibility()==VISIBLE&&ValueAnimator.areAnimatorsEnabled();
            if(run&&equalizer==null){equalizer=ValueAnimator.ofFloat(0,1);equalizer.setDuration(1000);equalizer.setRepeatCount(ValueAnimator.INFINITE);equalizer.setInterpolator(new android.view.animation.LinearInterpolator());equalizer.addUpdateListener(a->{phase=(float)a.getAnimatedValue();invalidate();});equalizer.start();}
            else if(!run&&equalizer!=null){equalizer.cancel();equalizer=null;phase=0;invalidate();}
        }
        @Override protected void onAttachedToWindow(){super.onAttachedToWindow();syncAnimation();}
        @Override protected void onDetachedFromWindow(){if(equalizer!=null){equalizer.cancel();equalizer=null;}super.onDetachedFromWindow();}
        @Override public void onVisibilityAggregated(boolean visible){super.onVisibilityAggregated(visible);syncAnimation();}
        @Override protected void onWindowVisibilityChanged(int visibility){super.onWindowVisibilityChanged(visibility);syncAnimation();}
        void set(File file){String next=file==null?null:file.getAbsolutePath();if(java.util.Objects.equals(key,next))return;key=next;bitmap=next==null?null:cache.get(next);invalidate();if(next==null||bitmap!=null)return;
            images.execute(()->{BitmapFactory.Options o=new BitmapFactory.Options();o.inJustDecodeBounds=true;BitmapFactory.decodeFile(next,o);o.inSampleSize=1;while(Math.max(o.outWidth,o.outHeight)/o.inSampleSize>1024)o.inSampleSize*=2;o.inJustDecodeBounds=false;Bitmap b=BitmapFactory.decodeFile(next,o);if(b!=null)cache.put(next,b);new Handler(Looper.getMainLooper()).post(()->{if(next.equals(key)){bitmap=b;invalidate();}});});}
        @Override protected void onDraw(Canvas c){rect.set(0,0,getWidth(),getHeight());Path clip=new Path();clip.addRoundRect(rect,dp(getContext(),10),dp(getContext(),10),Path.Direction.CW);c.save();c.clipPath(clip);p.setColor(RAISED);c.drawRect(rect,p);
            if(bitmap!=null){float scale=Math.max((float)getWidth()/bitmap.getWidth(),(float)getHeight()/bitmap.getHeight());float w=bitmap.getWidth()*scale,h=bitmap.getHeight()*scale;c.drawBitmap(bitmap,null,new RectF((getWidth()-w)/2,(getHeight()-h)/2,(getWidth()+w)/2,(getHeight()+h)/2),p);}
            else if(folder){float size=Math.min(getWidth(),getHeight())*.42f;c.save();c.translate((getWidth()-size)/2,(getHeight()-size)/2);c.scale(size/24,size/24);p.setColor(PINK);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.5f);p.setStrokeJoin(Paint.Join.ROUND);c.drawPath(PathParser.createPathFromPathData("M3 6 L9 6 L11 8 L21 8 L21 20 L3 20 Z"),p);p.setStyle(Paint.Style.FILL);c.restore();}
            else{p.setColor(PINK);p.setTextSize(Math.min(getWidth(),getHeight())*0.4f);p.setTypeface(Typeface.create("sans-serif",Typeface.BOLD));p.setTextAlign(Paint.Align.CENTER);c.drawText("♪",getWidth()/2f,getHeight()/2f+p.getTextSize()*.33f,p);}
            if(current){
                p.setColor(0x99000000);c.drawRect(rect,p);float unit=Math.min(getWidth(),getHeight())/24f;
                p.setColor(playing?PEACH:PINK);
                for(int i=0;i<4;i++){float height=(float)(5+9*(.5+.5*Math.sin(phase*Math.PI*2+i*1.7)));float x=getWidth()/2f+(i*4-7)*unit;float bottom=getHeight()/2f+7*unit;c.drawRoundRect(x,bottom-height*unit,x+2*unit,bottom,unit,unit,p);}
            }
            if(checked){
                float size=Math.min(getWidth(),getHeight()),radius=size*.22f,cx=getWidth()-radius-2,cy=radius+2;
                p.setColor(PEACH);c.drawCircle(cx,cy,radius,p);p.setColor(BG);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(size*.045f);p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);
                Path check=new Path();check.moveTo(cx-radius*.5f,cy);check.lineTo(cx-radius*.12f,cy+radius*.36f);check.lineTo(cx+radius*.52f,cy-radius*.38f);c.drawPath(check,p);p.setStyle(Paint.Style.FILL);
            }
            c.restore();}
    }
}
