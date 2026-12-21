package org.gmrunner.app;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowActivity;

import java.io.*;
import java.util.function.BooleanSupplier;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=34)
public class PickerTest {
    private static View find(View view,String label) {
        if(view instanceof TextView && ((TextView)view).getText().toString().contains(label)) return view;
        if(view instanceof ViewGroup group) for(int i=0;i<group.getChildCount();i++) {
            View child=find(group.getChildAt(i),label);
            if(child!=null) return child;
        }
        return null;
    }
    private static void waitFor(BooleanSupplier test) throws Exception {
        long deadline=System.nanoTime()+120_000_000_000L;
        do {
            shadowOf(Looper.getMainLooper()).idle();
            if(test.getAsBoolean()) return;
            Thread.sleep(30);
        } while(System.nanoTime()<deadline);
        fail("Timed out waiting for import state");
    }
    @Test public void selectCancelRetryAndStart() throws Exception {
        try(var controller=Robolectric.buildActivity(ImportActivity.class).setup()) {
            ImportActivity activity=controller.get();
            View root=activity.findViewById(android.R.id.content);
            waitFor(()->find(root,"Import game ZIP")!=null);
            ShadowActivity host=shadowOf(activity);
            find(root,"Import game ZIP").performClick();
            var picker=host.getNextStartedActivityForResult();
            assertEquals(Intent.ACTION_OPEN_DOCUMENT,picker.intent.getAction());
            assertTrue(picker.intent.hasCategory(Intent.CATEGORY_OPENABLE));
            activity.onActivityResult(picker.requestCode,Activity.RESULT_CANCELED,null);
            assertTrue(find(root,"Import game ZIP").isEnabled());
            Uri uri=Uri.parse("content://picker/download");
            shadowOf(activity.getContentResolver()).registerInputStream(uri,new ByteArrayInputStream(new byte[]{5,3}));
            activity.onActivityResult(picker.requestCode,Activity.RESULT_OK,new Intent().setData(uri));
            waitFor(()->find(root,"download it again")!=null);
            assertFalse(activity.isFinishing());
            String file=System.getProperty("fb3.zip");
            if(file==null) return;
            find(root,"Import game ZIP").performClick();
            picker=host.getNextStartedActivityForResult();
            shadowOf(activity.getContentResolver()).registerInputStream(uri,new FileInputStream(file));
            controller.pause();
            activity.onActivityResult(picker.requestCode,Activity.RESULT_OK,new Intent().setData(uri));
            waitFor(()->find(root,"Game ready")!=null || find(root,"Import failed")!=null);
            assertNotNull(find(root,"Game ready"));
            assertFalse(activity.isFinishing());
            controller.resume();
            assertTrue(activity.isFinishing());
            assertEquals(GameActivity.class.getName(),host.getNextStartedActivity().getComponent().getClassName());
            assertTrue(GameImport.installed(activity.getExternalFilesDir(null)));
        }
    }
}
