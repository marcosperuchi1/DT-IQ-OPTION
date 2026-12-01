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

/** Bounded callback probe. Never acquires or reads pixels. No trading or accessibility actions. */
public final class ProjectionProbeService extends Service {
    static boolean running;
    private static ProjectionProbeService current;
    private static final String CHANNEL="dt_android_probe_progress_v2",DONE="dt_android_probe_done",STOP="br.dt.iqdemo.STOP_PROBE";
    private static final int NOTICE=853,FINAL_NOTICE=854;
    private final Handler h=new Handler(Looper.getMainLooper());
    private MediaProjection projection;
    private VirtualDisplay display;
    private SurfaceTexture texture;
    private Surface surface;
    private Intent token;
    private int resultCode,resizeEvents,visibilityEvents,frameEvents,noticeUpdates;
    private long began,projectionBegan;
    private int lastSecond=-1;
    private String phase="NAO_INICIADO",errorKind="NENHUM";
    private boolean tokenAccepted,callbackRegistered,textureCreated,surfaceCreated,displayCreated;
    private boolean ending,started,visibleEver,completionRequested;
    static boolean projectionReady(){return current!=null&&current.started;}
    static long remainingMs(){return current==null||!current.started?ProbeTiming.LIMIT_MS:ProbeTiming.remaining(SystemClock.elapsedRealtime(),current.projectionBegan);}
    static void cancel(String why){if(current!=null&&running)current.end(why);}
    private final MediaProjection.Callback callbacks=new MediaProjection.Callback(){
        @Override public void onStop(){end("COMPARTILHAMENTO_ENCERRADO_ANDROID");}
        @Override public void onCapturedContentResize(int w,int height){if(!ending)resizeEvents++;}
        @Override public void onCapturedContentVisibilityChanged(boolean shown){if(!ending){visibilityEvents++;if(shown)visibleEver=true;}}
    };
    private final Runnable pulse=new Runnable(){public void run(){
        if(ending)return;
        long now=SystemClock.elapsedRealtime();
        if(!ProbeTiming.mayStart(ProjectionProbeActivity.armed(),State.active())){end("TELA_DT_NAO_ATIVA");return;}
        if(!started){
            if(now-began>=ProbeTiming.STARTUP_MS){end("TEMPO_INICIO_EXCEDIDO");return;}
            beginProjection();
        }
        if(ending)return;
        long remaining=ProbeTiming.remaining(SystemClock.elapsedRealtime(),projectionBegan);
        if(remaining==0){end(ProbeTiming.completion(resizeEvents,visibilityEvents,visibleEver,frameEvents));return;}
        int second=ProbeTiming.seconds(remaining);
        if(second!=lastSecond){lastSecond=second;try{getSystemService(NotificationManager.class).notify(NOTICE,notification(remaining,true));noticeUpdates++;}catch(RuntimeException ignored){}}
        h.postDelayed(this,200);
    }};
    @Override public IBinder onBind(Intent i){return null;}
    private Notification notification(long remaining,boolean counting){
        PendingIntent off=PendingIntent.getService(this,NOTICE,new Intent(this,ProjectionProbeService.class).setAction(STOP),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
        int seconds=ProbeTiming.seconds(remaining);
        Notification.Builder b=new Notification.Builder(this,CHANNEL).setSmallIcon(android.R.drawable.ic_menu_info_details)
            .setContentTitle(counting?"DT • Restam "+seconds+" segundos":"DT • Iniciando autoteste")
            .setContentText("Tela neutra do DT • sem leitura de pixels")
            .setVisibility(Notification.VISIBILITY_PRIVATE).setOngoing(true).setOnlyAlertOnce(true)
            .addAction(new Notification.Action.Builder(null,"Encerrar",off).build());
        if(counting)b.setCategory(Notification.CATEGORY_PROGRESS).setWhen(System.currentTimeMillis()+remaining).setShowWhen(true)
            .setUsesChronometer(true).setChronometerCountDown(true).setProgress(15,15-seconds,false);
        return b.build();
    }
    @Override public int onStartCommand(Intent i,int flags,int id){
        if(i!=null&&STOP.equals(i.getAction())){end("ENCERRADO_USUARIO");return START_NOT_STICKY;}
        if(running){end("SESSAO_DUPLICADA");return START_NOT_STICKY;}
        if(i==null||Build.VERSION.SDK_INT<37||State.active()){stopSelf();return START_NOT_STICKY;}
        resultCode=i.getIntExtra("resultCode",Activity.RESULT_CANCELED);token=i.getParcelableExtra("permission",Intent.class);
        if(resultCode!=Activity.RESULT_OK||token==null){stopSelf();return START_NOT_STICKY;}
        began=SystemClock.elapsedRealtime();running=true;current=this;
        phase="PREPARAR_NOTIFICACOES";
        try{
            NotificationManager nm=getSystemService(NotificationManager.class);
            NotificationChannel progress=new NotificationChannel(CHANNEL,"DT • Contagem do autoteste",NotificationManager.IMPORTANCE_DEFAULT);progress.setSound(null,null);progress.enableVibration(false);nm.createNotificationChannel(progress);
            NotificationChannel done=new NotificationChannel(DONE,"DT • Autoteste concluído",NotificationManager.IMPORTANCE_DEFAULT);done.enableVibration(true);nm.createNotificationChannel(done);nm.cancel(FINAL_NOTICE);
            if(!nm.areNotificationsEnabled()||nm.getNotificationChannel(CHANNEL).getImportance()==NotificationManager.IMPORTANCE_NONE)throw new IllegalStateException();
            phase="INICIAR_SERVICO_FOREGROUND";
            startForeground(NOTICE,notification(ProbeTiming.LIMIT_MS,false),ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION);
            noticeUpdates++;
            h.post(pulse);
        }catch(RuntimeException e){errorKind=ProbeTiming.errorCategory(e);end("FALHA_INICIO_AUTOTESTE");}
        return START_NOT_STICKY;
    }
    private void beginProjection(){
        if(!ProbeTiming.mayStart(ProjectionProbeActivity.armed(),State.active())){end("TELA_DT_NAO_ATIVA");return;}
        try{
            phase="OBTER_MEDIA_PROJECTION";
            projection=getSystemService(MediaProjectionManager.class).getMediaProjection(resultCode,token);token=null;
            if(projection==null){errorKind="RETORNO_NULO";end("FALHA_PROJECAO_AUTOTESTE");return;}
            tokenAccepted=true;
            phase="REGISTRAR_CALLBACK";
            projection.registerCallback(callbacks,h);callbackRegistered=true;
            phase="CRIAR_SURFACE_TEXTURE";
            texture=new SurfaceTexture(false);textureCreated=true;
            phase="CONFIGURAR_BUFFER_E_LISTENER";
            texture.setDefaultBufferSize(320,240);
            texture.setOnFrameAvailableListener(t->{if(!ending&&ProjectionProbeActivity.armed()&&frameEvents<1000)frameEvents++;},h);
            phase="CRIAR_SURFACE";
            surface=new Surface(texture);surfaceCreated=true;
            phase="CRIAR_DISPLAY_VIRTUAL";
            display=projection.createVirtualDisplay("DT-neutral-probe",320,240,160,DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,surface,null,h);
            if(display==null){errorKind="RETORNO_NULO";end("FALHA_PROJECAO_AUTOTESTE");return;}
            displayCreated=true;phase="PROJECAO_ATIVA";
            projectionBegan=SystemClock.elapsedRealtime();started=true;
        }catch(RuntimeException|LinkageError e){errorKind=ProbeTiming.errorCategory(e);end("FALHA_PROJECAO_AUTOTESTE");}
    }
    private void end(String reason){
        if(ending)return;ending=true;h.removeCallbacks(pulse);token=null;
        long now=SystemClock.elapsedRealtime();
        long elapsed=running?Math.max(0L,now-began):0;
        long duration=started?Math.max(0L,now-projectionBegan):0;
        if(display!=null){try{display.setSurface(null);}catch(RuntimeException ignored){}try{display.release();}catch(RuntimeException ignored){}display=null;}
        if(surface!=null){surface.release();surface=null;}
        if(texture!=null){texture.setOnFrameAvailableListener(null);texture.release();texture=null;}
        MediaProjection p=projection;projection=null;if(p!=null){try{p.unregisterCallback(callbacks);}catch(RuntimeException ignored){}try{p.stop();}catch(RuntimeException ignored){}}
        stopForeground(STOP_FOREGROUND_REMOVE);
        if(running){
            try{
                NotificationManager nm=getSystemService(NotificationManager.class);
                NotificationChannel ch=nm.getNotificationChannel(DONE);
                if(nm.areNotificationsEnabled()&&ch!=null&&ch.getImportance()!=NotificationManager.IMPORTANCE_NONE){
                    Intent open=new Intent(this,ProjectionProbeActivity.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);
                    PendingIntent view=PendingIntent.getActivity(this,FINAL_NOTICE,open,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
                    nm.notify(FINAL_NOTICE,new Notification.Builder(this,DONE).setSmallIcon(android.R.drawable.ic_menu_info_details)
                        .setContentTitle("DT • Autoteste encerrado").setContentText(reason+" • Exporte o JSON")
                        .setContentIntent(view).setAutoCancel(true).setVisibility(Notification.VISIBILITY_PRIVATE).build());completionRequested=true;
                }
            }catch(RuntimeException ignored){}
            try{
                JSONObject j=new JSONObject();j.put("tipo","AUTOTESTE_ANDROID_TELA_NEUTRA_DT");j.put("versao_instalada",AppVersion.name());j.put("codigo_versao_instalada",AppVersion.code());j.put("android_api",Build.VERSION.SDK_INT);
                j.put("limite_projecao_ms",ProbeTiming.LIMIT_MS);j.put("duracao_ms",elapsed);j.put("duracao_projecao_ms",duration);j.put("projecao_iniciada",started);
                j.put("callbacks_dimensoes",resizeEvents);j.put("callbacks_visibilidade",visibilityEvents);j.put("visibilidade_observada",visibleEver);j.put("avisos_buffer_disponivel",frameEvents);
                j.put("atualizacoes_notificacao_solicitadas",noticeUpdates);j.put("notificacao_final_solicitada",completionRequested);
                j.put("etapa_final",phase);j.put("categoria_erro",errorKind);
                j.put("token_aceito",tokenAccepted);j.put("callback_registrado",callbackRegistered);j.put("textura_criada",textureCreated);j.put("superficie_criada",surfaceCreated);j.put("display_virtual_criado",displayCreated);
                j.put("fim",reason);j.put("pixels_lidos",0);j.put("imagens_exportadas",0);j.put("ordens_enviadas",0);j.put("pacote_fonte_confirmado_pelo_token",false);j.put("nota","Autoteste em tela neutra, iniciado por segundo toque após autorização. Notificação solicitada não prova exibição pelo Android. Não autentica fonte, conteúdo ou preços.");
                getSharedPreferences("projection_probe_v1",MODE_PRIVATE).edit().putString("report",j.toString(2)).apply();
            }catch(Exception ignored){}
        }
        running=false;current=null;ProjectionProbeActivity.completed();stopSelf();
    }
    @Override public void onDestroy(){end("SERVICO_ENCERRADO");super.onDestroy();}
}
