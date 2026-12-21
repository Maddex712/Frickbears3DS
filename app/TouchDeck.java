package org.gmrunner.app;

import android.content.Context;
import android.graphics.*;
import android.view.*;
import org.libsdl.app.SDLActivity;
import java.util.function.Supplier;
import java.nio.ByteBuffer;
import java.util.HashMap;

final class TouchDeck extends View {
    private static final int PAPER=0xffefe9d4, GRID=0xff264341, MINT=0xff98efcc, AMBER=0xffffb663;
    private static final String[] LABELS={"L CLICK","R CLICK","SPACE","PAUSE",
            "L DOOR","MASK","MONITOR","LIGHT","R DOOR","FAN"};
    private static final int[] KEYS={0,0,KeyEvent.KEYCODE_SPACE,KeyEvent.KEYCODE_ESCAPE,
            KeyEvent.KEYCODE_A,KeyEvent.KEYCODE_W,KeyEvent.KEYCODE_S,KeyEvent.KEYCODE_Z,
            KeyEvent.KEYCODE_D,KeyEvent.KEYCODE_X};
    private static final int PAD=10;
    private boolean office, warning;
    private int revision, width, mode;
    private final HashMap<Integer,Integer> held=new HashMap<>();
    private final Rect dst=new Rect();
    private final Paint pixels=new Paint();
    private final Object lock=new Object();
    private Bitmap front, waiting;
    private int[] actions, pending;
    private int goal=-1, pulse, previousIndex=-1;
    private long timeout;
    private boolean queued;
    private final Runnable swap=()->{
        int next;
        synchronized(lock) {
            queued=false;
            if(pending==null || !isAttachedToWindow()) return;
            next=pending[0];
            if(next!=mode || (actions!=null && pending.length!=actions.length)) releaseAll();
            mode=next;
            actions=pending;
            pending=null;
            Bitmap temp=front;
            front=waiting;
            waiting=temp;
        }
        if(goal>=0 && actions[1]!=previousIndex && pulse==0) advance();
        invalidate();
    };

    // Called on SDL's thread. Copy before returning the borrowed native buffer.
    void frame(ByteBuffer src,int[] layout) {
        synchronized(lock) {
            if(layout[2]!=width) return;
            if(src!=null) {
                if(waiting==null || waiting.getWidth()!=width)
                    waiting=Bitmap.createBitmap(width,360,Bitmap.Config.ARGB_8888);
                waiting.copyPixelsFromBuffer(src);
                waiting.setHasAlpha(false);
            } else layout[0]=0;
            pending=layout;
            if(!queued) queued=post(swap);
        }
    }

    @Override protected void onSizeChanged(int w,int h,int oldW,int oldH) {
        releaseAll();
        synchronized(lock) {
            width=h>0?Math.round(360f*w/h):0;
            if(width<320 || width>800) width=0;
            actions=pending=null;
            mode=0;
        }
        dst.set(0,0,w,h);
        GameActivity.nativePanel(0,0);
        GameActivity.nativePanel(width,0);
    }
    private final Runnable endPulse=()->{
        if(pulse!=0) SDLActivity.onNativeKeyUp(pulse);
        pulse=0;
        if(goal>=0) postDelayed(this::advance,70);
    };
    private void advance() {
        if(goal<0 || dark || paused || (mode!=1 && mode!=2 && mode!=6) || pulse!=0) return;
        int index=actions[1];
        if(index<0 || index==goal || android.os.SystemClock.uptimeMillis()>timeout) { goal=-1; return; }
        if(index==previousIndex) return;
        previousIndex=index;
        pulse=index<goal?KeyEvent.KEYCODE_S:KeyEvent.KEYCODE_W;
        SDLActivity.onNativeKeyDown(pulse);
        postDelayed(endPulse,65);
    }
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Supplier<SurfaceView> screen;
    private final Bitmap probe=Bitmap.createBitmap(32,18,Bitmap.Config.ARGB_8888);
    private final int[] fingers=new int[PAD+1];
    private int buttons;
    private boolean dark=true, paused;
    private boolean menu, quiet;
    private int navFinger=-1, navKey;
    private static final int[] NAV={KeyEvent.KEYCODE_W,KeyEvent.KEYCODE_S,
            KeyEvent.KEYCODE_ESCAPE,KeyEvent.KEYCODE_SPACE};
    private static final String[] ACTIONS={"▲","▼","BACK","SELECT"};

