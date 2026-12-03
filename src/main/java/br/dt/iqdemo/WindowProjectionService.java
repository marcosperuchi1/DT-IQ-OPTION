package br.dt.iqdemo;
import android.app.*;
import android.content.*;
import android.content.pm.ServiceInfo;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.SurfaceTexture;
import android.view.Surface;
import android.hardware.display.DisplayManager;
import android.hardware.display.VirtualDisplay;
import android.media.Image;
import android.media.ImageReader;
import android.media.projection.MediaProjection;
import android.media.projection.MediaProjectionManager;
import android.os.*;
import android.view.WindowManager;
import java.util.Arrays;

public final class WindowProjectionService extends Service {
    private static final String CHANNEL="dt_window_projection_084",STOP="br.dt.iqdemo.STOP_PROJECTION";
    private static final int NOTICE=384;
    private final Handler h=new Handler(Looper.getMainLooper());
    private MediaProjection projection;private VirtualDisplay display;private ImageReader reader;
    private LiveVision.Session session;
    private boolean scaleTapRequested,prepareChartRequested;
    private java.util.List<ScaleStripPixels.Template> scaleTemplates;
    private SurfaceTexture technicalTexture;private Surface technicalSurface;
    private long technicalSince;
    private final Runnable technicalDeadline=()->{
        if(!this.ending&&technicalTexture!=null){
            closeTechnical("CALLBACKS_INCOMPLETOS");end("TEMPO_LIMITE_CALLBACKS_ANDROID");
        }
    };
    private final VirtualDisplay.Callback displayCallback=new VirtualDisplay.Callback(){
        @Override public void onPaused(){if(!ending&&session!=null)session.displayPaused++;}
        @Override public void onResumed(){if(!ending&&session!=null)session.displayResumed++;}
        @Override public void onStopped(){if(!ending&&session!=null){session.displayStopped++;end("DISPLAY_VIRTUAL_ENCERRADO_ANDROID");}}
    };
    private boolean ending,visible,resizeSeen;
    private int contentW,contentH,density;
    private long pendingSince,begin,limitMs;
    private String startupPhase="NAO_INICIADO",startupError="NENHUM",requestedPackage="";
    private boolean validatedRequest;
    private int pendingWindow=-1;
    private final Runnable pulse=new Runnable(){public void run(){tick();if(!ending)h.postDelayed(this,500);}};
    private final MediaProjection.Callback callback=new MediaProjection.Callback(){
        @Override public void onStop(){end("COMPARTILHAMENTO_ENCERRADO_PELO_ANDROID");}
        @Override public void onCapturedContentResize(int w,int height){
            if(ending)return;
            if(session!=null)session.resizeCallbacks++;
            if(!ProjectionChecks.dimensions(w,height)){end("DIMENSOES_COMPARTILHADAS_INVALIDAS");return;}
            if(resizeSeen&&(w!=contentW||height!=contentH)&&session!=null&&session.attempts>0){end("DIMENSOES_ALTERADAS");return;}
            contentW=w;contentH=height;resizeSeen=true;if(session!=null)session.projectionResize=true;
        }
        @Override public void onCapturedContentVisibilityChanged(boolean shown){
            if(ending)return;
            visible=shown;if(session!=null){session.visibilityCallbacks++;session.projectionVisibilitySeen=true;session.projectionVisibleNow=shown;if(shown)session.projectionVisible=true;}
            if(!shown&&session!=null&&session.attempts>0)end("JANELA_COMPARTILHADA_NAO_VISIVEL");
        }
    };
    @Override public IBinder onBind(Intent i){return null;}
    private Notification notification(){
        Intent stop=new Intent(this,WindowProjectionService.class).setAction(STOP);
        PendingIntent off=PendingIntent.getService(this,384,stop,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
        Intent open=new Intent(this,IqVisualActivity.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent view=PendingIntent.getActivity(this,385,open,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
        return new Notification.Builder(this,CHANNEL).setSmallIcon(android.R.drawable.ic_menu_info_details)
            .setContentTitle("DT: janela compartilhada por até "+(limitMs/1000L)+" s").setContentText(prepareChartRequested?"Preparação visual 1H e M1 — etapa de escala, não abra notificações":scaleTapRequested?"Teste de escala 1H — máximo um toque, sem ordens":"Somente diagnóstico local, sem áudio ou ordens")
            .setContentIntent(view).addAction(new Notification.Action.Builder(null,"Encerrar",off).build()).setOngoing(true)
            .setVisibility(Notification.VISIBILITY_PRIVATE).setCategory(Notification.CATEGORY_SERVICE).build();
    }
    @Override public int onStartCommand(Intent i,int flags,int id){
        if(i==null){end("SEM_AUTORIZACAO");return START_NOT_STICKY;}
        if(STOP.equals(i.getAction())){end("ENCERRADO_PELO_USUARIO");return START_NOT_STICKY;}
        if(session!=null||projection!=null){end("SESSAO_DUPLICADA");return START_NOT_STICKY;}
        String pkg=i.getStringExtra("pkg"),asset=i.getStringExtra("asset"),mode=i.getStringExtra("mode");
        int period=i.getIntExtra("period",0);int[] crop=i.getIntArrayExtra("crop");
        boolean scaleOnly=i.getBooleanExtra("scaleOnly",false);
        scaleTapRequested=i.getBooleanExtra("scaleTap",false);
        prepareChartRequested=i.getBooleanExtra("prepareChart",false);
        limitMs=i.getLongExtra("durationMs",0L);
        Intent token=i.getParcelableExtra("permission",Intent.class);
        int result=i.getIntExtra("resultCode",Activity.RESULT_CANCELED);
        boolean cropOk=scaleOnly?period==0&&ScaleStripProjection.authorized(pkg,limitMs,crop):
            period>=1&&period<=3600&&crop!=null&&crop.length==4&&ChartPixels.validCrop(crop[0],crop[1],crop[2],crop[3])&&crop[0]>=8&&crop[1]>=14&&crop[2]<=80&&crop[3]<=85;
        if(prepareChartRequested&&(!scaleOnly||!scaleTapRequested||!ChartNavigation.PACKAGE.equals(pkg)||!"EUR/USD".equals(asset)||!"Blitz".equals(mode))){end("AUTORIZACAO_PREPARACAO_INVALIDA");return START_NOT_STICKY;}
        if(scaleTapRequested&&(!scaleOnly||!ObserveService.scaleTapAvailable())){end("CAPACIDADE_OU_AUTORIZACAO_GESTO_INVALIDA");return START_NOT_STICKY;}
        if(!ProjectionChecks.validSessionLimit(limitMs)||Build.VERSION.SDK_INT<37||!Labels.allowed(pkg)||asset==null||Vision.value("ATIVO",asset).isEmpty()||mode==null||Vision.value("MODALIDADE",mode).isEmpty()||!cropOk||result!=Activity.RESULT_OK||token==null||!State.connected){
            end("PARAMETROS_OU_AUTORIZACAO_INVALIDOS");return START_NOT_STICKY;
        }
        requestedPackage=pkg;validatedRequest=true;startupPhase="PREPARAR_NOTIFICACAO";
        try{
            NotificationManager nm=getSystemService(NotificationManager.class);
            nm.createNotificationChannel(new NotificationChannel(CHANNEL,"DT - Compartilhamento de janela",NotificationManager.IMPORTANCE_LOW));
            if(!nm.areNotificationsEnabled()||nm.getNotificationChannel(CHANNEL).getImportance()==NotificationManager.IMPORTANCE_NONE)throw new IllegalStateException();
            startupPhase="INICIAR_SERVICO_FOREGROUND";
            startForeground(NOTICE,notification(),ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION);
            State.stopIfActive("Nova sessão de janela autorizada");State.clear();State.startProjection(pkg,mode,limitMs);
            if(scaleOnly)LiveVision.beginScaleProjection(pkg,asset,mode,limitMs,crop,scaleTapRequested);
            else LiveVision.beginProjection(asset,mode,period,crop[0],crop[1],crop[2],crop[3]);
            session=LiveVision.active();
            session.integratedPreparation=prepareChartRequested;
            if(prepareChartRequested)session.preparationHandoff="AGUARDANDO_ESCALA";
            begin=SystemClock.elapsedRealtime();
            session.projectionConsent=true;session.projectionLimitMs=limitMs;
            startupPhase="OBTER_MEDIA_PROJECTION";
            projection=getSystemService(MediaProjectionManager.class).getMediaProjection(result,token);
            if(projection==null)throw new IllegalStateException();
            startupPhase="REGISTRAR_CALLBACK";projection.registerCallback(callback,h);
            density=getResources().getDisplayMetrics().densityDpi;
            Rect bounds=getSystemService(WindowManager.class).getMaximumWindowMetrics().getBounds();
            // A display without an output surface does not give DT access to frames.
            int w=bounds.width(),height=bounds.height();
            if(!ProjectionChecks.dimensions(w,height))throw new IllegalStateException();
            startupPhase="CRIAR_DISPLAY_SEM_SUPERFICIE";
            display=projection.createVirtualDisplay("DT-local-window",w,height,density,DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,null,displayCallback,h);
            if(display==null)throw new IllegalStateException();
            session.projectionStarted=true;startupPhase="PROJECAO_ATIVA";h.post(pulse);
        }catch(RuntimeException|LinkageError e){startupError=ProbeTiming.errorCategory(e);end("FALHA_INICIO_PROJECAO_ANDROID");}
        return START_NOT_STICKY;
    }
    private void tick(){
        if(ending||session==null)return;
        if(SystemClock.elapsedRealtime()-begin>=limitMs||LiveVision.active()!=session){end("SESSAO_ENCERRADA");return;}
        if(session.attempts>=(session.scaleOnly?5:LiveVision.MAX_PROJECTION_ATTEMPTS)&&reader==null){end("LIMITE_DE_QUADROS");return;}
        session.projectionTicks++;
        if(!resizeSeen)session.waitingResizeTicks++;
        if(!visible)session.waitingVisibilityTicks++;
        ObserveService.ProjectionGate gate=ObserveService.checkProjection(session);
        if(!gate.ok){
            if(technicalTexture!=null){closeTechnical("CONTEXTO_PERDIDO");end(gate.reason);return;}
            if(gate.fatal||session.attempts>0){end(gate.reason);return;}
            LiveVision.blocked(session,gate.reason);return;
        }
        session.gateAllowedTicks++;
        if(session.firstGateAllowedMs<0)session.firstGateAllowedMs=SystemClock.elapsedRealtime()-begin;
        boolean matching=ProjectionChecks.match(contentW,contentH,gate.width,gate.height);
        ProjectionChecks.OutputStep step=ProjectionChecks.outputStep(gate.ok,resizeSeen,visible,matching,technicalTexture!=null,technicalTexture==null?0L:SystemClock.elapsedRealtime()-technicalSince);
        if(step!=ProjectionChecks.OutputStep.READY){
            if(session.attempts>0){end(step==ProjectionChecks.OutputStep.SIZE_MISMATCH?"DIMENSOES_NAO_CORRESPONDEM":"JANELA_NAO_DISPONIVEL");return;}
            if(step==ProjectionChecks.OutputStep.CONNECT_TECHNICAL){
                // One bounded handshake on the same display, only after ALL existing gates pass.
                if(session.technicalStarts!=0){end("INICIALIZACAO_TECNICA_JA_UTILIZADA");return;}
                connectTechnical(gate);return;
            }
            if(step==ProjectionChecks.OutputStep.TIMEOUT){closeTechnical("CALLBACKS_INCOMPLETOS");end("TEMPO_LIMITE_CALLBACKS_ANDROID");return;}
            if(step==ProjectionChecks.OutputStep.SIZE_MISMATCH){
                if(technicalTexture!=null){closeTechnical("DIMENSOES_INCOMPATIVEIS");end("DIMENSOES_NAO_CORRESPONDEM");return;}
                LiveVision.blocked(session,"DIMENSOES_NAO_CORRESPONDEM");return;
            }
            LiveVision.blocked(session,!resizeSeen?"AGUARDANDO_DIMENSOES_ANDROID":"AGUARDANDO_VISIBILIDADE_ANDROID");return;
        }
        if(technicalTexture!=null)closeTechnical("CALLBACKS_CONFIRMADOS");
        if(session.technicalStarts==0)session.technicalEnd="CALLBACKS_RECEBIDOS_SEM_SUPERFICIE_TECNICA";
        if(reader!=null){
            if(SystemClock.elapsedRealtime()-pendingSince>2000)end("QUADRO_NAO_RECEBIDO");
            return;
        }
        if(!LiveVision.due(session))return;
        try{
            display.resize(contentW,contentH,density);
            reader=ImageReader.newInstance(contentW,contentH,PixelFormat.RGBA_8888,2);
            reader.setOnImageAvailableListener(this::receive,h);
            pendingWindow=gate.window;pendingSince=SystemClock.elapsedRealtime();
            LiveVision.attempted(session);display.setSurface(reader.getSurface());
        }catch(RuntimeException|OutOfMemoryError e){end("FALHA_SUPERFICIE_LOCAL");}
    }
    private void connectTechnical(ObserveService.ProjectionGate gate){
        if(ending||session==null||!gate.ok||!ProjectionChecks.dimensions(gate.width,gate.height))return;
        session.technicalStarts++;technicalSince=SystemClock.elapsedRealtime();
        session.technicalEnd="AGUARDANDO_CALLBACKS";
        try{
            // The detached texture has no GL context and is never consumed. Android may queue
            // temporary graphics buffers, but this branch never acquires or reads their pixels.
            technicalTexture=new SurfaceTexture(false);
            technicalTexture.setDefaultBufferSize(gate.width,gate.height);
            technicalTexture.setOnFrameAvailableListener(t->{
                if(!ending&&technicalTexture==t&&session!=null&&session.technicalBufferSignals<1000)session.technicalBufferSignals++;
            },h);
            technicalSurface=new Surface(technicalTexture);
            display.resize(gate.width,gate.height,density);
            display.setSurface(technicalSurface);
            session.technicalAttached=true;
            h.postDelayed(technicalDeadline,Math.max(0L,ProjectionChecks.TECHNICAL_LIMIT_MS-(SystemClock.elapsedRealtime()-technicalSince)));
        }catch(RuntimeException|OutOfMemoryError e){
            session.technicalError=ProbeTiming.errorCategory(e);
            closeTechnical("FALHA_SUPERFICIE_TECNICA");
            end("FALHA_SUPERFICIE_TECNICA");
        }
    }
    private void closeTechnical(String reason){
        h.removeCallbacks(technicalDeadline);
        if(technicalTexture==null&&technicalSurface==null){
            if(session!=null&&session.technicalStarts>0&&"AGUARDANDO_CALLBACKS".equals(session.technicalEnd))session.technicalEnd=reason;
            return;
        }
        if(display!=null)try{display.setSurface(null);}catch(RuntimeException ignored){}
        Surface surface=technicalSurface;technicalSurface=null;
        SurfaceTexture texture=technicalTexture;technicalTexture=null;
        if(surface!=null)surface.release();
        if(texture!=null){texture.setOnFrameAvailableListener(null);texture.release();}
        if(session!=null){session.technicalEnd=reason;session.technicalDurationMs=Math.max(0L,SystemClock.elapsedRealtime()-technicalSince);}
    }
    private void receive(ImageReader source){
        if(ending||source!=reader)return;
        String stop=null;Image frame=null;int[] pixels=null;byte[] pooled=null;
        ScaleTapPlan.Target target=null;ObserveService.ProjectionGate tapGate=null;
        try{
            ObserveService.ProjectionGate before=ObserveService.checkProjection(session);
            if(LiveVision.active()!=session||!before.ok||!visible||!resizeSeen||pendingWindow!=before.window||!ProjectionChecks.match(contentW,contentH,before.width,before.height)){
                LiveVision.discarded(session,"CONTEXTO_ALTERADO_ANTES_DE_ADQUIRIR");end("CONTEXTO_ALTERADO_ANTES_DE_ADQUIRIR");return;
            }
            frame=source.acquireLatestImage();
            if(frame==null)return;
            ObserveService.ProjectionGate gate=ObserveService.checkProjection(session);
            if(LiveVision.active()!=session||!gate.ok||!visible||!resizeSeen||pendingWindow!=gate.window||!ProjectionChecks.match(frame.getWidth(),frame.getHeight(),gate.width,gate.height)||frame.getWidth()!=contentW||frame.getHeight()!=contentH){
                stop="QUADRO_DESCARTADO_CONTEXTO_ALTERADO";
            }else if(frame.getPlanes().length!=1||!frame.getCropRect().equals(new Rect(0,0,contentW,contentH))){
                stop="FORMATO_QUADRO_INCOMPATIVEL";
            }else{
                Image.Plane plane=frame.getPlanes()[0];
                ProjectionChecks.Sample sample=session.scaleOnly?
                    ScaleStripProjection.sample(plane.getBuffer(),contentW,contentH,plane.getRowStride(),plane.getPixelStride()):
                    ProjectionChecks.sample(plane.getBuffer(),contentW,contentH,plane.getRowStride(),plane.getPixelStride(),session.left,session.top,session.right,session.bottom);
                pixels=sample.pixels;pooled=sample.pooledColors;
                if(sample.dark){stop="QUADRO_ESCURECIDO_OU_INDISPONIVEL";}
                else if(session.scaleOnly){
                    if(scaleTemplates==null)scaleTemplates=ScaleImageActivity.templates();
                    ScaleStripPixels.Result scale=ScaleStripPixels.analyze(pixels,sample.width,sample.height,scaleTemplates);
                    LiveVision.recordScale(session,scale);
                    if(session.scaleTap!=null){
                        long now=SystemClock.elapsedRealtime();
                        target=session.scaleTap.observe(scale,sample.width,sample.height,gate.window,now,now-session.began);
                        tapGate=gate;
                    }
                }else{
                    ChartPixels.Result geometry=ChartPixels.analyze(pixels,sample.width,sample.height);
                    LiveVision.record(session,geometry,Vision.DEMO,"ROTULO_UNICO_COMPATIVEL_NAO_VERIFICADO",java.time.Instant.now().toString(),WickRefinement.refine(geometry,pooled));
                    if(!geometry.pattern)stop="SEM_PADRAO_GEOMETRICO";
                }
            }
        }catch(Exception|OutOfMemoryError e){stop="ERRO_PROCESSAMENTO_QUADRO";}
        finally{
            if(pixels!=null)Arrays.fill(pixels,0);
            if(pooled!=null)Arrays.fill(pooled,(byte)0);
            if(frame!=null){frame.close();detach();}
        }
        if(stop!=null){if(session!=null)LiveVision.discarded(session,stop);end(stop);return;}
        if(target!=null&&tapGate!=null&&!ending&&visible&&resizeSeen&&LiveVision.active()==session)
            ObserveService.attemptScaleTap(session,tapGate,target);
        if(session!=null&&session.scaleTap!=null&&session.scaleTap.terminal&&!ending)end(session.scaleTap.result);
    }
    private void detach(){
        if(display!=null)try{display.setSurface(null);}catch(RuntimeException ignored){}
        ImageReader old=reader;reader=null;
        if(old!=null){old.setOnImageAvailableListener(null,null);old.close();}
        pendingWindow=-1;
    }
    private void end(String reason){
        if(ending)return;ending=true;h.removeCallbacks(pulse);
        if(session!=null&&session.scaleTap!=null)session.scaleTap.ended();
        ObserveService.ProjectionGate handoff=null;
        boolean integrated=session!=null&&session.integratedPreparation;
        // Only the successful terminal readback, not timeout/cancellation,
        // may lead to the separately consented chart-only stage.
        if(integrated&&session==LiveVision.active()&&session.scaleTap!=null&&
            reason.equals(session.scaleTap.result)&&visible&&resizeSeen&&reader==null&&
            technicalSurface==null&&technicalTexture==null&&projection!=null&&display!=null){
            ObserveService.ProjectionGate fresh=ObserveService.checkProjection(session);
            if(fresh.ok&&ProjectionChecks.match(contentW,contentH,fresh.width,fresh.height)&&
                session.scaleTap.readyForChart(fresh.window,SystemClock.elapsedRealtime()))handoff=fresh;
        }
        if(session!=null){
            session.projectionEnd=reason;session.projectionStartupPhase=startupPhase;session.projectionStartupError=startupError;
            if(integrated)session.preparationHandoff=handoff==null?"TRANSICAO_NAO_AUTORIZADA_OU_CONTEXTO_NAO_VALIDADO":"ENCERRANDO_PROJECAO_ANTES_M1";
            if(handoff==null&&LiveVision.current==session)State.stop(reason);
        }else if(!State.active()){State.status=reason;}
        boolean released=true;
        try{closeTechnical("SESSAO_ENCERRADA_DURANTE_INICIALIZACAO");}catch(RuntimeException e){released=false;}
        if(session!=null&&session.gateAllowedTicks==0)session.technicalEnd="NAO_INICIADA_CONTEXTO_NAO_VALIDADO";
        try{detach();}catch(RuntimeException e){released=false;}
        VirtualDisplay d=display;display=null;
        if(d!=null)try{d.release();}catch(RuntimeException e){released=false;}
        MediaProjection p=projection;projection=null;
        if(p!=null){
            try{p.unregisterCallback(callback);}catch(RuntimeException e){released=false;}
            try{p.stop();}catch(RuntimeException e){released=false;}
        }
        try{stopForeground(STOP_FOREGROUND_REMOVE);}catch(RuntimeException e){released=false;}
        boolean continued=false;
        if(handoff!=null&&session==LiveVision.current){
            if(released){
                session.projectionReleasedForPreparation=true;
                try{continued=State.continueChartPreparation(session,handoff.window,handoff.left,handoff.top,handoff.width,handoff.height,SystemClock.elapsedRealtime());}
                catch(RuntimeException ignored){continued=false;}
            }
            if(!continued){
                session.preparationHandoff=released?"TRANSICAO_M1_EXPIRADA_OU_INCOMPATIVEL":"FALHA_LIBERACAO_PROJECAO";
                State.stop(session.preparationHandoff);
            }
        }
        if(!continued){
            if(session!=null&&LiveVision.current==session){try{IqVisualStore.save(this,State.report());}catch(Exception e){State.status+=" | relatório não persistido";}}
            else if(validatedRequest&&session==null){try{IqVisualStore.saveLaunchFailure(this,requestedPackage,limitMs,reason,startupError);}catch(Exception ignored){State.status+=" | relatório não persistido";}}
        }
        stopSelf();
    }
    @Override public void onDestroy(){end("SERVICO_ENCERRADO");super.onDestroy();}
}
