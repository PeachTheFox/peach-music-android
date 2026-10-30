package app.peach.music;

import android.content.Context;
import android.graphics.*;
import android.view.*;
import java.io.ByteArrayOutputStream;

final class CropView extends View {
    final Bitmap image;final Paint paint=new Paint(3);float zoom=1,dx=0,dy=0,x,y;final ScaleGestureDetector scale;
    CropView(Context c,Bitmap b){super(c);image=b;setContentDescription("Cover crop. Drag to position and pinch to zoom.");scale=new ScaleGestureDetector(c,new ScaleGestureDetector.SimpleOnScaleGestureListener(){@Override public boolean onScale(ScaleGestureDetector d){zoom=Math.max(1,Math.min(6,zoom*d.getScaleFactor()));clamp();invalidate();return true;}});}
    float base(){return Math.max((float)getWidth()/image.getWidth(),(float)getHeight()/image.getHeight());}
    void clamp(){float w=image.getWidth()*base()*zoom,h=image.getHeight()*base()*zoom;dx=Math.max(-(w-getWidth())/2,Math.min((w-getWidth())/2,dx));dy=Math.max(-(h-getHeight())/2,Math.min((h-getHeight())/2,dy));}
    @Override protected void onSizeChanged(int w,int h,int oldw,int oldh){clamp();}
    void drawImage(Canvas c,float target){float factor=target/getWidth();c.save();c.scale(factor,factor);float s=base()*zoom,w=image.getWidth()*s,h=image.getHeight()*s;c.drawBitmap(image,null,new RectF((getWidth()-w)/2+dx,(getHeight()-h)/2+dy,(getWidth()+w)/2+dx,(getHeight()+h)/2+dy),paint);c.restore();}
    @Override protected void onDraw(Canvas c){drawImage(c,getWidth());paint.setColor(0x66FFFFFF);paint.setStrokeWidth(1);for(int i=1;i<3;i++){c.drawLine(getWidth()*i/3f,0,getWidth()*i/3f,getHeight(),paint);c.drawLine(0,getHeight()*i/3f,getWidth(),getHeight()*i/3f,paint);}}
    @Override public boolean onTouchEvent(MotionEvent e){getParent().requestDisallowInterceptTouchEvent(true);scale.onTouchEvent(e);if(e.getActionMasked()==MotionEvent.ACTION_DOWN){x=e.getX();y=e.getY();}else if(e.getActionMasked()==MotionEvent.ACTION_MOVE){if(!scale.isInProgress()&&e.getPointerCount()==1){dx+=e.getX()-x;dy+=e.getY()-y;clamp();invalidate();}x=e.getX();y=e.getY();}return true;}
    Bitmap snapshot(){Bitmap out=Bitmap.createBitmap(800,800,Bitmap.Config.ARGB_8888);drawImage(new Canvas(out),800);return out;}
    @Override public boolean performClick(){super.performClick();return true;}
}
