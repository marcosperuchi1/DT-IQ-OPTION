package br.dt.iqdemo;

import android.os.SystemClock;
import org.json.*;
import java.util.*;

final class State {
    static boolean connected;
    static ChartClickProbe chartProbe;
    static ChartNavigation chartNavigation;
    static ControlReadout controlSurvey;
    static MenuReadout menuSurvey;
    static IqMarketInventory marketInventory;
    static long until, began, ended;
    static long sessionLimitMs=45000L;
    static boolean structuralOnly,structuralPersistAttempted;
    static String sessionStartedUtc="";
    static final long SESSION_MS=45000L;
    static String lastSelection="NAO_IDENTIFICADA", lastAsset="", lastMode="";
    static String lastVisibleAsset="",lastVisibleMode="";
    static int uniqueVisiblePairs;
    static int selectionMatch,selectionMismatch,selectionUnknown,menuFrames,marketBlocked;
    static String target="", modality="Não informada", lastAccount=Vision.UNKNOWN;
    static int snapshots,missing,visibleNodes,ignoredSensitive,privateScreens,limitedFrames,
            demoFrames,realFrames,ambiguousFrames,unknownFrames,discardedInventory,discardedSamples;
    static String status="Ainda não iniciado";
    static final int MAX_ITEMS=300,MAX_SAMPLES=240,MAX_VALUES=16;
    static LinkedHashMap<String,JSONObject> inventory=new LinkedHashMap<>();
    static LinkedHashMap<String,JSONObject> found=new LinkedHashMap<>();
    static JSONArray samples=new JSONArray();
    static TreeMap<String,Integer> valueCounts=new TreeMap<>();

