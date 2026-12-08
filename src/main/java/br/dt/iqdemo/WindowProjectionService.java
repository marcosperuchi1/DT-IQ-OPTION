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
    private boolean scaleTapRequested,prepareChartRequested,iqM1StudyRequested;
    private int preparationPeriod=60;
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
            .setContentTitle("DT: janela compartilhada por até "+((prepareChartRequested?State.PREPARATION_LIMIT_MS:limitMs)/1000L)+" s").setContentText(prepareChartRequested?"Preparação visual "+ScaleTapPlan.preferredScale(preparationPeriod)+" + M"+(preparationPeriod/60)+" — não abra notificações":scaleTapRequested?"Teste de escala 1H — máximo um toque, sem ordens":"Somente diagnóstico local, sem áudio ou ordens")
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
        iqM1StudyRequested=i.getBooleanExtra("iqM1Study",false);
        preparationPeriod=i.getIntExtra("preparationPeriod",60);
        limitMs=i.getLongExtra("durationMs",0L);
        Intent token=i.getParcelableExtra("permission",Intent.class);
        int result=i.getIntExtra("resultCode",Activity.RESULT_CANCELED);
        boolean cropOk=scaleOnly?period==0&&ScaleStripProjection.authorized(pkg,limitMs,crop):
            period>=1&&period<=3600&&crop!=null&&crop.length==4&&ChartPixels.validCrop(crop[0],crop[1],crop[2],crop[3])&&crop[0]>=8&&crop[1]>=14&&crop[2]<=80&&crop[3]<=85;
        if(iqM1StudyRequested&&(scaleOnly||scaleTapRequested||prepareChartRequested||!IqM1Readback.authorized(pkg,asset,mode,period,limitMs,crop))){end("AUTORIZACAO_IQ_M1_INVALIDA");return START_NOT_STICKY;}
        if(prepareChartRequested&&(!scaleOnly||!scaleTapRequested||!ChartNavigation.periodAllowed(preparationPeriod)||!ChartNavigation.PACKAGE.equals(pkg)||!ChartNavigation.preparationAssetAllowed(asset)||!"Blitz".equals(mode))){end("AUTORIZACAO_PREPARACAO_INVALIDA");return START_NOT_STICKY;}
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
            if(iqM1StudyRequested)session.iqStudy=new IqM1Readback();
            if(prepareChartRequested){
                session.preparationPeriod=preparationPeriod;
                session.scaleTap=new ScaleTapPlan(true,preparationPeriod,false);session.initialScaleTap=session.scaleTap;
                session.phaseStarted=State.began;
                session.preparationHandoff="AGUARDANDO_ESCALA";
            }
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
        long now=SystemClock.elapsedRealtime();
        if(!State.active()||session!=LiveVision.current||State.began!=session.began||
            now-begin>=(session.integratedPreparation?State.PREPARATION_LIMIT_MS:limitMs)){end("SESSAO_ENCERRADA");return;}
        if(session.integratedPreparation){
            if(session.preparationPhase==1){
                // Never capture pixels while the native menu is being used.
                if(!session.projectionPausedForPreparation||reader!=null||technicalSurface!=null||technicalTexture!=null||
                    display==null||display.getSurface()!=null||!visible||!resizeSeen||projection==null){
                    end("SUPERFICIE_OU_CONTEXTO_INCOMPATIVEL_DURANTE_MENU");return;
                }
                ChartNavigation nav=State.chartNavigation;
                if(nav==null){end("ETAPA_PERIODO_INCOMPATIVEL");return;}
                if(nav.done){
                    if(!nav.confirmedPeriod()){end(nav.result);return;}
                    if(!State.beginFinalScale(session,now)){end("TRANSICAO_REVALIDACAO_INCOMPATIVEL");return;}
                }else if(now-session.phaseStarted>=ChartNavigation.LIMIT_MS){end("TEMPO_LIMITE_PERIODO");return;}
                return;
            }
            long stageLimit=session.preparationPhase==0?State.PREPARATION_INITIAL_MS:State.PREPARATION_FINAL_MS;
            if(now-session.phaseStarted>=stageLimit){end("TEMPO_LIMITE_ESCALA_ETAPA_"+(session.preparationPhase+1));return;}
        }
        if(LiveVision.active()!=session){end("SESSAO_ENCERRADA");return;}
        if((session.integratedPreparation?session.phaseAttempts:session.attempts)>=session.captureLimit()&&reader==null){end("LIMITE_DE_QUADROS");return;}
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
        String stop=null;Image frame=null;int[] pixels=null,scalePixels=null;byte[] pooled=null;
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
                boolean readChart=true;
                if(session.iqStudy!=null){
                    if(!session.iqStudy.sameWindow(gate.window,contentW,contentH)){stop="JANELA_IQ_M1_ALTERADA";readChart=false;}
                    else{
                        ProjectionChecks.Sample strip=ScaleStripProjection.sample(plane.getBuffer(),contentW,contentH,plane.getRowStride(),plane.getPixelStride());
                        scalePixels=strip.pixels;
                        if(scaleTemplates==null)scaleTemplates=ScaleImageActivity.templates();
                        ScaleStripPixels.Result scale=strip.dark?null:ScaleStripPixels.analyze(scalePixels,strip.width,strip.height,scaleTemplates);
                        readChart=LiveVision.recordStudyScale(session,scale);
                        if(!readChart&&!"AGUARDANDO_SEGUNDA_LEITURA_1H".equals(session.iqStudy.scaleState))stop="ESCALA_1H_NAO_VALIDADA";
                    }
                }
                if(readChart){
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
                        target=session.scaleTap.observe(scale,sample.width,sample.height,gate.window,now,now-(session.integratedPreparation?session.phaseStarted:session.began));
                        tapGate=gate;
                    }
                }else{
                    ChartPixels.Result geometry=ChartPixels.analyze(pixels,sample.width,sample.height);
                    LiveVision.record(session,geometry,Vision.DEMO,"ROTULO_UNICO_COMPATIVEL_NAO_VERIFICADO",java.time.Instant.now().toString(),WickRefinement.refine(geometry,pooled));
                    if(!geometry.pattern)stop="SEM_PADRAO_GEOMETRICO";
                }
                }
            }
        }catch(Exception|OutOfMemoryError e){stop="ERRO_PROCESSAMENTO_QUADRO";}
        finally{
            if(pixels!=null)Arrays.fill(pixels,0);
            if(scalePixels!=null)Arrays.fill(scalePixels,0);
            if(pooled!=null)Arrays.fill(pooled,(byte)0);
            if(frame!=null){frame.close();detach();}
        }
        if(stop!=null){if(session!=null)LiveVision.discarded(session,stop);end(stop);return;}
        if(target!=null&&tapGate!=null&&!ending&&visible&&resizeSeen&&LiveVision.active()==session)
            ObserveService.attemptScaleTap(session,tapGate,target);
        if(session!=null&&session.scaleTap!=null&&session.scaleTap.terminal&&!ending){
            if(!session.integratedPreparation){end(session.scaleTap.result);return;}
            long now=SystemClock.elapsedRealtime();
            ObserveService.ProjectionGate fresh=ObserveService.checkProjection(session);
            if(!fresh.ok||!visible||!resizeSeen||!ProjectionChecks.match(contentW,contentH,fresh.width,fresh.height)||
                !session.scaleTap.readyForChart(fresh.window,now)){end(fresh.ok?session.scaleTap.result:fresh.reason);return;}
            if(session.preparationPhase==0){
                // Same approved display, no surface attached. No token reuse,
                // no new virtual display, no frames while the menu is open.
                try{
                    if(reader!=null||technicalTexture!=null||technicalSurface!=null||display==null||projection==null)
                        throw new IllegalStateException();
                    display.setSurface(null);
                    if(display.getSurface()!=null)throw new IllegalStateException();
                    session.projectionPausedForPreparation=true;
                    if(!State.continueChartPreparation(session,fresh.window,fresh.left,fresh.top,fresh.width,fresh.height,SystemClock.elapsedRealtime()))
                        throw new IllegalStateException();
                }catch(RuntimeException e){end("TRANSICAO_PERIODO_INCOMPATIVEL");}
                return;
            }
            if(session.preparationPhase==2){
                session.preparationFinalValidated=true;
                session.preparationFinalResult=session.scaleTap.result;
                end(session.scaleTap.finalStatus());return;
            }
            end("ETAPA_ESCALA_INCOMPATIVEL");
        }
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
        if(session!=null){
            session.projectionEnd=reason;session.projectionStartupPhase=startupPhase;session.projectionStartupError=startupError;
            if(session.integratedPreparation){
                if(session.preparationPhase==0)session.preparationHandoff="ETAPA_PERIODO_NAO_INICIADA";
                if(session.preparationPhase==2&&!session.preparationFinalValidated)session.preparationFinalResult=reason;
            }
            if(LiveVision.current==session&&State.active())State.stop(reason);
        }else if(!State.active()){State.status=reason;}
        boolean released=true;
        try{closeTechnical("SESSAO_ENCERRADA_DURANTE_INICIALIZACAO");}catch(RuntimeException e){released=false;}
        if(session!=null&&session.gateAllowedTicks==0)session.technicalEnd="NAO_INICIADA_CONTEXTO_NAO_VALIDADO";
        try{detach();}catch(RuntimeException e){released=false;}
        VirtualDisplay d=display;display=null;if(d!=null)try{d.release();}catch(RuntimeException e){released=false;}
        MediaProjection p=projection;projection=null;
        if(p!=null){try{p.unregisterCallback(callback);}catch(RuntimeException e){released=false;}try{p.stop();}catch(RuntimeException e){released=false;}}
        if(session!=null)session.projectionReleasedForPreparation=released;
        if(session!=null&&LiveVision.current==session){try{IqVisualStore.save(this,State.report());}catch(Exception e){State.status+=" | relatório não persistido";}}
        else if(validatedRequest&&session==null){try{IqVisualStore.saveLaunchFailure(this,requestedPackage,limitMs,reason,startupError);}catch(Exception ignored){State.status+=" | relatório não persistido";}}
        stopForeground(STOP_FOREGROUND_REMOVE);stopSelf();
    }
    @Override public void onDestroy(){end("SERVICO_ENCERRADO");super.onDestroy();}
}
