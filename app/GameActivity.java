package org.gmrunner.app;

import android.view.*;
import android.widget.FrameLayout;
import java.nio.ByteBuffer;
import android.content.SharedPreferences;
import org.gmrunner.app.WiiDsMenuView.Page;
import android.app.Presentation;
import android.hardware.display.DisplayManager;
import android.os.Bundle;
import android.view.Display;

import android.view.WindowInsets;
import android.view.WindowManager;
import java.io.File;
import org.libsdl.app.SDLActivity;

public final class GameActivity extends SDLActivity implements DisplayManager.DisplayListener {
    private DisplayManager displays;
    private Presentation panel;
    private volatile TouchDeck deck;
    private FrameLayout lowerRoot;
    private WiiDsMenuView menu;
    private int result;
    private SharedPreferences settings;
    private String backupNote="Copy saved progress to a ZIP in the Backups folder.";
    private boolean active, paused;
    private String room = "StartupRoom";

    // Called on the SDL thread after a successful room change.
    public void changeRoom(String next) {
        runOnUiThread(() -> {
            room = next;
            if (deck != null) deck.changeRoom(next);
        });
    }

    @Override protected String[] getLibraries() { return new String[]{"SDL2", "main"}; }

    @Override protected String[] getArguments() {
        File root = getExternalFilesDir(null);
        return new String[]{new File(root, "Game").getAbsolutePath(),
            "--save-dir", new File(root, "Saves/FB3").getAbsolutePath(), "--mouse-stick","right"};
    }

    public int[] safeInsets() { return new int[4]; }
    private static native void nativeMenuResult(int result);

    static native void nativePanel(int width,int shown);
    private static native void nativeOptions(int gain,boolean smooth);

    public void pushFrame(ByteBuffer data,int[] layout) {
        TouchDeck current=deck;
        if(current!=null) current.frame(data,layout);
    }

    private void attachMenu() {
        if(!paused || !active) return;
        if(lowerRoot!=null) menu.attach(lowerRoot,false);
        else menu.attach(findViewById(android.R.id.content),true);
    }

    public boolean showMenu(String json) {
        runOnUiThread(() -> {
            if(isFinishing() || isDestroyed()) { nativeMenuResult(1); return; }
            if(paused) return;
            paused=true;
            result=0;
            if(deck!=null) deck.paused(true);
            attachMenu();
            home(0);
        });
        return true;
    }

    private void home(int focus) {
        menu.show(new Page("Paused").tile("Resume","play",menu::close)
            .tile("Display","display",()->page(1)).tile("Audio","audio",()->page(2))
            .tile("Controls","pad",()->page(3)).tile("Saves","save",()->page(4))
            .dangerTile("Leave game","exit",()->page(5)).focus(focus));
    }

    private void page(int id) {
        Runnable back=()->home(id);
        Page section=new Page(new String[]{"","Display","Audio","Controls","Saves","Leave game?"}[id]).back(back);
        if(id==1) section.row("Filtering",()->smooth()?"Smooth":"Pixel",dir->{
            settings.edit().putBoolean("smooth",!smooth()).apply();
            nativeOptions(gain(),smooth());
        }).note("The upper picture keeps its original aspect ratio.");
        if(id==2) section.row("Volume",()->gain()+"%",dir->{
            settings.edit().putInt("gain",Math.max(0,Math.min(100,gain()+10*dir))).apply();
            nativeOptions(gain(),smooth());
        });
        if(id==3) section.row("Pointer tap",()->tapClick()?"Click":"Move",dir->{
            settings.edit().putBoolean("tap",!tapClick()).apply();
            if(deck!=null) deck.tapClick=tapClick();
        }).note("A confirms. B goes back. Use the right stick to aim and the triggers to click. L uses the light and R runs the fan.");
        if(id==4) section.note(()->backupNote).key("Back up","save",()->{
            backupNote=SaveBackup.create(getExternalFilesDir(null));
            menu.refresh();
        });
        if(id==5) section.note("Progress since the last save will be lost.")
            .key("Stay","back",back).primaryKey("Leave game","exit",()->{ result=1; menu.close(); });
        else section.key("Back","back",back);
        menu.show(section);
    }