    void changeRoom(String name) {
        revision++;
        releaseAll();
        setDark(true);
        mode=0;
        actions=null;
        warning=name.equals("WarningScreen");

        office=name.equals("Office");
        menu=name.equals("TitleScreenMap") || name.equals("TitleScreen4LD")
                || name.equals("WarningScreen");
        quiet=name.equals("StartupRoom") || name.equals("NightOpening")
                || name.startsWith("Credits") || name.contains("Cutsc");
    }
    private float x=.5f,y=.5f;
    private float startX,startY;
    boolean tapClick=true;
    private boolean tap;
    private long startTime;

    TouchDeck(Context c, Supplier<SurfaceView> screen) {
        super(c);
        // Finish copying each bitmap into the layer before returning it to the producer.
        setLayerType(LAYER_TYPE_SOFTWARE,null);
        this.screen=screen;
        java.util.Arrays.fill(fingers,-1);
        p.setTypeface(Typeface.create(Typeface.MONOSPACE,Typeface.BOLD));
        p.setTextAlign(Paint.Align.CENTER);
        setBackgroundColor(Color.BLACK);
    }

    void paused(boolean value) {
        revision++;
        paused=value;
        if(value) setDark(true);
    }

    void setDark(boolean value) {
        if (dark==value) return;
        if (value) {
            releaseAll();
            GameActivity.nativePanel(width,0);
        }
        dark=value;
        invalidate();
    }

    private final Runnable sample=new Runnable() {
        public void run() {
            if(!isAttachedToWindow()) return;
            SurfaceView s=screen.get();
            if(!paused && !quiet && s!=null && s.getHolder().getSurface().isValid()) {
                try {
                    int ticket=revision;
                    PixelCopy.request(s,probe,result -> {
                        if(!isAttachedToWindow()) return;
                        if(ticket!=revision) { post(this); return; }
                        int bright=0, rows=0, columns=0;
                        if(result==PixelCopy.SUCCESS) {
                            for(int j=1;j<17;j++) for(int i=1;i<31;i++) {
                                int c=probe.getPixel(i,j);
                                if(Color.red(c)+Color.green(c)+Color.blue(c)>42) { bright++; rows|=1<<j; columns|=1<<i; }
                            }
                        }
                        setDark(paused || quiet || bright<4 || Integer.bitCount(rows)<2 || Integer.bitCount(columns)<2);
                        postDelayed(this,24);
                    },getHandler());
                    return;
                } catch(IllegalArgumentException ignored) {}
            }
            setDark(true);
            postDelayed(this,150);
        }
    };

    @Override protected void onAttachedToWindow() { super.onAttachedToWindow(); post(sample); }
    @Override protected void onDetachedFromWindow() {
        revision++;
        removeCallbacks(swap);
        removeCallbacks(sample);
        GameActivity.nativePanel(0,0);
        releaseAll();
        super.onDetachedFromWindow();
    }

    private float edge() { return Math.min(getWidth(),getHeight())*.042f; }
    private float split() { return getHeight()*(office?.57f:.76f); }
    private RectF control(int i) {
        float e=edge(), gap=e*.28f, t=split(), h=getHeight()-e;
        float pitch=(getWidth()-2*e+gap)/(office?5:4);
        int col=office?(i>=4 && i<9?i-4:i==9?0:i+1):i;
        float l=e+col*pitch;
        if(office) {
            float mid=(t+h)*.5f;
            if(i>=4 && i<9) h=mid-gap*.5f; else t=mid+gap*.5f;
        }
        return new RectF(l,t,l+pitch-gap,h);
    }
    private RectF navRect(int i) {
        float e=edge(), w=getWidth(),h=getHeight(),mx=w*.425f,my=h*.5f;
        return new RectF(i<2?e:mx+e*.4f,(i&1)==0?e:my+e*.4f,
                i<2?mx-e*.4f:w-e,(i&1)==0?my-e*.4f:h-e);
    }

