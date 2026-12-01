package br.dt.iqdemo;
import android.media.projection.MediaProjectionConfig;
import android.media.projection.MediaProjectionManager;
import android.content.Intent;
import android.os.Build;

// API 37 public SDK methods. Reflection is only for compile-SDK 35 compatibility.
// No hidden APIs, permission overrides or fallback to whole-display capture.
final class AppOnlyProjection {
    static Intent intent(MediaProjectionManager manager)throws Exception{
        if(Build.VERSION.SDK_INT<37||manager==null)throw new IllegalStateException("API_37_NECESSARIA");
        Class<?> builder=Class.forName("android.media.projection.MediaProjectionConfig$Builder");
        Object b=builder.getConstructor().newInstance();
        Class<?> config=MediaProjectionConfig.class;
        int app=config.getField("PROJECTION_SOURCE_APP").getInt(null);
        int display=config.getField("PROJECTION_SOURCE_DISPLAY").getInt(null);
        int content=config.getField("PROJECTION_SOURCE_APP_CONTENT").getInt(null);
        java.lang.reflect.Method enable=builder.getMethod("setSourceEnabled",int.class,boolean.class);
        enable.invoke(b,app,true);enable.invoke(b,display,false);enable.invoke(b,content,false);
        builder.getMethod("setInitiallySelectedSource",int.class).invoke(b,app);
        builder.getMethod("setAudioRequested",boolean.class).invoke(b,false);
        MediaProjectionConfig c=(MediaProjectionConfig)builder.getMethod("build").invoke(b);
        int sources=((Integer)config.getMethod("getProjectionSources").invoke(c)).intValue();
        if(app!=ProjectionChecks.APP_SOURCE||!ProjectionChecks.appOnly(Build.VERSION.SDK_INT,sources))throw new IllegalStateException("FONTE_EXCLUSIVA_NAO_CONFIRMADA");
        return manager.createScreenCaptureIntent(c);
    }
}
