package org.gmrunner.app;

import android.graphics.*;
import android.text.*;

// The player's six WiiDS commands use the office monitor's raised keys and status strip.
final class ShiftSkin extends WiiDsSkin {
    private static final int INK=0xff141414, FACE=0xffc0c0c0, PAPER=0xffefefeb, ALERT=0xffae1016;
    private static final Typeface FACE_FONT=Typeface.create("sans-serif-condensed",Typeface.BOLD);

    private void bevel(Canvas c,RectF r,int bg,float u,boolean down) {
        float k=Math.max(1,u*.55f);
        c.drawRect(r,fillPaint(down?Color.WHITE:INK));
        c.drawRect(r.left,r.top,r.right-k,r.bottom-k,fillPaint(down?INK:Color.WHITE));
        c.drawRect(r.left+k,r.top+k,r.right-k,r.bottom-k,fillPaint(down?0xff777777:0xff656565));
        c.drawRect(r.left+2*k,r.top+2*k,r.right-2*k,r.bottom-2*k,fillPaint(bg));
    }
    private void label(Canvas c,String s,float x,float y,float w,float size,int color) {
        TextPaint p=font(FACE_FONT,size,color);
        String text=fit(s,p,w,size*.64f);
        p.setTextAlign(Paint.Align.CENTER);
        c.drawText(text,x,baseline(p,y),p);
    }
    public void backdrop(Canvas c,float w,float h,float u) { c.drawColor(INK); }
    public void panel(Canvas c,RectF r,float u) { bevel(c,r,FACE,u,false); }
    public void header(Canvas c,RectF r,String title,String game,Bitmap art,float u) {
        bevel(c,r,INK,u,true);
        c.drawRect(r.left+2*u,r.top+2*u,r.left+3.4f*u,r.bottom-2*u,fillPaint(0xffff2424));
        label(c,title,r.left+r.width()*.255f,r.centerY(),r.width()*.39f,u*5.2f,PAPER);
        label(c,game,r.left+r.width()*.73f,r.centerY(),r.width()*.47f,u*3.5f,FACE);
    }
    public void tile(Canvas c,RectF r,String title,String icon,int state,boolean danger,float u) {
        boolean down=(state&PRESSED)!=0, selected=(state&FOCUSED)!=0;
        int ink=danger?ALERT:INK;
        bevel(c,r,down?0xfff1bb69:selected?PAPER:FACE,u,down);
        float step=down?u*.45f:0;
        glyph(c,icon,r.centerX()+step,r.centerY()-r.height()*.14f+step,Math.min(7*u,r.height()*.34f),ink);
        label(c,title,r.centerX()+step,r.centerY()+r.height()*.205f+step,r.width()-4*u,4.4f*u,ink);
    }
    public void row(Canvas c,RectF r,String title,String value,int state,boolean adjust,float u) {
        bevel(c,r,(state&FOCUSED)!=0?PAPER:FACE,u,(state&PRESSED)!=0);
        label(c,title,r.left+r.width()*.26f,r.centerY(),r.width()*.45f,u*4,INK);
        label(c,adjust?"‹   "+value+"   ›":value,r.left+r.width()*.74f,r.centerY(),r.width()*.44f,u*4,ALERT);
    }
    public void key(Canvas c,RectF r,String title,String icon,int state,boolean primary,float u) {
        bevel(c,r,(state&FOCUSED)!=0?PAPER:FACE,u,(state&PRESSED)!=0);
        label(c,title,r.centerX(),r.centerY(),r.width()-4*u,u*4.4f,primary?ALERT:INK);
    }
    public void note(Canvas c,RectF r,String s,float u) {
        StaticLayout lines=paragraph(s,font(Typeface.DEFAULT,3.6f*u,INK),r.width());
        c.save(); c.translate(r.left,r.top); lines.draw(c); c.restore();
    }
    public float noteHeight(String s,float w,float u) {
        return paragraph(s,font(Typeface.DEFAULT,3.6f*u,INK),w).getHeight();
    }
    public void hint(Canvas c,RectF r,String s,float u) {
        label(c,s,r.centerX(),r.centerY(),r.width(),3.2f*u,INK);
    }
    public void focus(Canvas c,RectF r,float phase,float u) {
        c.drawRect(r,linePaint(.62f*u,mix(ALERT,0xfff73125,phase)));
    }
}
