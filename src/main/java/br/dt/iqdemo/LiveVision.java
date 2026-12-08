package br.dt.iqdemo;
import org.json.*;
import java.time.Instant;
import java.util.*;
import android.os.SystemClock;

final class LiveVision {
    static final int MAX_SESSIONS=8,MAX_ATTEMPTS=8,MAX_PROJECTION_ATTEMPTS=19;
    static final long INTERVAL=5000L,PROJECTION_INTERVAL=10000L,PROJECTION_LIMIT_MS=180000L;
    static final ArrayList<Session> sessions=new ArrayList<>();
    static Session current;
    static final class Session {
        final long began;final String asset,mode;final int interval,left,top,right,bottom;
        final String started=Instant.now().toString();
        final JSONArray samples=new JSONArray();
        final TreeMap<String,Integer> blockReasons=new TreeMap<>(),resourceCategories=new TreeMap<>();
        int attempts,received,accepted,discarded,blocked,secureErrors,errors,contextRequests;
        final boolean contextConsent;
        boolean scaleOnly;int scaleStableReads;String lastScaleHighlight="";
        ScaleTapPlan scaleTap;
        IqM1Readback iqStudy;
        final JSONArray iqScaleSamples=new JSONArray();
        boolean integratedPreparation,projectionReleasedForPreparation;
        boolean projectionPausedForPreparation,preparationFinalValidated;
        int preparationPeriod=60,preparationPhase=0,phaseAttempts;
        ScaleTapPlan initialScaleTap;
        String preparationHandoff="NAO_SOLICITADO",preparationFinalResult="NAO_INICIADO";
        long preparationChartStartMs=-1,preparationFinalStartMs=-1,phaseStarted;
        int captureLimit(){return iqStudy!=null?IqM1Readback.MAX_FRAMES:integratedPreparation?6:scaleOnly?5:MAX_PROJECTION_ATTEMPTS;}
        long captureInterval(){return iqStudy!=null?IqM1Readback.INTERVAL:integratedPreparation?ScaleTapPlan.FAST_INTERVAL_MS:projection?PROJECTION_INTERVAL:INTERVAL;}
        boolean projection,projectionConsent,projectionStarted,projectionResize,projectionVisible,projectionVisibilitySeen,projectionVisibleNow;
        int resizeCallbacks,visibilityCallbacks,projectionTicks,waitingResizeTicks,waitingVisibilityTicks;
        int gateAllowedTicks,technicalStarts,technicalBufferSignals,displayPaused,displayResumed,displayStopped;
        boolean technicalAttached;
        long firstGateAllowedMs=-1,technicalDurationMs;
        String technicalEnd="NAO_INICIADA",technicalError="NENHUM";
        String projectionEnd="NAO_INICIADO",projectionStartupPhase="NAO_INICIADO",projectionStartupError="NENHUM";
        long projectionLimitMs=PROJECTION_LIMIT_MS;
        ChartPixels.Result previous;
        final ChartSequence sequence=new ChartSequence();
        ChartSequence.Snapshot lastSequence;
        int fullAlignments,partialAlignments,rejectedAlignments;
        final TreeMap<String,Integer> contextChecks=new TreeMap<>(),privacyChecks=new TreeMap<>(),chromeChecks=new TreeMap<>();
        void contextDiagnostics(int nodes,int safe,boolean chart,boolean directions,boolean bounds,boolean other){
            String[] flags={nodes==1?"UM_CONTROLE_DEPOSITO":nodes==2?"DOIS_CONTROLES_DEPOSITO":"NUMERO_CONTROLES_INCOMPATIVEL",nodes>0&&nodes<=2&&safe==nodes?"NAVEGACAO_CANDIDATA":"NAVEGACAO_NAO_CONFIRMADA",chart?"CONTROLE_GRAFICO_PRESENTE":"CONTROLE_GRAFICO_AUSENTE",directions?"DUAS_DIRECOES_PRESENTES":"DIRECOES_INCOMPLETAS",bounds?"CONTA_FORA_DA_REGIAO":"LIMITES_CONTA_INDEFINIDOS",other?"OUTRO_BLOQUEIO":"SEM_OUTRO_BLOQUEIO"};
            for(String key:flags)contextChecks.put(key,contextChecks.getOrDefault(key,0)+1);
        }
        long lastAttempt=-1;
        String last="AGUARDANDO_JANELA";
        Session(long began,String a,String m,int seconds,int l,int t,int r,int b,boolean contextConsent){
            this.contextConsent=contextConsent;
            this.began=began;asset=a;mode=m;interval=seconds;left=l;top=t;right=r;bottom=b;
        }
    }
    private LiveVision(){}
    static boolean room(){return sessions.size()<MAX_SESSIONS;}
    static Session active(){
        return current!=null&&!current.projectionReleasedForPreparation&&!current.projectionPausedForPreparation&&State.active()&&State.began==current.began?current:null;
    }
    static void begin(String asset,String mode,int seconds,int l,int t,int r,int b,boolean contextConsent){
        if(!room()||!State.active()||!ChartPixels.validCrop(l,t,r,b))throw new IllegalStateException("Sessão visual indisponível");
        current=new Session(State.began,asset,mode,seconds,l,t,r,b,contextConsent);sessions.add(current);
    }
    static void beginProjection(String asset,String mode,int seconds,int l,int t,int r,int b){
        begin(asset,mode,seconds,l,t,r,b,true);current.projection=true;
    }
    static void beginScaleProjection(String pkg,String asset,String mode,long limit,int[] crop,boolean tap){
        if(!room()||!State.active()||!ScaleStripProjection.authorized(pkg,limit,crop))throw new IllegalStateException("Sessão de escala indisponível");
        current=new Session(State.began,asset,mode,0,crop[0],crop[1],crop[2],crop[3],true);
        current.scaleOnly=true;current.projection=true;if(tap)current.scaleTap=new ScaleTapPlan();sessions.add(current);
    }
    static void recordScale(Session s,ScaleStripPixels.Result r)throws JSONException{
        if(s!=active()||!s.scaleOnly)return;
        s.received++;s.last=r.state;
        String candidate=ScaleStripPixels.highlightCandidate(r);
        if(candidate.isEmpty())s.scaleStableReads=0;
        else if(candidate.equals(s.lastScaleHighlight))s.scaleStableReads++;
        else s.scaleStableReads=1;
        s.lastScaleHighlight=candidate;
        JSONArray labels=new JSONArray();
        for(ScaleStripPixels.Candidate c:r.candidates){
            labels.put(new JSONObject().put("rotulo_candidato",c.label).put("distancia_forma_0_1000",c.score)
                .put("margem_segundo_rotulo_0_1000",c.margin).put("contraste_pico",c.brightness)
                        .put("metodo_comparacao",c.method()).put("melhor_rotulo_integral",c.wholeBest)
                        .put("segundo_rotulo_integral",c.wholeSecond).put("distancia_integral_0_1000",c.wholeScore)
                        .put("margem_integral_0_1000",c.wholeMargin).put("melhor_rotulo_por_partes",c.partBest)
                        .put("distancia_por_partes_0_1000",c.partScore).put("margem_por_partes_0_1000",c.partMargin)
                        .put("reconhecimento_por_partes_experimental",c.refined));
        }
        if("ROTULOS_VISUAIS_CANDIDATOS".equals(r.state))s.accepted++;
        s.samples.put(new JSONObject().put("ms_desde_inicio",SystemClock.elapsedRealtime()-s.began)
            .put("etapa_preparacao",s.integratedPreparation?s.preparationPhase+1:0)
            .put("schema_reconhecimento",ScaleStripPixels.VERSION).put("resultado",r.state).put("rotulos_da_esquerda_para_direita",labels)
            .put("destaque_visual_candidato",candidate).put("leituras_consecutivas_mesmo_destaque",s.scaleStableReads)
            .put("destaque_estavel_candidato",s.scaleStableReads>=2).put("escala_selecionada_confirmada",false));
    }
    static boolean recordStudyScale(Session s,ScaleStripPixels.Result r)throws JSONException{
        if(s!=active()||s.iqStudy==null)return false;
        long elapsed=SystemClock.elapsedRealtime()-s.began;
        boolean ready=s.iqStudy.observeScale(r,elapsed);
        JSONArray labels=new JSONArray();
        if(r!=null)for(ScaleStripPixels.Candidate c:r.candidates)labels.put(new JSONObject()
            .put("rotulo",c.label).put("distancia",c.score).put("margem",c.margin).put("contraste",c.brightness));
        s.iqScaleSamples.put(new JSONObject().put("ms_desde_inicio",elapsed).put("periodo_nativo_candidato_segundos",60)
            .put("destaque_candidato",ScaleStripPixels.highlightCandidate(r)).put("estado",s.iqStudy.scaleState)
            .put("leitura_geometria_autorizada",ready).put("rotulos",labels));
        if(!ready){s.previous=null;s.sequence.breakContinuity();s.last=s.iqStudy.scaleState;}
        return ready;
    }
    static void clear(){current=null;sessions.clear();}
    static boolean due(Session s){
        return s==active()&&(s.integratedPreparation?s.phaseAttempts<s.captureLimit():s.attempts<(s.projection?s.captureLimit():MAX_ATTEMPTS))&&(s.lastAttempt<0||SystemClock.elapsedRealtime()-s.lastAttempt>=s.captureInterval());
    }
    static void attempted(Session s){s.attempts++;s.phaseAttempts++;s.lastAttempt=SystemClock.elapsedRealtime();s.last="CAPTURA_SOLICITADA";}
    static void blocked(Session s,String reason){s.blocked++;s.last=reason;if(s.scaleTap!=null)s.scaleTap.resetReadback();s.scaleStableReads=0;s.lastScaleHighlight="";s.previous=null;s.sequence.breakContinuity();s.blockReasons.put(reason,s.blockReasons.getOrDefault(reason,0)+1);}
    static void resourceDetails(Session s,Set<String> categories){for(String c:categories)s.resourceCategories.put(c,s.resourceCategories.getOrDefault(c,0)+1);}
    static void privacyDetails(Session s,Set<String> categories){for(String c:categories)s.privacyChecks.put(c,s.privacyChecks.getOrDefault(c,0)+1);}
    static void discarded(Session s,String reason){s.discarded++;s.last=reason;if(s.scaleTap!=null)s.scaleTap.resetReadback();s.scaleStableReads=0;s.lastScaleHighlight="";s.previous=null;s.sequence.breakContinuity();}
    static void failure(Session s,int error){
        s.errors++;if(error==6)s.secureErrors++;
        s.last=error==6?"JANELA_PROTEGIDA":"ERRO_ANDROID_"+error;
        if(s==active())State.stop(error==6?"Captura protegida pelo Android; teste encerrado":"Captura de janela indisponível; teste encerrado");
    }
    static int norm(int v,int max){return (int)Math.round(v*1000.0/Math.max(1,max-1));}
    static void record(Session s,ChartPixels.Result r,String account,String selection,String timestamp)throws JSONException{
        record(s,r,account,selection,timestamp,null);
    }
    static void record(Session s,ChartPixels.Result r,String account,String selection,String timestamp,WickRefinement.Result wick)throws JSONException{
        if(s!=active())return;
        s.received++;s.last=r.reason;
        JSONObject j=new JSONObject();
        j.put("observacao_utc",timestamp);j.put("ms_desde_inicio",SystemClock.elapsedRealtime()-s.began);
        j.put("conta",account);j.put("selecao",selection);
        j.put("resultado",r.reason);j.put("padrao_geometrico_candidato",r.pattern);
        j.put("componentes_coloridos",r.components);j.put("corpos_verdes_candidatos",r.green);j.put("corpos_vermelhos_candidatos",r.red);
        j.put("largura_amostra_px",r.width);j.put("altura_amostra_px",r.height);
        ChartCalibration.Grid grid=ChartCalibration.fit(r);
        j.put("grade_visual",CalibrationReport.grid(grid));
        int recovered=0;for(ChartPixels.Body b:r.bodies)if(b.small)recovered++;
        j.put("formas_pequenas_recuperadas_candidatas",recovered);
        if(wick!=null){
            JSONObject q=new JSONObject();q.put("formas_avaliadas",wick.evaluated);q.put("formas_com_extensao_candidata",wick.extended);
            q.put("nota","Amostragem adicional por cores dentro do mesmo recorte, sem alterar os corpos, grade ou alinhamento. Extremos adicionais exigem traco continuo da mesma cor no corredor central. Podem conter ruido. Nao confirmam maxima ou minima.");
            j.put("refinamento_pavios_candidato",q);
        }
        ChartMotion.Result motion=ChartMotion.compare(s.previous,r);
        if(s.previous!=null){if(motion.full())s.fullAlignments++;else if("CORRESPONDENCIA_PARCIAL_CANDIDATA".equals(motion.state))s.partialAlignments++;else s.rejectedAlignments++;}
        JSONObject comparison=new JSONObject();comparison.put("estado",motion.state);comparison.put("formas_correspondentes",motion.matches);comparison.put("deslocamento_relativo_posicoes",motion.shift);comparison.put("residuo_px",motion.residual);comparison.put("formas_comuns_avaliadas",motion.common);comparison.put("deslocamento_horizontal_px_candidato",motion.matches>0?motion.horizontalShift:JSONObject.NULL);comparison.put("residuo_horizontal_px",motion.matches>0?motion.horizontalResidual:JSONObject.NULL);comparison.put("deslocamento_vertical_px_candidato",motion.matches>0?motion.verticalShift:JSONObject.NULL);comparison.put("modelo_alinhamento",motion.matches>0?motion.model:JSONObject.NULL);comparison.put("fator_escala_vertical_candidato",motion.matches>0?motion.verticalScale:JSONObject.NULL);comparison.put("formas_com_ao_menos_uma_extremidade_compativel",motion.endpointMatches);comparison.put("alinhamento_completo_candidato",motion.full());comparison.put("nota","Translacao estrita ou modelo afim vertical limitado. Correspondencia parcial exige pelo menos 90% com uma extremidade e 60% com ambas, e nao equivale a alinhamento completo. Pavios preservados. Nao confirma fechamento, horario ou preco.");comparison.put("fechamento_confirmado",false);j.put("comparacao_quadro_anterior",comparison);
        ChartSequence.Snapshot seq=s.sequence.accept(j.getLong("ms_desde_inicio"),grid.valid?grid.slots:null,grid.step,grid.origin,motion.matches>0,motion.full(),motion.shift,motion.horizontalShift,s.interval);
        s.lastSequence=seq;
        if(s.iqStudy!=null){
            int stable=s.iqStudy.observeGeometry(r,seq,motion.full(),j.getLong("ms_desde_inicio"));
            j.put("estudo_iq_m1",new JSONObject().put("periodo_nativo_candidato_segundos",60)
                .put("escala_visual_candidata","1H").put("posicoes_interiores_estaveis_no_segmento",stable)
                .put("fechamento_confirmado",false).put("ohlc_confirmado",false));
        }
        j.put("sequencia_visual_candidata",sequenceReport(seq));
        s.previous=r.pattern?r:null;
        if(r.pattern){
            s.accepted++;
            JSONArray bodies=new JSONArray();
            for(int i=Math.max(0,r.bodies.size()-60);i<r.bodies.size();i++){
                ChartPixels.Body b=r.bodies.get(i);
                JSONObject body=new JSONObject();
                if(seq.ids.length==r.bodies.size())body.put("id_posicao_visual_candidata",seq.segment+":"+seq.ids[i]);
                body.put("cor",b.color==2?"VERDE":"VERMELHO");body.put("corpo_pequeno_recuperado_candidato",b.small);
                body.put("x_relativo_0_1000",norm((b.left+b.right)/2,r.width));
                body.put("extremo_superior_y",norm(b.top,r.height));body.put("extremo_inferior_y",norm(b.bottom,r.height));
                body.put("corpo_superior_y",norm(b.bodyTop,r.height));body.put("corpo_inferior_y",norm(b.bodyBottom,r.height));
                if(wick!=null&&wick.valid[i]){
                    body.put("extremo_superior_refinado_candidato_y",norm(wick.top[i],r.height));
                    body.put("extremo_inferior_refinado_candidato_y",norm(wick.bottom[i],r.height));
                }
                bodies.put(body);
            }
            j.put("formas_normalizadas_candidatas",bodies);
        }
        s.samples.put(j);
    }
    static JSONObject sequenceReport(ChartSequence.Snapshot s)throws JSONException{
        JSONObject j=new JSONObject();
        j.put("estado",s.state);j.put("segmento_local",s.segment);j.put("posicoes_distintas_observadas_no_segmento",s.distinct);
        j.put("comparacoes_continuas",s.links);j.put("comparacoes_parciais",s.partialLinks);j.put("entradas_visuais_a_direita",new JSONArray(s.newRight));
        j.put("duracao_observada_ms",s.spanMs);j.put("deslocamento_acumulado_em_posicoes",s.travel);
        j.put("segundos_por_posicao_candidato",Double.isFinite(s.period)?s.period:JSONObject.NULL);j.put("ritmo_compativel_com_periodo_declarado",s.compatible);
        j.put("nota","Identidade de grade relativa ao segmento, nao identidade individual confirmada. Entrada pela borda do recorte nao equivale a abertura ou fechamento. Sem precos, sem preencher lacunas, sem sinais.");j.put("fechamento_confirmado",false);
        return j;
    }
    static String summary(){
        int frames=0,patterns=0;for(Session s:sessions){frames+=s.received;patterns+=s.accepted;}
        return "\nSessões visuais: "+sessions.size()+"/"+MAX_SESSIONS+" | quadros analisados: "+frames+" | padrões candidatos: "+patterns;
    }
    static JSONObject report()throws JSONException{
        JSONObject result=new JSONObject();result.put("metodo","MediaProjection app-only API >=37; leitura ou teste isolado de escala autorizado");
        result.put("nota","Diagnóstico visual experimental. Processamento local de cores e componentes de candles ou, no modo separado, comparação de formas de rótulos da escala em faixa autorizada. Formas e destaques são candidatos. Coordenadas relativas à região (0–1000, y cresce para baixo), não preços nem horários dos candles. Nenhuma imagem salva ou exportada. Não confirma conta, ativo, modalidade, escala, candle encerrado ou OHLC. Não alimenta estratégias.");
        result.put("precos_confirmados",false);result.put("ohlc_confirmados",false);result.put("imagens_exportadas",0);result.put("ordens_enviadas",0);
        JSONArray a=new JSONArray();
        for(Session s:sessions){
            JSONObject j=new JSONObject();
            j.put("inicio_sessao_utc",s.started);j.put("ativo_declarado",s.asset);j.put("modalidade_declarada",s.mode);j.put("intervalo_declarado_segundos",s.interval);
            j.put("declaracao_verificada",false);j.put("regiao_percentual_ltrb",new JSONArray(new int[]{s.left,s.top,s.right,s.bottom}));
            j.put("tipo_diagnostico",s.iqStudy!=null?"LEITURA_IQ_OPTION_M1_1H":s.integratedPreparation?"PREPARACAO_ESCALA_PERIODO_REVALIDACAO":s.scaleTap!=null?"TESTE_TOQUE_ESCALA_1H":s.scaleOnly?"FAIXA_ESCALA_SOMENTE_LEITURA":"GEOMETRIA_CANDLES");
            if(s.iqStudy!=null)j.put("estudo_iq_m1",new JSONObject().put("schema",IqM1Readback.VERSION)
                .put("fonte","IQ_OPTION_JANELA_LOCAL").put("ativo",s.asset).put("modalidade",s.mode).put("escala_requerida","1H")
                .put("periodo_requerido_segundos",60).put("leituras_escala",s.iqStudy.scaleReads)
                .put("quadros_geometria",s.iqStudy.geometryFrames).put("posicoes_estaveis_observadas",s.iqStudy.stablePositions)
                .put("recorte_escala_percentual",new JSONArray(new int[]{31,93,83,100}))
                .put("amostras_escala",s.iqScaleSamples).put("fechamento_confirmado",false)
                .put("ohlc_confirmado",false).put("ordens_enviadas",0)
                .put("nota","Duas leituras 1H; periodo nativo M1 verificado antes/depois da aquisicao. Posicoes interiores estaveis sao candidatas de grade, nao candles fechados nem resultados de operacoes."));
            if(s.integratedPreparation)j.put("superficie_desconectada_durante_menu",s.preparationChartStartMs>=0).put("transicao_periodo",s.preparationHandoff).put("resultado_escala_final",s.preparationFinalResult);
            if(s.integratedPreparation&&s.preparationPhase==2&&s.scaleTap!=null){
                ScaleTapPlan f=s.scaleTap;
                j.put("teste_toque_escala_final",new JSONObject().put("resultado",f.result).put("alvo_preferencial",f.preferred).put("alvo_gesto",f.requestedScale)
                    .put("escala_observada_candidata",f.observedScale).put("destaque_anterior_candidato",f.before)
                    .put("destaque_posterior_candidato",f.after).put("solicitacoes_gesto",f.requests).put("gesto_aceito_android",f.accepted)
                    .put("callback_concluido_android",f.completed).put("leituras_estaveis_antes",f.stableBefore).put("leituras_escala_apos_toque",f.afterReads));
            }
            if(s.scaleTap!=null){
                ScaleTapPlan t=s.initialScaleTap!=null?s.initialScaleTap:s.scaleTap;
                j.put("teste_toque_escala",new JSONObject().put("alvo",t.preferred).put("alvo_gesto",t.requestedScale)
                    .put("escala_observada_candidata",t.observedScale).put("resultado",t.result)
                    .put("destaque_anterior_candidato",t.before).put("destaque_posterior_candidato",t.after)
                    .put("leituras_estaveis_antes",t.stableBefore).put("leituras_escala_apos_toque",t.afterReads)
                    .put("solicitacoes_gesto",t.requests).put("gesto_aceito_android",t.accepted)
                    .put("callback_concluido_android",t.completed).put("mudanca_visual_observada",t.requests==1&&t.accepted&&t.completed&&!t.observedScale.isEmpty()&&!t.observedScale.equals(t.before))
                    .put("limite_gestos",1).put("ordens_enviadas",0)
                    .put("nota","Toque especifico por fase, somente no rotulo de escala do perfil autorizado, com faixa e contexto validados. Contraste e callback nao autenticam selecao nem conta. Sem repeticao ou parametros financeiros."));
            }
            if(s.scaleOnly){
                j.put("escala_selecionada_confirmada",false);j.put("ultimo_destaque_visual_candidato",s.lastScaleHighlight);
                j.put("leituras_consecutivas_mesmo_destaque",s.scaleStableReads);
                j.put("nota_escala",s.scaleTap==null?"Contraste e distancia de formas sao evidencia experimental; nao confirmam selecao, nao sao probabilidades e nao autorizam toque. A faixa pode estar parcial.":"Leituras sao candidatas; gesto unico exige autorizacao separada, duas leituras consistentes, geometria, janela e contexto. Releitura nao confirma selecao por si so.");
            }
            j.put("solicitacoes_captura",s.attempts);j.put("quadros_analisados",s.received);j.put("quadros_com_padrao_candidato",s.accepted);
            j.put("quadros_descartados",s.discarded);j.put("bloqueios_pre_captura",s.blocked);j.put("erros_android",s.errors);j.put("janelas_protegidas",s.secureErrors);j.put("ultimo_estado",s.last);
            JSONObject tracking=new JSONObject();tracking.put("completos_candidatos",s.fullAlignments);tracking.put("parciais_candidatos",s.partialAlignments);tracking.put("rejeitados",s.rejectedAlignments);tracking.put("nota","Contagem descritiva de comparacoes consecutivas validas; nao confirma candles fechados.");j.put("resumo_alinhamento",tracking);
            if(s.lastSequence!=null)j.put("ultima_sequencia_visual_candidata",sequenceReport(s.lastSequence));
            j.put("bloqueios_por_motivo",new JSONObject(s.blockReasons));
            j.put("categorias_recursos_em_quadros_bloqueados",new JSONObject(s.resourceCategories));
            j.put("nota_categorias","Categorias fixas sem ID, valor ou posição. Experimento contextual somente com consentimento adicional: até dois controles de depósito estáticos reconhecidos e até dois seletores de conta fechados validados, fora da região, sem outros campos privados, com contexto de gráfico. Não autentica conta, não contorna bloqueios Android.");
            j.put("metodo",s.projection?"MEDIA_PROJECTION_APP_ONLY_API37":"SCREENSHOT_OF_WINDOW_API34");
            if(s.projection){j.put("fluxo_inicio","AUTOMATICO_APOS_AUTORIZACAO_IQ_OPTION");j.put("limite_sessao_ms",s.integratedPreparation?State.PREPARATION_LIMIT_MS:s.projectionLimitMs);j.put("limite_quadros",s.integratedPreparation?12:s.captureLimit());j.put("intervalo_minimo_captura_ms",s.captureInterval());j.put("etapa_inicializacao",s.projectionStartupPhase);j.put("categoria_erro_inicializacao",s.projectionStartupError);j.put("consentimento_sistema",s.projectionConsent);j.put("projecao_iniciada",s.projectionStarted);j.put("callback_dimensoes_recebido",s.projectionResize);j.put("callback_visibilidade_recebido",s.projectionVisibilitySeen);j.put("janela_visivel_alguma_vez",s.projectionVisible);j.put("janela_visivel_ultimo_callback",s.projectionVisibleNow);j.put("callbacks_dimensoes",s.resizeCallbacks);j.put("callbacks_visibilidade",s.visibilityCallbacks);j.put("verificacoes_projecao",s.projectionTicks);j.put("verificacoes_sem_dimensoes",s.waitingResizeTicks);j.put("verificacoes_sem_visibilidade",s.waitingVisibilityTicks);j.put("fim_projecao",s.projectionEnd);j.put("pacote_da_fonte_confirmado_pelo_token",false);j.put("nota_projecao","O usuário escolhe o aplicativo no diálogo do sistema; DT solicita apenas fonte APP, confere janela ativa, indicação de prática, recorte e dimensões antes e depois de pedir quadro. A API não autentica a conta nem confirma o pacote da fonte ao DT. Sem áudio, sem arquivo de imagem, sem fallback para tela inteira.");}
            if(s.projection){
                JSONObject output=new JSONObject();
                output.put("verificacoes_contexto_aprovado",s.gateAllowedTicks);
                output.put("primeira_aprovacao_contexto_ms",s.firstGateAllowedMs<0?JSONObject.NULL:s.firstGateAllowedMs);
                output.put("tentativas_superficie_tecnica",s.technicalStarts);
                output.put("superficie_tecnica_conectada",s.technicalAttached);
                output.put("duracao_superficie_tecnica_ms",s.technicalDurationMs);
                output.put("avisos_buffer_tecnico",s.technicalBufferSignals);
                output.put("fim_superficie_tecnica",s.technicalEnd);
                output.put("categoria_erro_superficie_tecnica",s.technicalError);
                output.put("display_pausas",s.displayPaused);
                output.put("display_retomadas",s.displayResumed);
                output.put("display_encerramentos",s.displayStopped);
                output.put("pixels_lidos_superficie_tecnica",0);
                output.put("nota","Superficie tecnica sem consumo de buffers, apenas apos todas as validacoes estruturais. ImageReader exige ainda dimensoes e visibilidade confirmadas. Nenhuma regra de privacidade foi removida.");
                j.put("inicializacao_superficie",output);
            }
            j.put("consentimento_contextual",s.contextConsent);j.put("solicitacoes_contextuais",s.contextRequests);j.put("diagnostico_contexto",new JSONObject(s.contextChecks));
            j.put("controles_padrao_candidatos",new JSONObject(s.chromeChecks));
            j.put("detalhes_privacidade_por_categoria",new JSONObject(s.privacyChecks));j.put("amostras",s.samples);a.put(j);
        }
        result.put("sessoes",a);return result;
    }
}