    private void drawMenu(Canvas c) {
        float e=edge();
        c.drawColor(0xff080808);
        for(int i=0;i<4;i++) {
            RectF r=navRect(i);
            int color=i==3?0xffb92426:0xff232323;
            boolean held=navFinger>=0 && navKey==NAV[i];
            p.setStyle(Paint.Style.FILL);
            p.setColor(held?PAPER:color);
            c.drawRoundRect(r,e*.28f,e*.28f,p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(e*.065f); p.setColor(PAPER);
            c.drawRoundRect(r,e*.28f,e*.28f,p);
            text(c,ACTIONS[i],r.centerX(),r.centerY(),e*(i<2?2.65f:1.68f),held?Color.BLACK:PAPER);
        }
    }
    private void text(Canvas c,String s,float px,float py,float size,int color) {
        p.setColor(color); p.setTextSize(size); p.setStyle(Paint.Style.FILL);
        c.drawText(s,px,py-(p.ascent()+p.descent())*.5f,p);
    }

    @Override protected void onDraw(Canvas c) {
        if(dark) return;
        if(mode!=0 && actions!=null && front!=null) {
            c.drawBitmap(front,null,dst,pixels);
            GameActivity.nativePanel(width,mode);
            c.save();
            c.scale(getWidth()/(float)width,getHeight()/360f);
            for(int i=3;i<actions.length;i+=7) {
                if(actions[i+4]==-1) {
                    float px=actions[i]+x*(actions[i+2]-actions[i]);
                    float py=actions[i+1]+y*(actions[i+3]-actions[i+1]);
                    p.setColor(0xffeeeeee); p.setStrokeWidth(1); p.setStyle(Paint.Style.FILL);
                    c.drawLine(px-9,py,px+9,py,p);
                    c.drawLine(px,py-9,px,py+9,p);
                    p.setColor(0xffed2323); c.drawCircle(px,py,3,p);
                } else if(held.containsValue(i)) {
                    p.setColor(0x66ff4018); p.setStyle(Paint.Style.FILL);
                    c.drawRect(actions[i],actions[i+1],actions[i+2],actions[i+3],p);
                }
            }
            c.restore();
            return;
        }
        GameActivity.nativePanel(width,0);
        if(warning) {
            c.drawColor(0xffefece3);
            float unit=Math.min(getWidth(),getHeight())/24f;
            p.setStyle(Paint.Style.FILL); p.setColor(0xff1e1917);
            for(int i=0;i<getWidth()/unit;i++) for(int j=0;j<2;j++) if((i+j)%2==0) {
                c.drawRect(i*unit,j*unit,(i+1)*unit,(j+1)*unit,p);
                c.drawRect(i*unit,getHeight()-(j+1)*unit,(i+1)*unit,getHeight()-j*unit,p);
            }
            text(c,"TAP TO CONTINUE",getWidth()/2f,getHeight()/2f,unit*1.8f,0xffaa1616);
            return;
        }
        if(menu) { drawMenu(c); return; }
        c.drawColor(0xff0c1516);
        float e=edge(), w=getWidth(),h=getHeight(),t=split(),right=w-e,b=t-e*.5f;
        p.setStrokeWidth(e*.042f); p.setColor(GRID);
        for(float i=w*.5f;i<right;i+=e*1.4f) {
            c.drawLine(i,e,i,b,p); c.drawLine(w-i,e,w-i,b,p);
        }
        for(float j=e;j<b;j+=e*1.4f)c.drawLine(e,j,right,j,p);
        float u=e+(right-e)*x,v=e+(b-e)*y;
        p.setColor(0xff528c7d);
        c.drawLine(e,v,right,v,p); c.drawLine(u,e,u,b,p);
        p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(e*.065f);
        c.drawRect(e,e,right,b,p);
        p.setColor(buttons!=0?AMBER:MINT);
        c.drawCircle(u,v,e*.37f,p);
        for(float i:new float[]{e,right})for(float j:new float[]{e,b}) {
            c.drawLine(i,j,i+(i==e?e:-e),j,p);
            c.drawLine(i,j,i,j+(j==e?e:-e),p);
        }
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xff0c1516);c.drawRect(2*e,0,8.5f*e,1.55f*e,p);
        text(c,"TRACKPAD",5.25f*e,e,.84f*e,MINT);
        for(int i=0;i<(office?PAD:4);i++) {
            RectF r=control(i);
            boolean down=fingers[i]!=-1;
            int ink=i==3||i==4||i==8?AMBER:i==2||i==7?PAPER:MINT;
            p.setColor(down?ink:0xff1b3030);
            c.drawRoundRect(r,.18f*e,.18f*e,p);
            p.setColor(ink);c.drawRect(r.left,r.bottom-e*.14f,r.right,r.bottom,p);
            text(c,LABELS[i],r.centerX(),r.centerY(),Math.min(e*1.03f,r.width()*.201f),down?Color.BLACK:ink);
        }
    }