    private int gain() { return settings.getInt("gain",100); }
    private boolean smooth() { return settings.getBoolean("smooth",false); }
    private boolean tapClick() { return settings.getBoolean("tap",true); }

    @Override public boolean dispatchKeyEvent(KeyEvent event) {
        if(!paused) return super.dispatchKeyEvent(event);
        if(event.getKeyCode()==KeyEvent.KEYCODE_VOLUME_UP || event.getKeyCode()==KeyEvent.KEYCODE_VOLUME_DOWN)
            return super.dispatchKeyEvent(event);
        menu.key(event);
        return true;
    }

    @Override public boolean dispatchGenericMotionEvent(MotionEvent event) {
        if(!paused) return super.dispatchGenericMotionEvent(event);
        menu.stick(event);
        return true;
    }

    @Override public boolean dispatchTouchEvent(MotionEvent event) {
        if(paused && lowerRoot!=null) return true;
        return super.dispatchTouchEvent(event);
    }

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        displays=getSystemService(DisplayManager.class);
        settings=getSharedPreferences("player",MODE_PRIVATE);
        nativeOptions(gain(),smooth());
        menu=new WiiDsMenuView(this,new ShiftSkin(),"Frickbear's 3",null,()->{
            menu.detach();
            paused=false;
            if(deck!=null) deck.paused(false);
            nativeMenuResult(result);
        });
    }

    @Override protected void onResume() {
        super.onResume();
        active = true;
        displays.registerDisplayListener(this, null);
        refreshPanel();
    }

    @Override protected void onPause() {
        active = false;
        displays.unregisterDisplayListener(this);
        if(paused) menu.detach();
        closePanel();
        super.onPause();
    }

    private void closePanel() {
        if (panel == null) return;
        deck.setDark(true);
        lowerRoot=null;
        panel.dismiss();
        panel = null;
        deck = null;
        nativePanel(0,0);
        attachMenu();
    }

    private void refreshPanel() {
        if (!active) return;
        if(getDisplay()==null || getDisplay().getDisplayId()!=Display.DEFAULT_DISPLAY) {
            closePanel();
            attachMenu();
            return;
        }
        Display lower = null;
        for (Display d : displays.getDisplays(DisplayManager.DISPLAY_CATEGORY_PRESENTATION)) {
            if (d.isValid() && d.getDisplayId() != getDisplay().getDisplayId()
                    && d.getState() != Display.STATE_OFF && "Screen-2".equals(d.getName())) lower = d;
        }
        if (panel != null && panel.isShowing() && lower != null
                && panel.getDisplay().getDisplayId() == lower.getDisplayId()) return;
        closePanel();
        if (lower == null) { attachMenu(); return; }
        panel = new Presentation(this, lower, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
        panel.getWindow().addFlags(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE);
        deck = new TouchDeck(panel.getContext(), () -> mSurface);
        deck.changeRoom(room);
        deck.paused(paused);
        deck.tapClick=tapClick();
        lowerRoot=new FrameLayout(panel.getContext());
        lowerRoot.addView(deck,new FrameLayout.LayoutParams(-1,-1));
        panel.setContentView(lowerRoot);
        try {
            panel.show();
            attachMenu();
            panel.getWindow().getInsetsController().hide(WindowInsets.Type.systemBars());
        } catch (WindowManager.InvalidDisplayException gone) {
            closePanel();
        }
    }

    public void onDisplayAdded(int id) { refreshPanel(); }
    public void onDisplayRemoved(int id) { refreshPanel(); }
    public void onDisplayChanged(int id) { refreshPanel(); }

    @Override protected void onDestroy() {
        super.onDestroy();
        if (isFinishing()) android.os.Process.killProcess(android.os.Process.myPid());
    }
}