    static synchronized void start(String pkg,String selectedMode){startBounded(pkg,selectedMode,SESSION_MS);}
    static synchronized void startStructural(String pkg,String selectedMode){
        startBounded(pkg,selectedMode,DiagnosticMode.STRUCTURAL_MS);LiveVision.clear();structuralOnly=true;
    }
    static synchronized void startChartNavigation(String desired){startChartNavigation(desired,0);}
    static synchronized void startChartNavigation(String desired,int period){
        startBounded(ChartNavigation.PACKAGE,"Blitz",ChartNavigation.LIMIT_MS);LiveVision.clear();structuralOnly=true;
        chartNavigation=new ChartNavigation(desired,began,period);
        status="Comando visual autorizado: "+desired;
    }
    // One consent, same virtual display. No output surface during the native menu.
    static final long PREPARATION_LIMIT_MS=90000L,PREPARATION_INITIAL_MS=25000L,PREPARATION_FINAL_MS=20000L;
    static synchronized boolean continueChartPreparation(LiveVision.Session s,int window,int l,int t,int w,int h,long now){
        if(!active()||s==null||s!=LiveVision.current||s.began!=began||!s.integratedPreparation||s.preparationPhase!=0||
            !s.projectionPausedForPreparation||!s.projectionConsent||s.scaleTap==null||
            !s.scaleTap.readyForChart(window,now)||chartNavigation!=null||chartProbe!=null||structuralOnly||
            !ChartNavigation.PACKAGE.equals(target)||!ChartNavigation.preparationAssetAllowed(s.asset)||!"Blitz".equals(modality)||
            !"Blitz".equals(s.mode)||now<began||now-began>=PREPARATION_INITIAL_MS||!ChartNavigation.periodAllowed(s.preparationPeriod))return false;
        ChartNavigation next=ChartNavigation.afterValidatedScale(now,window,l,t,w,h,s.preparationPeriod,s.asset);
        chartNavigation=next;s.preparationPhase=1;s.phaseStarted=now;
        sessionLimitMs=PREPARATION_LIMIT_MS;until=began+sessionLimitMs;
        s.preparationChartStartMs=now-began;s.preparationHandoff="ETAPA_PERIODO_INICIADA";
        status="Escala "+s.scaleTap.observedScale+" observada • preparando velas M"+(s.preparationPeriod/60)+" sem captura";
        return true;
    }
    static synchronized void finishChartNavigation(ChartNavigation nav){
        LiveVision.Session s=LiveVision.current;
        if(active()&&nav==chartNavigation&&s!=null&&s.integratedPreparation&&s.preparationPhase==1&&s.projectionPausedForPreparation&&nav.confirmedPeriod()){
            status="Período confirmado • conferindo escala final";
            return;
        }
        stop(nav.result);
    }
    static synchronized boolean beginFinalScale(LiveVision.Session s,long now){
        if(!active()||s==null||s!=LiveVision.current||!s.integratedPreparation||s.preparationPhase!=1||
            !s.projectionPausedForPreparation||chartNavigation==null||!chartNavigation.confirmedPeriod()||
            chartNavigation.periodSeconds!=s.preparationPeriod||!chartNavigation.asset.equals(s.asset)||s.began!=began||now<began||now-began>=PREPARATION_LIMIT_MS)return false;
        s.preparationPhase=2;s.phaseStarted=now;s.preparationFinalStartMs=now-began;
        s.scaleTap=new ScaleTapPlan(true,s.preparationPeriod,true);s.phaseAttempts=0;s.lastAttempt=-1;s.scaleStableReads=0;s.lastScaleHighlight="";
        s.projectionPausedForPreparation=false;s.preparationFinalResult="AGUARDANDO_RELEITURA_FINAL";
        until=Math.min(began+PREPARATION_LIMIT_MS,now+PREPARATION_FINAL_MS);
        status="Período confirmado • verificando escala final (preferência "+ScaleTapPlan.preferredScale(s.preparationPeriod)+")";return true;
    }
    static synchronized void startMarketInventory(){
        startBounded(ChartNavigation.PACKAGE,"Não informada",IqMarketInventory.LIMIT_MS);
        LiveVision.clear();structuralOnly=true;marketInventory=new IqMarketInventory();
        status="Inventário de ativos visíveis autorizado: 90 segundos, somente leitura";
    }
    static synchronized void startControls(String pkg,String selectedMode){
        startBounded(pkg,selectedMode,ControlReadout.LIMIT_MS);LiveVision.clear();structuralOnly=true;controlSurvey=new ControlReadout();menuSurvey=new MenuReadout();
    }
    static synchronized void persistStructuralIfEnded(android.content.Context context){
        if(!structuralOnly||structuralPersistAttempted||began==0||active())return;
        structuralPersistAttempted=true;
        try{IqVisualStore.save(context,report());}catch(Exception e){status+=" | relatório estrutural não persistido";}
    }
    static synchronized void startProjection(String pkg,String selectedMode,long limit){if(!ProjectionChecks.validSessionLimit(limit))throw new IllegalArgumentException("Duração incompatível");startBounded(pkg,selectedMode,limit);}
    private static void startBounded(String pkg,String selectedMode,long limit){
        if(!Labels.allowed(pkg)||!connected)throw new IllegalStateException("Serviço ou aplicativo indisponível");
        reset();target=pkg;
        modality=Arrays.asList("Digital","Blitz","Forex","Commodities","Perpétuo","Binária","CFD").contains(selectedMode)?selectedMode:"Não informada";
        sessionLimitMs=limit;sessionStartedUtc=java.time.Instant.now().toString();began=SystemClock.elapsedRealtime();until=began+sessionLimitMs;status="Observação autorizada por até "+(sessionLimitMs/1000)+" segundos";
    }
    private static void reset(){
        structuralOnly=structuralPersistAttempted=false;sessionStartedUtc="";
        chartProbe=null;chartNavigation=null;controlSurvey=null;menuSurvey=null;marketInventory=null;sessionLimitMs=SESSION_MS;until=began=ended=0;lastSelection="NAO_IDENTIFICADA";lastAsset=lastMode="";selectionMatch=selectionMismatch=selectionUnknown=menuFrames=marketBlocked=0;target="";modality="Não informada";lastAccount=Vision.UNKNOWN;
        lastVisibleAsset=lastVisibleMode="";uniqueVisiblePairs=0;
        snapshots=missing=visibleNodes=ignoredSensitive=privateScreens=limitedFrames=0;
        demoFrames=realFrames=ambiguousFrames=unknownFrames=discardedInventory=discardedSamples=0;
        inventory.clear();found.clear();samples=new JSONArray();valueCounts.clear();
    }
    static synchronized boolean active(){
        if(until>0&&SystemClock.elapsedRealtime()>=until){ended=until;until=0;status="Janela de observação encerrada";if(chartNavigation!=null&&!chartNavigation.done){chartNavigation.finish(chartNavigation.timeout());status=chartNavigation.result;}if(chartProbe!=null){chartProbe.finish(chartProbe.expiryReason());status=chartProbe.result;}}
        return connected&&until>0;
    }
    static synchronized void stop(String why){if(until>0)ended=Math.min(until,SystemClock.elapsedRealtime());until=0;status=why;if(chartNavigation!=null&&!chartNavigation.done)chartNavigation.finish("ENCERRADO_SEM_CONFIRMACAO");if(chartProbe!=null&&!chartProbe.done)chartProbe.finish("ENCERRADO_SEM_CONFIRMACAO");}
    static synchronized long remainingMs(){return active()?Math.max(0,until-SystemClock.elapsedRealtime()):0;}
    static synchronized long elapsedMs(){active();return began==0?0:Math.max(0,Math.min(sessionLimitMs,(until>0?SystemClock.elapsedRealtime():ended)-began));}
    static synchronized void stopIfActive(String why){if(active())stop(why);}
    static synchronized void clear(){reset();LiveVision.clear();status="Relatório apagado";}
    static synchronized void frame(String account, int nodes, int sensitive, boolean truncated,
            LinkedHashMap<String,JSONObject> structure,LinkedHashMap<String,JSONObject> candidates,
            LinkedHashMap<String,JSONObject> values, boolean assetMenu) throws JSONException {
        if(!active())return;
        snapshots++;visibleNodes=Math.max(visibleNodes,nodes);ignoredSensitive+=sensitive;
        if(truncated)limitedFrames++;
        lastAccount=account;
        if(Vision.REAL.equals(account)){realFrames++;stop("Indicação de conta real: observação interrompida");return;}
        if(Vision.CONFLICT.equals(account)){ambiguousFrames++;stop("Indícios conflitantes de conta: observação interrompida");return;}
        if(Vision.DEMO.equals(account))demoFrames++;else unknownFrames++;
        for(Map.Entry<String,JSONObject> e:structure.entrySet()){
            JSONObject old=inventory.get(e.getKey());
            if(old!=null){old.put("capturas_presente",old.optInt("capturas_presente")+1);}
            else if(inventory.size()<MAX_ITEMS){e.getValue().put("capturas_presente",1);inventory.put(e.getKey(),e.getValue());}
            else discardedInventory++;
        }
        for(Map.Entry<String,JSONObject> e:candidates.entrySet()){
            if(!found.containsKey(e.getKey())&&found.size()<MAX_ITEMS)found.put(e.getKey(),e.getValue());
        }
        if(Vision.DEMO.equals(account)&&!truncated){
            if(assetMenu)menuFrames++;
            Set<String> assets=new HashSet<>(), modes=new HashSet<>(), visibleModes=new HashSet<>(), visibleAssets=new HashSet<>();
            for(JSONObject v:values.values()){
                String role=v.getString("campo"), value=v.getString("valor_exibido");
                if("MODALIDADE".equals(role))visibleModes.add(value);
                if("ATIVO".equals(role))visibleAssets.add(value);
                if(v.optBoolean("selecionado")){
                    if("ATIVO".equals(role))assets.add(value);
                    if("MODALIDADE".equals(role))modes.add(value);
                }
            }
            lastVisibleAsset=assetMenu?"":Selection.unique(visibleAssets);lastVisibleMode=assetMenu?"":Selection.unique(visibleModes);
            if(!lastVisibleAsset.isEmpty()&&!lastVisibleMode.isEmpty())uniqueVisiblePairs++;
            lastAsset=Selection.unique(assets);
            lastMode=Selection.unique(modes);
            lastSelection=Selection.status(modality,assets,modes,visibleModes,assetMenu);
            if("COMPATIVEL_CANDIDATA".equals(lastSelection))selectionMatch++;
            else if("DIVERGENTE".equals(lastSelection))selectionMismatch++;
            else selectionUnknown++;
        }else{lastSelection="NAO_IDENTIFICADA";lastAsset=lastMode=lastVisibleAsset=lastVisibleMode="";}
        if(Vision.DEMO.equals(account)&&!truncated&&!values.isEmpty()){
            if(samples.length()>=MAX_SAMPLES){discardedSamples++;return;}
            JSONArray list=new JSONArray();int k=0;
            for(JSONObject v:values.values()){
                String role=v.getString("campo");
                if(!"ATIVO".equals(role)&&!"MODALIDADE".equals(role)&&!"COMPATIVEL_CANDIDATA".equals(lastSelection)){marketBlocked++;continue;}
                if(k++>=MAX_VALUES){discardedSamples++;continue;}
                list.put(v);
                valueCounts.put(role,valueCounts.getOrDefault(role,0)+1);
            }
            JSONObject sample=new JSONObject();
            sample.put("captura",snapshots);
            sample.put("ms_desde_inicio",SystemClock.elapsedRealtime()-began);
            sample.put("tipo_conta",Vision.DEMO);
            sample.put("validacao_selecao",lastSelection);sample.put("lista_ativos_visivel",assetMenu);
            sample.put("ativo_selecionado_candidato",lastAsset);sample.put("modalidade_selecionada_candidata",lastMode);
            sample.put("campos",list);samples.put(sample);
        }
    }
    static synchronized String summary(){
        active();
        return "Capturas válidas: "+snapshots+" | elementos distintos: "+inventory.size()
                +"\nIndicação de prática: "+demoFrames+" | indefinidas: "+unknownFrames
                +"\nCampos de mercado reconhecidos: "+valueCounts.size()
                +"\nValidação de modalidade: "+lastSelection+" | ativo: "+(lastAsset.isEmpty()?"indefinido":lastAsset)
                +"\nConta demo confirmada: NÃO | Ordens: 0"+(marketInventory==null?"":"\nInventário: "+marketInventory.assets.size()+" rótulos de ativos; "+marketInventory.stableAssets()+" observados em leituras consecutivas")+(chartNavigation==null?"":"\nComando visual: "+chartNavigation.desired+" | "+chartNavigation.result+" | ações aceitas pelo Android: "+chartNavigation.accepted)+(menuSurvey==null?"":"\nMenus com opções estáveis candidatas: "+menuSurvey.recognized()+" / "+MenuReadout.FAMILIES.length)+(controlSurvey==null?"":"\nControles: "+controlSurvey.stableFields()+" / "+ControlReadout.FIELDS.length+" campos com leitura estável candidata; "+controlSurvey.eligible+" quadros compatíveis")+(chartProbe==null?"":"\nCarregamento: "+chartProbe.loadingFrames+" leituras reconhecidas\nDiagnóstico: "+chartProbe.result+" • cliques externos 0")+(structuralOnly?"\nLeitura estrutural independente • sem projeção de tela":LiveVision.summary());
    }
    static synchronized String report(){
        active();
        JSONObject j=new JSONObject();
        try{
            boolean scaleTap=LiveVision.current!=null&&LiveVision.current.scaleTap!=null;
            boolean integrated=scaleTap&&LiveVision.current.integratedPreparation;
            j.put("app","DT "+AppVersion.name()+(integrated?" - IQ Option preparação visual "+ScaleTapPlan.preferredScale(LiveVision.current.preparationPeriod)+" e M"+(LiveVision.current.preparationPeriod/60):scaleTap?" - IQ Option teste isolado de escala":chartNavigation==null?" - IQ Option diagnóstico somente leitura":" - IQ Option comando visual"));
            j.put("versao_instalada",AppVersion.name());j.put("codigo_versao_instalada",AppVersion.code());
            j.put("origem",DiagnosticMode.origin(structuralOnly&&!integrated));j.put("modo_diagnostico",marketInventory!=null?"INVENTARIO_ATIVOS_IQ_OPTION":integrated?"PREPARACAO_VISUAL_ESCALA_PERIODO":scaleTap?"TESTE_ESCALA_1H":chartNavigation!=null?"NAVEGACAO_VISUAL_LIMITADA":structuralOnly?"ESTRUTURAL":"VISUAL_EXPERIMENTAL");j.put("inicio_sessao_utc",sessionStartedUtc);j.put("pacote_alvo",target);j.put("android_api",android.os.Build.VERSION.SDK_INT);
            j.put("estado",status);j.put("servico_conectado",connected);
            j.put("modalidade_declarada_usuario",modality);
            j.put("duracao_ms",elapsedMs());j.put("limite_ms",integrated?PREPARATION_LIMIT_MS:chartProbe==null?sessionLimitMs:ChartClickProbe.MAX_MS);
            JSONObject sel=new JSONObject();
            sel.put("ultima_validacao",lastSelection);sel.put("ativo_selecionado_candidato",lastAsset);
            sel.put("modalidade_selecionada_candidata",lastMode);
            sel.put("capturas_compativeis",selectionMatch);sel.put("capturas_divergentes",selectionMismatch);
            sel.put("capturas_indefinidas_ou_menu",selectionUnknown);sel.put("capturas_lista_ativos",menuFrames);
            sel.put("valores_numericos_bloqueados",marketBlocked);
            sel.put("nota","Seleção visual candidata, não autenticação. Valores de mercado não categóricos só são exportados quando há uma seleção única compatível e lista de ativos fechada.");
            sel.put("ultimo_ativo_visivel_candidato",lastVisibleAsset);sel.put("ultima_modalidade_visivel_candidata",lastVisibleMode);sel.put("leituras_par_visivel_unico",uniqueVisiblePairs);
            sel.put("nota_rotulos_visiveis","Rótulos únicos visíveis não são seleção confirmada e não autorizam exportação numérica ou captura.");
            j.put("validacao_modalidade",sel);
            j.put("capturas_validas",snapshots);j.put("capturas_sem_raiz_alvo",missing);
            j.put("max_nos_visiveis",visibleNodes);j.put("nos_sensiveis_ignorados",ignoredSensitive);
            j.put("telas_sensiveis_bloqueadas",privateScreens);j.put("capturas_truncadas",limitedFrames);
            j.put("conta_demo_confirmada",false);j.put("ordens_enviadas",0);
            JSONObject a=new JSONObject();
            a.put("campo_observado","balanceType");a.put("ultima_indicacao",lastAccount);
            a.put("pratica_candidata",demoFrames);a.put("real_indicada",realFrames);
            a.put("ambigua",ambiguousFrames);a.put("nao_identificada",unknownFrames);
            a.put("nota","Heurística de rótulo visível, não autenticação. Nenhuma autorização de ordens.");
            j.put("evidencia_tipo_conta",a);
            if(integrated){
                LiveVision.Session s=LiveVision.current;
                boolean period=chartNavigation!=null&&chartNavigation.confirmedPeriod();
                ScaleTapPlan initial=s.initialScaleTap!=null?s.initialScaleTap:s.scaleTap;
                boolean complete=period&&s.preparationFinalValidated;
                j.put("preparacao_integrada",new JSONObject().put("schema","chart-preparation-adaptive-scale-v3")
                    .put("ativo_declarado",s.asset).put("modalidade_declarada",s.mode)
                    .put("periodo_solicitado_segundos",s.preparationPeriod).put("escala_preferencial",initial.preferred)
                    .put("escala_inicial_observada_candidata",initial.observedScale)
                    .put("escala_final_observada_candidata",complete?s.scaleTap.observedScale:"")
                    .put("escala_final_alternativa",complete&&!s.scaleTap.preferred.equals(s.scaleTap.observedScale))
                    .put("periodo_revalidado_junto_escala_final",complete)
                    .put("limite_total_ms",PREPARATION_LIMIT_MS).put("limite_escala_inicial_ms",PREPARATION_INITIAL_MS)
                    .put("limite_periodo_ms",ChartNavigation.LIMIT_MS).put("limite_revalidacao_ms",PREPARATION_FINAL_MS)
                    .put("resultado_escala_inicial",initial.result).put("transicao",s.preparationHandoff)
                    .put("superficie_desconectada_durante_menu",s.preparationChartStartMs>=0)
                    .put("inicio_etapa_periodo_ms",s.preparationChartStartMs).put("inicio_revalidacao_ms",s.preparationFinalStartMs)
                    .put("resultado_periodo",chartNavigation==null?"NAO_INICIADO":chartNavigation.result)
                    .put("periodo_confirmado_apos_fechar",period).put("resultado_escala_final",s.preparationFinalResult)
                    .put("escala_revalidada_depois_periodo",s.preparationFinalValidated)
                    .put("resultado",complete?s.scaleTap.finalStatus():period?"PERIODO_CONFIRMADO_ESCALA_FINAL_NAO_VALIDADA":"PREPARACAO_INCOMPLETA")
                    .put("gestos_escala_total",initial.requests+(s.preparationPhase==2?s.scaleTap.requests:0)).put("limite_gestos",2)
                    .put("ordens_enviadas",0)
                    .put("nota","Escala candidata por contraste e periodo nativo verificados juntos no final. M10 usa 3H como minimo experimental observado pelo usuario; pode manter uma escala horaria reconhecida de 3H a 20H. M1 prefere 1H e M5 prefere 2H; M5 pode manter escala horaria alternativa reconhecida se 2H nao estiver disponivel com confianca ou nao se mantiver; M1 pode manter alternativa reconhecida no final. Se a escala alterar o periodo, encerra sem nova tentativa e nao confirma o estado final. Nao autentica conta."));
            }
            j.put("nota",integrated?"Preparação visual autorizada em três etapas, máximo dois gestos restritos à escala do perfil (um por fase, 1H para M1, 2H para M5; rótulo horário reconhecido de 3H a 20H para M10) e até dez ações nativas no gráfico M1/M5/M10, incluindo rolagens. Superfície desconectada durante o menu; mesma projeção autorizada para verificação final. Sem ordens, valor, expiração, conta ou imagem armazenada.":scaleTap?"Teste isolado de escala autorizado. No máximo um gesto no rótulo 1H reconhecido, com contexto e limites verificados. Sem ordens, valores, expiração, mudança de conta ou armazenamento de imagens.":chartNavigation!=null?"Comando autorizado exclusivamente para tipo visual ou período visual das velas. Ações restritas aos controles do gráfico e ao fundo validado do menu, no máximo quatro solicitações para tipo e dez para tipo mais período, incluindo até quatro rolagens nativas restritas às listas de períodos, sem gestos, ordens, leitura de saldo ou modificação de parâmetros financeiros. Conta de prática indicada por rótulo, não autenticada.":structuralOnly?"Leitura estrutural voluntária independente, sem projeção, pixels, saldo, credenciais, texto bruto ou ações externas. Rótulos candidatos não são preços confirmados.":"Diagnóstico estrutural somente leitura, sem saldo, credenciais, texto bruto ou cliques externos. O teste visual voluntário processa pixels de uma região em memória; não salva ou exporta imagens. Formas normalizadas não são preços.");
            if(chartNavigation!=null){
                ChartNavigation n=chartNavigation;
                j.put("comando_visual",new JSONObject().put("schema",ChartNavigation.VERSION).put("ativo_declarado",n.asset).put("tipo_solicitado",n.desired).put("tipo_inicial_candidato",n.initial).put("tipo_observado_candidato",n.observed).put("tipo_confirmado_no_menu",n.typeConfirmed).put("menu_fechado_confirmado",n.menuClosedConfirmed).put("resultado",n.result).put("quadros_compativeis",n.validFrames).put("quadros_carregamento_sem_acao",n.loadingFrames).put("solicitacoes_acao",n.attempts).put("acoes_aceitas_android",n.accepted) .put("eventos",new JSONArray(n.events)).put("leituras_pos_fechamento",new JSONArray(n.afterClose)).put("motivos",new JSONObject(n.reasons)).put("limite_acoes",n.maxActions()).put("periodo_solicitado_segundos",n.periodSeconds).put("periodo_anterior_confirmado_segundos",n.periodFrom).put("periodo_observado_menu_segundos",n.periodObserved).put("periodo_observado_apos_fechar_segundos",n.periodClosedObserved).put("periodo_confirmado_no_menu",n.periodConfirmed).put("periodo_confirmado_apos_fechar",n.periodConfirmedClosed).put("resultado_periodo",n.periodResult).put("solicitacoes_periodo",n.periodRequests).put("ancora_periodo_no_seletor_e_listas",n.periodAnchor).put("selecao_explicita_periodo",n.periodExplicitSelection).put("solicitacoes_rolagem",n.scrollRequests).put("rolagens_aceitas_android",n.scrollAccepted).put("limite_rolagens",ChartNavigation.MAX_SCROLLS).put("leituras_periodo",new JSONArray(n.periodReadings)).put("escala_menor_sugerida",n.scaleAdjustmentSuggested).put("periodo_candidato_para_ajuste_segundos",n.scaleHintHeader).put("recuperacao_apos_fechamento_durante_rolagem",n.scrollClosureRecoveryUsed).put("periodo_antes_fechamento_durante_rolagem_segundos",n.scrollClosureFrom).put("periodo_observado_fechado_durante_rolagem_segundos",n.scrollClosureObserved).put("classificacao_execucao",n.scaleRecoveryUsed?"RECUPERACAO_ASSISTIDA":n.scrollClosureRecoveryUsed?"RECUPERACAO_APOS_MUDANCA_OBSERVADA":"SEM_RECUPERACAO_ASSISTIDA_REGISTRADA").put("recuperacao_assistida_retomada",n.scaleRecoveryUsed).put("periodo_antes_ajuste_manual_segundos",n.scaleWaitFrom).put("periodo_apos_ajuste_manual_segundos",n.scaleWaitObserved).put("ordens_enviadas",0).put("nota","Somente seleção de tipo de gráfico ou período visual das velas solicitado; o período exige ancoragem inicial do seletor nas duas listas e ausência de seleção contraditória; rolagem somente nas listas de período com ação nativa disponível. Confirmação por releitura do seletor e opção correspondente nas duas listas, com marcador explícito registrado separadamente. Rótulo desabilitado não impede leitura, mas pai desabilitado nunca é acionado. Não confunde escala ou expiração. Se a busca por períodos menores não avançar, inclusive se houver cabeçalho longo nas duas listas mas outro rótulo impedir validação, pode solicitar ajuste manual da escala depois de confirmar fechamento. Se o menu aparecer fechado após rolagem reversa aceita e o cabeçalho estiver menor e estável, pode reabrir e revalidar uma vez; não atribui a mudança a uma causa específica. As duas formas de recuperação compartilham um limite de uma retomada. Nenhuma lista inválida autoriza seleção ou rolagem. Nenhuma ação direta na escala; não confirma escala selecionada. Não altera vencimento, valor ou conta. Aceitação Android não confirma alteração; confirmação exige releitura do tipo selecionado. Após a releitura do tipo, tenta fechar pelo fundo do painel isolado de gráfico, se a estrutura for validada. Exige três leituras de menu fechado; registra estados após o comando. Se não confirmar, não repete nem tenta outro controle. Não há clique de compra/venda nem repetição de comando recusado."));
            }
            if(chartNavigation!=null&&chartNavigation.periodSeconds>0){
                j.put("diagnostico_escala_grafica",new JSONObject().put("schema","chart-scale-read-only-v2")
                    .put("leituras",new JSONArray(chartNavigation.scaleReadings))
                    .put("nota","Faixa inferior estrita e ampliada, antes e depois do comando; inclui nos nativos agrupados e estrutura sem rotulo, apenas classes, identificadores estaticos, retangulos em percentuais inteiros e flags. Rotulos de duracao estritos com unidades preservadas; sem afirmar escala selecionada ou confundir periodo das velas. Ausencia de rotulos nativos nao prova ausencia do controle visual. Nenhuma acao de escala, imagem ou dado financeiro."));
            }
            if(menuSurvey!=null){
                JSONArray menus=new JSONArray();
                for(int i=0;i<MenuReadout.FAMILIES.length;i++){
                    MenuReadout.Family f=menuSurvey.families[i];JSONArray changes=new JSONArray();
                    for(MenuReadout.Change c:f.changes)changes.put(new JSONObject().put("ms_desde_inicio",c.ms).put("opcoes_candidatas",new JSONArray(c.options)).put("selecionadas_candidatas",new JSONArray(c.selected)).put("desabilitadas_candidatas",new JSONArray(c.disabled)));
                    menus.put(new JSONObject().put("familia",MenuReadout.FAMILIES[i]).put("quadros_menu_presente",f.present).put("quadros_sem_opcao_unica_ou_ambiguos",f.ambiguous).put("quadros_com_opcoes",f.readable).put("quadros_estaveis",f.stable).put("mudancas_estaveis",changes).put("mudancas_excedentes",f.dropped));
                }
                j.put("diagnostico_menus",new JSONObject().put("schema",MenuReadout.VERSION).put("familias_reconhecidas",menuSurvey.recognized()).put("leituras_consecutivas_requeridas",ControlReadout.STABLE).put("menus",menus).put("nota","Menus separados da tela principal. Somente identificadores conhecidos da interface Android e rotulos de duracao/relogio estritos em descendentes dos respectivos menus. Selecionado/marcado e desabilitado sao estados distintos; opcao exibida nao comprova parametro aplicado. Listas de intervalo sao candidatas, sem inferir periodo efetivo. Nenhuma ordem, clique, coordenada, leitura de saldo ou campo editavel."));
            }
            if(controlSurvey!=null){
                JSONArray controls=new JSONArray();
                for(int i=0;i<ControlReadout.FIELDS.length;i++){
                    ControlReadout.Field f=controlSurvey.fields[i];JSONArray changes=new JSONArray();
                    for(ControlReadout.Change c:f.changes)changes.put(new JSONObject().put("ms_desde_inicio",c.ms).put("valor_candidato",c.value));
                    controls.put(new JSONObject().put("campo",ControlReadout.FIELDS[i]).put("quadros_com_no",f.seen).put("quadros_editavel_omitido",f.editable).put("quadros_multiplos_nos",f.ambiguous).put("quadros_com_acao_direta_unica",f.actionUnique).put("quadros_com_valor_unico",f.readable).put("quadros_estaveis",f.stable).put("ultimo_valor_estavel_candidato",f.lastStable).put("mudancas_estaveis",changes).put("mudancas_excedentes",f.changesDropped));
                }
                j.put("diagnostico_parametros",new JSONObject().put("schema",ControlReadout.VERSION).put("modo","SOMENTE_LEITURA").put("quadros_compativeis",controlSurvey.eligible).put("bloqueios",new JSONObject(controlSurvey.blockers)).put("campos_estaveis",controlSurvey.stableFields()).put("leituras_consecutivas_requeridas",ControlReadout.STABLE).put("campos",controls).put("nota","Apenas identificadores semanticos fixos e rotulos de direcao exatos; tipo de grafico nao e periodo, relogio/contagem nao confirma expiracao, temporizador ambiguo fica separado. Valores candidatos de nos nao editaveis em contexto de pratica e mercado unico visivel compativel. Nenhuma leitura de saldo ou campos editaveis, imagem, ordem, clique ou mudanca de parametros. Conta nao autenticada; nao e evidência de execução ou preço."));
            }
            if(chartProbe!=null){
                JSONObject q=new JSONObject();q.put("modo","SOMENTE_LEITURA");q.put("consentimento_teste",true);q.put("limite_ms",ChartClickProbe.MAX_MS);q.put("estado",chartProbe.result);
                q.put("quadros_carregamento_reconhecido",chartProbe.loadingFrames);q.put("leituras_pratica_sem_restricao",chartProbe.observations);q.put("leituras_estaveis",chartProbe.stable);
                q.put("diagnostico_motivos",new JSONObject(chartProbe.diagnostics));q.put("bloqueios_por_categoria_em_leituras",new JSONObject(chartProbe.blockerFrames));
                JSONObject controls=new JSONObject();controls.put("max_seletores_grafico_visiveis",chartProbe.maxSelectorNodes);controls.put("max_seletores_com_acao_compativel",chartProbe.maxSelectorActionNodes);
                controls.put("max_rotulos_compra",chartProbe.maxUpLabels);controls.put("max_rotulos_venda",chartProbe.maxDownLabels);controls.put("max_nos_compra_com_acao_direta",chartProbe.maxUpActionNodes);controls.put("max_nos_venda_com_acao_direta",chartProbe.maxDownActionNodes);
                q.put("diagnostico_controles",controls);q.put("menu_visivel",chartProbe.menuSeen);q.put("solicitacoes_clique",0);q.put("ordens_enviadas",0);
                q.put("nota","Somente contagens e categorias fixas. Elementos omitidos permanecem omitidos. Contagens não provam identidade de controles, execução, autenticação ou conta prática. Nenhuma ação externa.");
                j.put("diagnostico_navegacao",q);
            }
            if(structuralOnly&&!integrated){
                JSONObject visual=new JSONObject();visual.put("metodo","NAO_SOLICITADO");visual.put("nota","Sessão exclusivamente estrutural. Não houve solicitação de projeção ou leitura de pixels.");visual.put("precos_confirmados",false);visual.put("ohlc_confirmados",false);visual.put("imagens_exportadas",0);visual.put("ordens_enviadas",0);visual.put("sessoes",new JSONArray());j.put("diagnostico_visual",visual);
            }else j.put("diagnostico_visual",LiveVision.report());
            j.put("inventario_excedentes",discardedInventory);j.put("amostras_ou_campos_excedentes",discardedSamples);
            JSONArray c=new JSONArray();for(JSONObject n:found.values())c.put(n);j.put("controles_candidatos",c);
            JSONArray inv=new JSONArray();for(JSONObject n:inventory.values())inv.put(n);j.put("inventario_estrutura",inv);
            JSONObject counts=new JSONObject();for(Map.Entry<String,Integer> e:valueCounts.entrySet())counts.put(e.getKey(),e.getValue());
            j.put("contagem_valores_candidatos",counts);
            if(marketInventory!=null){
                JSONArray assets=new JSONArray(),modes=new JSONArray();
                for(IqMarketInventory.Entry e:marketInventory.assets.values())assets.put(new JSONObject()
                    .put("ativo_candidato",e.label).put("primeira_leitura_ms",e.first).put("ultima_leitura_ms",e.last)
                    .put("quadros",e.frames).put("maior_sequencia",e.maxRun)
                    .put("rotulo_estavel_candidato",e.maxRun>=2)
                    .put("quadros_linha_comum",e.ordinaryRowFrames).put("quadros_linha_fechada",e.closedRowFrames)
                    .put("disponibilidade_confirmada",false));
                for(IqMarketInventory.Entry e:marketInventory.modes.values())modes.put(new JSONObject()
                    .put("modalidade_candidata",e.label).put("quadros",e.frames).put("maior_sequencia",e.maxRun));
                j.put("inventario_ativos",new JSONObject().put("schema",IqMarketInventory.VERSION)
                    .put("origem","LISTA_IQ_OPTION_NATIVA_SOMENTE_LEITURA").put("quadros_aceitos",marketInventory.acceptedFrames)
                    .put("quadros_com_rotulo_nao_reconhecido",marketInventory.unknownAssetLabelFrames)
                    .put("quadros_com_nome_em_linha_comum",marketInventory.framesOrdinary)
                    .put("quadros_com_nome_em_linha_fechada",marketInventory.framesClosed)
                    .put("categorias_selecionadas_observadas",new JSONObject(marketInventory.categories))
                    .put("quadros_categorias_ambiguas",marketInventory.ambiguousCategoryFrames)
                    .put("rotulos_descartados_por_limite",marketInventory.dropped).put("limite_atingido",marketInventory.truncated)
                    .put("bloqueios",new JSONObject(marketInventory.blocks)).put("ativos",assets).put("modalidades_sem_vinculo",modes)
                    .put("lista_completa_confirmada",false).put("mercados_abertos_confirmados",false).put("ordens_enviadas",0)
                    .put("nota","Somente rotulos normalizados dentro da lista conhecida assetsList. Distingue os campos optionItemName e optionClosedItemName; seus contadores registram tipos de linha observados, nao disponibilidade atual. Categorias selecionadas sao observadas separadamente, sem vinculo por proximidade. Visibilidade nao confirma mercado aberto nem rentabilidade. Rolagem e selecao exclusivamente manuais. Nenhum saldo, imagem, texto livre ou cotacao externa."));
            }
            j.put("amostras_mercado",samples);
            j.put("candles_ohlc_confirmados",false);
            j.put("nota_ohlc","Campos OHLC isolados não confirmam um candle completo. Horários de expiração podem ser contagem ou hora exibida.");
            return j.toString(2);
        }catch(JSONException e){return "Erro ao gerar relatório";}
    }
}