    private void mouse(int action) {
        SurfaceView s=screen.get();
        if(s==null) return;
        float scale=Math.min(s.getWidth()/640f,s.getHeight()/360f);
        SDLActivity.onNativeMouse(buttons,action,(s.getWidth()-640*scale)/2+x*639*scale,
                (s.getHeight()-360*scale)/2+y*359*scale,false);
    }

    private void button(int i,boolean down) {
        if(i<2) {
            if(down) buttons|=1<<i; else buttons&=~(1<<i);
            mouse(down?MotionEvent.ACTION_DOWN:MotionEvent.ACTION_UP);
        } else {
            int key=KEYS[i];
            if(down) SDLActivity.onNativeKeyDown(key); else SDLActivity.onNativeKeyUp(key);
        }
    }

    private void send(int offset,boolean down) {
        int code=actions[offset+4];
        if(code==0) {
            x=actions[offset+5]/639f; y=actions[offset+6]/359f;
            button(0,down);
        } else if(code==-2 || code==-3) button(-2-code,down);
        else if(code>0 && code<1000) {
            if(down) SDLActivity.onNativeKeyDown(code); else SDLActivity.onNativeKeyUp(code);
        }
    }

    private boolean liveTouch(MotionEvent ev,int a,int j,int id) {
        float sx=width/(float)getWidth(),sy=360f/getHeight();
        float px=ev.getX(j)*sx,py=ev.getY(j)*sy;
        if(a==MotionEvent.ACTION_DOWN || a==MotionEvent.ACTION_POINTER_DOWN) {
            for(int i=3;i<actions.length;i+=7) {
                if(px<actions[i] || px>=actions[i+2] || py<actions[i+1] || py>=actions[i+3]) continue;
                if(held.containsValue(i)) return true;
                int code=actions[i+4];
                if(code==0 && buttons!=0) return true;
                if(code>=1000 && !held.isEmpty()) return true;
                held.put(id,i);
                tap=code==-1 && buttons==0;
                if(tap) { startX=px; startY=py; startTime=ev.getEventTime(); }
                if(code<1000) send(i,true);
                break;
            }
        }
        for(int k=0;k<ev.getPointerCount();k++) {
            Integer i=held.get(ev.getPointerId(k));
            if(i==null || actions[i+4]!=-1) continue;
            float u=ev.getX(k)*sx,v=ev.getY(k)*sy;
            if(Math.hypot(u-startX,v-startY)>7) tap=false;
            x=Math.max(0,Math.min(1,(u-actions[i])/(actions[i+2]-actions[i])));
            y=Math.max(0,Math.min(1,(v-actions[i+1])/(actions[i+3]-actions[i+1])));
            mouse(MotionEvent.ACTION_MOVE);
        }
        if(a==MotionEvent.ACTION_UP || a==MotionEvent.ACTION_POINTER_UP) {
            Integer i=held.remove(id);
            if(i==null) return true;
            int code=actions[i+4];
            if(code>=1000) {
                if(py>=actions[i+1] && py<actions[i+3] && pulse==0) {
                    goal=code-1000; previousIndex=-1;
                    timeout=android.os.SystemClock.uptimeMillis()+1800;
                    if(actions[1]==goal) {
                        goal=-1;
                        pulse=KeyEvent.KEYCODE_SPACE;
                        SDLActivity.onNativeKeyDown(pulse);
                        postDelayed(endPulse,65);
                    } else advance();
                }
            } else if(code==-1 && tapClick && tap && ev.getEventTime()-startTime<240) {
                button(0,true); button(0,false);
            } else send(i,false);
        }
        invalidate();
        return true;
    }

