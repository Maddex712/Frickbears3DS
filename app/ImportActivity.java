package org.gmrunner.app;

import android.app.Activity;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.concurrent.*;

// Keep SDL and the native game thread out of the picker and the installation transaction.
public final class ImportActivity extends Activity {
    private static final ExecutorService WORK=Executors.newSingleThreadExecutor();
    private static final int PICK=34, INK=0xff171717, SILVER=0xffc0c0c0, RED=0xffaf171b;
    private static final String GAME_URL="https://gamejolt.com/games/frickbears3/930477";
    private static final String GUIDE="Choose the original Windows 2.2.4 ZIP from Game Jolt. Leave it zipped. You’ll need 1 GB free for setup.";
    private final Handler main=new Handler(Looper.getMainLooper());
    private volatile boolean cancelled, destroyed;
    private boolean busy, resumed, ready, launching;
    private TextView message;
    private Button choose, download;
    private ProgressBar progress;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        if(!isTaskRoot() && Intent.ACTION_MAIN.equals(getIntent().getAction())
                && getIntent().hasCategory(Intent.CATEGORY_LAUNCHER)) {
            finish();
            return;
        }
        getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.BLACK));
        // An activity recreated while the picker is open may get its result before this check.
        WORK.execute(()->{
            File root=getExternalFilesDir(null);
            boolean found=root!=null && GameImport.installed(root);
            if(root!=null) {
                try { GameImport.discardStaging(root); } catch(IOException ignored) {}
            }
            main.post(()->{
                if(destroyed || busy || ready) return;
                if(found) startWhenReady();
                else showPicker(root==null?"Storage unavailable. Check device storage and try again.":GUIDE);
            });
        });
    }

    private void startWhenReady() {
        ready=true;
        if(launching || !resumed || isFinishing() || destroyed) return;
        launching=true;
        startActivity(new Intent(this,GameActivity.class));
        finish();
    }

    @Override protected void onResume() {
        super.onResume();
        resumed=true;
        if(ready) startWhenReady();
    }
    @Override protected void onPause() {
        resumed=false;
        super.onPause();
    }
    @Override protected void onDestroy() {
        destroyed=true;
        super.onDestroy();
    }
    @Override public void onBackPressed() {
        if(busy) cancel();
        else super.onBackPressed();
    }

    private void openPicker() {
        Intent request=new Intent(Intent.ACTION_OPEN_DOCUMENT)
            .addCategory(Intent.CATEGORY_OPENABLE).setType("*/*");
        // Android providers disagree about ZIP MIME types. Validate the actual bytes.
        try { startActivityForResult(request,PICK); }
        catch(ActivityNotFoundException e) { showPicker("Enable the Android Files app to select your ZIP."); }
    }

    @Override protected void onActivityResult(int request,int result,Intent intent) {
        super.onActivityResult(request,result,intent);
        if(request!=PICK || busy || ready || result!=RESULT_OK) return;
        Uri uri=intent==null?null:intent.getData();
        if(uri==null || !ContentResolver.SCHEME_CONTENT.equals(uri.getScheme())) {
            showPicker("Choose the ZIP from Downloads using the Android file picker.");
            return;
        }
        if(message==null) buildScreen();
        busy=true;
        cancelled=false;
        choose.setText("Cancel");
        download.setVisibility(View.GONE);
        progress.setVisibility(View.VISIBLE);
        progress.setProgress(0);
        message.setText("Opening ZIP…");
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        WORK.execute(()->importFrom(uri));
    }

    private void importFrom(Uri uri) {
        try {
            File root=getExternalFilesDir(null);
            if(root==null) throw new GameImport.Problem("Device storage unavailable. Check storage and try again.");
            try(InputStream source=getContentResolver().openInputStream(uri);
                InputStream defaults=getAssets().open("gmrunner.ini")) {
                if(source==null) throw new FileNotFoundException();
                GameImport.install(root,source,defaults,new GameImport.Progress() {
                    int last=-1;
                    @Override public void update(String phase,int percent) throws InterruptedIOException {
                        if(cancelled || destroyed) throw new InterruptedIOException();
                        if(percent==last) return;
                        last=percent;
                        main.post(()->{
                            if(destroyed || cancelled || !busy) return;
                            progress.setProgress(percent);
                            message.setText(phase+"   "+percent+"%");
                        });
                    }
                });
            }
            main.post(()->{
                if(destroyed) return;
                busy=false;
                progress.setProgress(100);
                message.setText("Game ready");
                startWhenReady();
            });
        } catch(GameImport.Problem error) {
            failed(error.getMessage());
        } catch(IOException | RuntimeException error) {
            failed("Import failed. Check that the ZIP is in Downloads and you have 1 GB free, then try again.");
        }
    }

    private void failed(String error) {
        main.post(()->{
            if(!destroyed) showPicker(cancelled?"Import canceled. Choose a ZIP to try again.":error);
        });
    }

    private void cancel() {
        cancelled=true;
        choose.setEnabled(false);
        message.setText("Canceling import…");
    }

    private void showPicker(String text) {
        busy=false;
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        if(message==null) buildScreen();
        message.setText(text);
        progress.setVisibility(View.GONE);
        choose.setEnabled(true);
        choose.setText("Import game ZIP");
        download.setVisibility(View.VISIBLE);
        choose.requestFocus();
    }

    private int dp(int n) { return Math.round(n*getResources().getDisplayMetrics().density); }

    private TextView text(String label,int size,int color) {
        TextView view=new TextView(this);
        view.setText(label);
        view.setTextColor(color);
        view.setTextSize(size);
        view.setGravity(Gravity.CENTER_VERTICAL);
        view.setTypeface(Typeface.MONOSPACE,Typeface.BOLD);
        return view;
    }

    private Button button(String label) {
        Button view=new Button(this);
        view.setBackground(new Bevel(true));
        view.setText(label);
        view.setTextSize(16);
        view.setAllCaps(false);
        view.setTextColor(INK);
        view.setTypeface(Typeface.DEFAULT_BOLD);
        view.setPadding(dp(12),dp(12),dp(12),dp(12));
        view.setMinHeight(dp(54));
        return view;
    }

    private void buildScreen() {
        ScrollView scroll=new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(0xff141414);
        LinearLayout center=new LinearLayout(this);
        center.setGravity(Gravity.CENTER);
        center.setPadding(dp(14),dp(12),dp(14),dp(12));
        scroll.addView(center,new ScrollView.LayoutParams(-1,-2));
        LinearLayout panel=new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setBackground(new Bevel(false));
        panel.setPadding(dp(10),dp(10),dp(10),dp(14));
        center.addView(panel,new LinearLayout.LayoutParams(Math.min(dp(580),
                getResources().getDisplayMetrics().widthPixels-dp(28)),-2));

        TextView title=text("Frickbear’s 3 DS",19,Color.WHITE);
        title.setBackgroundColor(INK);
        title.setPadding(dp(14),dp(8),dp(14),dp(8));
        title.setCompoundDrawablesWithIntrinsicBounds(new Indicator(),null,null,null);
        title.setCompoundDrawablePadding(dp(10));
        panel.addView(title);
        message=text(GUIDE,15,INK);
        message.setTypeface(Typeface.DEFAULT);
        message.setPadding(dp(10),dp(16),dp(10),dp(16));
        panel.addView(message);
        progress=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
        progress.setProgressTintList(android.content.res.ColorStateList.valueOf(RED));
        progress.setMax(100);
        panel.addView(progress,new LinearLayout.LayoutParams(-1,dp(18)));
        LinearLayout controls=new LinearLayout(this);
        choose=button("Import game ZIP");
        choose.setOnClickListener(v->{ if(busy) cancel(); else openPicker(); });
        download=button("Open Game Jolt");
        download.setOnClickListener(v->{
            try { startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(GAME_URL))); }
            catch(ActivityNotFoundException absent) { showPicker("Open "+GAME_URL+" in a browser to get the ZIP."); }
        });
        controls.addView(choose,new LinearLayout.LayoutParams(0,-2,1));
        LinearLayout.LayoutParams second=new LinearLayout.LayoutParams(0,-2,1);
        second.leftMargin=dp(8);
        controls.addView(download,second);
        panel.addView(controls);
        setContentView(scroll);
    }

    private class Bevel extends Drawable {
        final boolean interactive;
        final Paint paint=new Paint();
        Bevel(boolean interactive) { this.interactive=interactive; }
        @Override public boolean isStateful() { return interactive; }
        @Override protected boolean onStateChange(int[] state) { invalidateSelf(); return true; }
        @Override public void draw(Canvas canvas) {
            boolean pressed=false,focused=false;
            for(int state:getState()) {
                pressed|=state==android.R.attr.state_pressed;
                focused|=state==android.R.attr.state_focused;
            }
            Rect r=getBounds();
            float d=Math.max(1,dp(2));
            paint.setColor(pressed?Color.WHITE:INK);
            canvas.drawRect(r,paint);
            paint.setColor(pressed?INK:Color.WHITE);
            canvas.drawRect(r.left,r.top,r.right-d,r.bottom-d,paint);
            paint.setColor(pressed?0xffffbb60:interactive && focused?0xfffff2d9:SILVER);
            canvas.drawRect(r.left+d,r.top+d,r.right-d,r.bottom-d,paint);
            if(interactive && focused) {
                paint.setColor(RED);
                canvas.drawRect(r.left+d,r.top+d,r.left+3*d,r.bottom-d,paint);
            }
        }
        @Override public void setAlpha(int alpha) {}
        @Override public void setColorFilter(ColorFilter filter) {}
        @Override public int getOpacity() { return PixelFormat.OPAQUE; }
    }
    private final class Indicator extends android.graphics.drawable.ColorDrawable {
        Indicator() { super(0xfffa2525); }
        @Override public int getIntrinsicHeight() { return dp(11); }
        @Override public int getIntrinsicWidth() { return dp(11); }
    }
}
