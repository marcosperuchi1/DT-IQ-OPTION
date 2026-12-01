package br.dt.iqdemo;

import android.app.*;
import android.content.*;
import android.content.pm.ServiceInfo;
import android.graphics.SurfaceTexture;
import android.hardware.display.DisplayManager;
import android.hardware.display.VirtualDisplay;
import android.media.projection.MediaProjection;
import android.media.projection.MediaProjectionManager;
import android.os.*;
import android.view.Surface;
import org.json.JSONObject;

/** Output-surface callback probe. No image reader, buffer acquisition, pixel reads or external actions. */
public final class ProjectionProbeService extends Service {
    static boolean running;
    private static final String CHANNEL="dt_android_probe", STOP="br.dt.iqdemo.STOP_PROBE";
    private static final long LIMIT=15000L;
    private final Handler h=new Handler(Looper.getMainLooper());
    private MediaProjection projection;
    private VirtualDisplay display;
    private SurfaceTexture texture;
    private Surface surface;
    private Intent token;
    private int resultCode,resizeEvents,visibilityEvents,frameEvents;
    private long began;
    private boolean ending,started,visibleEver;
    private final MediaProjection.Callback callbacks=new MediaProjection.Callback(){
        @Override public void onStop(){end("COMPARTILHAMENTO_ENCERRADO_ANDROID");}
        @Override public void onCapturedContentResize(int w,int height){if(!ending)resizeEvents++;}
        @Override public void onCapturedContentVisibilityChanged(boolean shown){if(!ending){visibilityEvents++;if(shown)visibleEver=true;}}
    };
    private final Runnable pulse=new Runnable(){public void run(){
        if(ending)return;
        long elapsed=SystemClock.elapsedRealtime()-began;
        if(elapsed>=LIMIT){end("LIMITE_AUTOTESTE");return;}
        if(!ProjectionProbeActivity.foreground()||State.active()){
            if(started||elapsed>=3000){end("TELA_DT_NAO_ATIVA");return;}
        }else if(!started){beginProjection();}
        if(!ending&&resizeEvents>0&&visibilityEvents>0&&visibleEver&&frameEvents>0){end("CALLBACKS_E_BUFFER_OBSERVADOS");return;}
        if(!ending)h.postDelayed(this,200);
    }};
    @Override public IBinder onBind(Intent i){return null;}
    @Override public int onStartCommand(Intent i,int flags,int id){
        if(i!=null&&STOP.equals(i.getAction())){end("ENCERRADO_USUARIO");return START_NOT_STICKY;}
        if(running){end("SESSAO_DUPLICADA");return START_NOT_STICKY;}
        if(i==null||Build.VERSION.SDK_INT<37||State.active()){stopSelf();return START_NOT_STICKY;}
        resultCode=i.getIntExtra("resultCode",Activity.RESULT_CANCELED);
        token=i.getParcelableExtra("permission",Intent.class);
        if(resultCode!=Activity.RESULT_OK||token==null){stopSelf();return START_NOT_STICKY;}
        began=SystemClock.elapsedRealtime();running=true;
        try{
            NotificationManager nm=getSystemService(NotificationManager.class);
            nm.createNotificationChannel(new NotificationChannel(CHANNEL,"DT • Autoteste Android",NotificationManager.IMPORTANCE_LOW));
            if(!nm.areNotificationsEnabled()||nm.getNotificationChannel(CHANNEL).getImportance()==NotificationManager.IMPORTANCE_NONE)throw new IllegalStateException();
            PendingIntent off=PendingIntent.getService(this,853,new Intent(this,ProjectionProbeService.class).setAction(STOP),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
            Notification n=new Notification.Builder(this,CHANNEL).setSmallIcon(android.R.drawable.ic_menu_info_details).setContentTitle("DT • Autoteste Android").setContentText("Até 15 s, sem leitura de pixels").setVisibility(Notification.VISIBILITY_PRIVATE).setOngoing(true).addAction(new Notification.Action.Builder(null,"Encerrar",off).build()).build();
            startForeground(853,n,ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION);
            h.post(pulse);
        }catch(RuntimeException e){end("FALHA_INICIO_AUTOTESTE");}
        return START_NOT_STICKY;
    }
    private void beginProjection(){
        try{
            projection=getSystemService(MediaProjectionManager.class).getMediaProjection(resultCode,token);token=null;
            if(projection==null)throw new IllegalStateException();
            projection.registerCallback(callbacks,h);
            // Detached texture only signals buffer availability. Never attach to GL or consume pixels.
            texture=new SurfaceTexture(false);texture.setDefaultBufferSize(320,240);
            texture.setOnFrameAvailableListener(t->{if(!ending&&ProjectionProbeActivity.foreground()&&frameEvents<1000)frameEvents++;},h);
            surface=new Surface(texture);
            display=projection.createVirtualDisplay("DT-neutral-probe",320,240,160,DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,surface,null,h);
            if(display==null)throw new IllegalStateException();
            started=true;
        }catch(RuntimeException|LinkageError e){end("FALHA_PROJECAO_AUTOTESTE");}
    }
    private void end(String reason){
        if(ending)return;ending=true;h.removeCallbacks(pulse);token=null;
        if(display!=null){try{display.setSurface(null);display.release();}catch(RuntimeException ignored){}display=null;}
        if(surface!=null){surface.release();surface=null;}
        if(texture!=null){texture.setOnFrameAvailableListener(null);texture.release();texture=null;}
        MediaProjection p=projection;projection=null;if(p!=null){try{p.unregisterCallback(callbacks);}catch(RuntimeException ignored){}try{p.stop();}catch(RuntimeException ignored){}}
        if(running){try{
            JSONObject j=new JSONObject();j.put("tipo","AUTOTESTE_ANDROID_TELA_NEUTRA_DT");j.put("versao_instalada",AppVersion.name());j.put("codigo_versao_instalada",AppVersion.code());j.put("android_api",Build.VERSION.SDK_INT);
            j.put("duracao_ms",Math.min(LIMIT,Math.max(0,SystemClock.elapsedRealtime()-began)));j.put("projecao_iniciada",started);j.put("callbacks_dimensoes",resizeEvents);j.put("callbacks_visibilidade",visibilityEvents);j.put("visibilidade_observada",visibleEver);j.put("avisos_buffer_disponivel",frameEvents);
            j.put("fim",reason);j.put("pixels_lidos",0);j.put("imagens_exportadas",0);j.put("ordens_enviadas",0);j.put("pacote_fonte_confirmado_pelo_token",false);j.put("nota","Teste isolado de compatibilidade de callbacks com superfície. Não comprova origem do buffer, conteúdo, autorização de captura da IQ Option ou preços.");
            getSharedPreferences("projection_probe_v1",MODE_PRIVATE).edit().putString("report",j.toString(2)).apply();
        }catch(Exception ignored){}}
        running=false;stopForeground(STOP_FOREGROUND_REMOVE);stopSelf();
    }
    @Override public void onDestroy(){end("SERVICO_ENCERRADO");super.onDestroy();}
}