    private void releaseAll() {
        removeCallbacks(endPulse);
        if(pulse!=0) SDLActivity.onNativeKeyUp(pulse);
        pulse=0; goal=-1;
        for(int offset:held.values()) send(offset,false);
        held.clear();
        tap=false;
        if(navFinger>=0) SDLActivity.onNativeKeyUp(navKey);
        navFinger=-1;
        for(int i=0;i<=PAD;i++) if(fingers[i]>=0) {
            fingers[i]=-1;
            if(i<PAD) button(i,false);
        }
        invalidate();
    }

    @Override public boolean onTouchEvent(MotionEvent ev) {
        int a=ev.getActionMasked(), j=ev.getActionIndex(), id=ev.getPointerId(j);
        if(dark) return true;
        if(a==MotionEvent.ACTION_CANCEL) { releaseAll(); return true; }
        if(mode!=0 && actions!=null) return liveTouch(ev,a,j,id);
        if(warning) {
            if(a==MotionEvent.ACTION_DOWN) {
                navFinger=id; navKey=KeyEvent.KEYCODE_SPACE; SDLActivity.onNativeKeyDown(navKey);
            }
            if((a==MotionEvent.ACTION_UP || a==MotionEvent.ACTION_POINTER_UP) && navFinger==id) releaseAll();
            return true;
        }
        if(menu) {
            if(a==MotionEvent.ACTION_DOWN) for(int i=0;i<4;i++) {
                if(!navRect(i).contains(ev.getX(j),ev.getY(j))) continue;
                navFinger=id;
                navKey=NAV[i];
                SDLActivity.onNativeKeyDown(navKey);
                invalidate();
                break;
            }
            if((a==MotionEvent.ACTION_UP || a==MotionEvent.ACTION_POINTER_UP) && navFinger==id)
                releaseAll();
            return true;
        }
        if(a==MotionEvent.ACTION_DOWN || a==MotionEvent.ACTION_POINTER_DOWN) {
            float px=ev.getX(j),py=ev.getY(j);
            int i=PAD;
            if(py>=split()) {
                i=0;
                int count=office?PAD:4;
                while(i<count && !control(i).contains(px,py)) i++;
                if(i==count) return true;
            }
            if(fingers[i]!=-1) return true;
            fingers[i]=id;
            tap=i==PAD && buttons==0;
            if(i<PAD) button(i,true);
            else { startX=px; startY=py; startTime=ev.getEventTime(); }
        }
        int k=ev.findPointerIndex(fingers[PAD]);
        if(k>=0) {
            if(Math.hypot(ev.getX(k)-startX,ev.getY(k)-startY)>edge()*.45f) tap=false;
            x=Math.max(0,Math.min(1,(ev.getX(k)-edge())/(getWidth()-2*edge())));
            y=Math.max(0,Math.min(1,(ev.getY(k)-edge())/(split()-1.5f*edge())));
            mouse(MotionEvent.ACTION_MOVE);
        }
        if(a==MotionEvent.ACTION_UP || a==MotionEvent.ACTION_POINTER_UP) {
            for(int i=0;i<=PAD;i++) if(fingers[i]==id) {
                fingers[i]=-1;
                if(i<PAD) button(i,false);
                else if(tapClick && tap && ev.getEventTime()-startTime<240) {
                    button(0,true);
                    button(0,false);
                }
            }
        }
        invalidate();
        return true;
    }
}
