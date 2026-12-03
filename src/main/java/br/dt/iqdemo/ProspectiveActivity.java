package br.dt.iqdemo;
import android.app.*;
import android.content.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.time.Instant;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.json.*;

public final class ProspectiveActivity extends Activity {
    final Handler h=new Handler(Looper.getMainLooper());
    final int[] minutes={15,30,60,120,240};
    Spinner duration;Button start,stop,share;TextView status,results;
    ProspectiveScan engine;
    DurationResearch durations;
    DurationResearch.Memory durationMemory;
    Thread worker;int generation,scans,errors,late;
    long begun,deadline,startedWall,next;
    boolean running;
    long priorEvidence,priorSelections,priorContext;
    static boolean storageBlocked;
    static String durableReport="";
    String stage="AGUARDANDO",startupDiagnostic="";
    long startupAttempt;
    Button diagnostic;
    String sessionId="",reason="",report="",legacyToPreserve="";
    String[] availability=new String[ProspectiveScan.N];
    final Runnable ticker=new Runnable(){public void run(){
        if(!running)return;
        long now=SystemClock.elapsedRealtime();
        if(now>=deadline){finishSession("PRAZO_ENCERRADO");return;}
        try{render();
        if(worker==null&&now>=next){
            if(engine.pending==null||System.currentTimeMillis()>=engine.pending.target+ProspectiveScan.MINUTE+3000)fetch();
        }
        if(running)h.postDelayed(this,1000);
        }catch(RuntimeException e){abortUncertain("ATUALIZAR_SESSAO",e);}
    }};
    TextView text(LinearLayout p,String s,int size){TextView v=new TextView(this);v.setText(s);v.setTextSize(size);v.setPadding(0,8,0,8);p.addView(v);return v;}
    Button button(LinearLayout p,String s,View.OnClickListener click){Button b=new Button(this);b.setText(s);b.setAllCaps(false);b.setMinHeight(48);b.setOnClickListener(click);p.addView(b);return b;}
    @Override public void onCreate(Bundle saved){
        super.onCreate(saved);
        ScrollView sc=new ScrollView(this);LinearLayout p=new LinearLayout(this);p.setOrientation(1);p.setPadding(24,48,24,30);sc.addView(p);
        text(p,"DT "+AppVersion.display()+" | Pesquisa contextual",24);
        text(p,"6 ativos • 56 estratégias por ativo (336 sinais-base) • 8 vencimentos (2.688 combinações)",18);
        text(p,"Dados públicos Binance Spot. Simulação direcional local de 1 minuto, com abertura e fechamento teóricos do candle FUTURO. Não envia ordens, não é execução Spot nem IQ Option. Sem credenciais.",15);
        text(p,"Capital virtual US$ 10.000 • risco fixo US$ 25 • perda/drawdown máximo US$ 200 • payout hipotético 80%, sem taxa adicional, empate devolvido integralmente. Sem Gale. Duas carteiras independentes: contextual e controle 0.12.0. A contextual só seleciona se houver evidência prospectiva suficiente.",14);
        text(p,"Duração da sessão",16);
        duration=new Spinner(this);ArrayAdapter<String> a=new ArrayAdapter<>(this,android.R.layout.simple_spinner_item,new String[]{"15 minutos","30 minutos","60 minutos","120 minutos","4 horas"});a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);duration.setAdapter(a);p.addView(duration);
        start=button(p,"Iniciar robô multiativo",v->confirm());
        stop=button(p,"Encerrar sessão",v->finishSession("ENCERRADO_PELO_USUARIO"));stop.setEnabled(false);
        status=text(p,"Pronto. Mantenha o DT aberto durante a sessão.",15);
        results=text(p,"Nenhuma sessão iniciada nesta tela.",16);
        share=button(p,"Exportar último relatório de operações",v->export());
        diagnostic=button(p,"Exportar diagnóstico de inicialização",v->exportStartup());
        button(p,"Recuperar memória por arquivo",v->chooseRecovery());
        startupDiagnostic=getSharedPreferences("dt_startup_diag_v1",MODE_PRIVATE).getString("last","");
        report=storageBlocked?durableReport:getSharedPreferences("dt_prospective_v1",MODE_PRIVATE).getString("last","");
        if(storageBlocked){start.setEnabled(false);status.setText("Gravação não confirmada. Feche o processo do DT antes de iniciar outra sessão.");}
        share.setEnabled(!report.isEmpty());
        if(!report.isEmpty()){
            try{JSONObject prev=new JSONObject(report);results.setText("Último relatório: "+prev.optString("estado")+" | "+prev.optInt("operacoes_liquidadas")+" operações liquidadas | saldo "+money(prev.optInt("saldo_centavos",ProspectiveScan.INITIAL))+". Pendências de sessão interrompida não são liquidadas.");}catch(JSONException ignored){}
        }
        if(!report.isEmpty())try{JSONObject old=new JSONObject(report);if(!("DT "+AppVersion.name()).equals(old.optString("app")))status.setText("Versão instalada: "+AppVersion.name()+" | último relatório: "+old.optString("app")+(storageBlocked?". Reinicie o processo do DT antes de tentar novamente.":". Toque em iniciar para validar a memória."));}catch(JSONException ignored){}
        button(p,"Exportar relatório anterior 0.11.1 preservado",v->exportLegacy());
        setContentView(sc);
    }
    void confirm(){
        if(running||storageBlocked)return;
        int m=minutes[duration.getSelectedItemPosition()];
        new AlertDialog.Builder(this).setTitle("Iniciar sessão prospectiva").setMessage("Monitorar BTC, ETH, SOL, BNB, XRP e ADA/USDT por "+m+" minutos? O DT consultará somente a fonte pública HTTPS. Registra decisões antes da vela alvo e avalia após o fechamento. As duas carteiras são fictícias, reiniciam a cada sessão. A memória legada e contextual anterior é mantida. Hipóteses Alex e vencimentos de 1, 3, 5, 10, 15, 30, 60 e 120 minutos são pesquisados em sombra. Pendências ao encerrar não contam como resultados; use 4 horas para observar H2. O último relatório detalhado é substituído. Exporte-o antes se necessário. Sair da tela encerra a sessão.")
            .setNegativeButton("Cancelar",null).setPositiveButton("Iniciar",(d,w)->begin(m)).show();
    }
    void begin(int m){
        if(running||storageBlocked)return;
        startupAttempt=System.currentTimeMillis();
        stage="LER_PREFERENCIAS";
        try{
            SharedPreferences prefs=getSharedPreferences("dt_prospective_v1",MODE_PRIVATE);
            String raw=prefs.getString("learning_v1","");durableReport=prefs.getString("last","");report=durableReport;
            LearningMemory migrated=null;legacyToPreserve="";
            if(raw.isEmpty()&&!prefs.contains("learning_initialized")&&!report.isEmpty()){
                stage="MIGRAR_0111";migrated=ProspectiveMigration.read(report);legacyToPreserve=report;
            }
            SessionBootstrap.Ready ready=SessionBootstrap.open(raw,prefs.contains("learning_initialized"),
                prefs.getString("context_v1",""),prefs.contains("context_initialized"),migrated,x->stage=x);
            LearningMemory memory=ready.legacy;ContextMemory context=ready.context;
            stage="LER_MEMORIA_MULTIDURACAO";
            String durationRaw=prefs.getString("duration_v1","");
            if(durationRaw.isEmpty()&&(prefs.contains("duration_initialized")||(!report.isEmpty()&&new JSONObject(report).has("laboratorio_multiduracao"))))throw new IllegalStateException("Memoria multiduracao ausente");
            if(!durationRaw.isEmpty()&&(!prefs.contains("duration_initialized")||raw.isEmpty()))throw new IllegalStateException("Memoria multiduracao incompativel");
            durationMemory=durationRaw.isEmpty()?new DurationResearch.Memory(memory.lastCommitted):DurationResearch.Memory.decode(CheckpointStorage.unpack(durationRaw),memory.encode(),context.encode(memory.encode()),memory.lastCommitted);
            durationMemory.abandonInterrupted();
            priorEvidence=memory.observations();priorSelections=memory.selected();priorContext=context.observations();
            stage="CRIAR_MOTOR";memory.sessions++;engine=new ProspectiveScan(memory,context);
        }catch(Exception e){recordStartup(stage,e);status.setText("Inicialização bloqueada: "+stage+". Se houver arquivo de recuperação verificado, use Recuperar memória por arquivo. Exporte o diagnóstico se necessário. Memória não substituída.");return;}
        sessionId=UUID.randomUUID().toString();scans=errors=late=0;Arrays.fill(availability,"AGUARDANDO");
        generation++;running=true;reason="EM_ANDAMENTO";begun=SystemClock.elapsedRealtime();startedWall=System.currentTimeMillis();deadline=begun+m*60000L;next=begun;
        durations=new DurationResearch(durationMemory,startedWall);
        start.setEnabled(false);duration.setEnabled(false);stop.setEnabled(true);share.setEnabled(false);getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        stage="PRIMEIRO_CHECKPOINT";
        if(!save()){finishSession("FALHA_ARMAZENAMENTO");return;}
        stage="SESSAO_INICIADA";recordStartup(stage,null);
        status.setText("Sessão iniciada. Memória recuperada: "+priorEvidence+" avaliações. Consultando mercados...");
        try{render();}catch(RuntimeException e){abortUncertain("RENDER_INICIAL",e);return;}
        h.post(ticker);
    }
    void fetch(){
        int ticket=generation;boolean[] train=engine.needsHistory();scans++;next=SystemClock.elapsedRealtime()+30000;
        status.setText("Consultando mercados públicos e validando candles...");
        worker=new Thread(()->{
            try{
                ProspectiveScan.Batch b=ProspectiveFeed.fetch(train);
                h.post(()->{if(!valid(ticket))return;try{accept(ticket,b);}catch(RuntimeException e){abortUncertain("PROCESSAR_LOTE",e);}});
            }catch(RecentM1Public.HttpStatusException e){
                h.post(()->{if(valid(ticket)){worker=null;errors++;finishSession("FONTE_HTTP_"+e.status);}});
            }catch(Exception e){h.post(()->{if(valid(ticket)){worker=null;errors++;status.setText("Lote indisponível; nenhuma decisão criada.");next=SystemClock.elapsedRealtime()+30000;if(!save())finishSession("FALHA_ARMAZENAMENTO");}});}
        },"DT-Prospective");worker.start();
    }
    boolean valid(int ticket){return running&&generation==ticket;}
    void abortUncertain(String phase,Exception error){
        storageBlocked=true;recordStartup(phase,error);finishSession("FALHA_INTERNA_"+phase);
    }
    void accept(int ticket,ProspectiveScan.Batch b){
        if(!valid(ticket))return;
        worker=null;long mono=SystemClock.elapsedRealtime(),now=System.currentTimeMillis();
        if(mono>=deadline){finishSession("PRAZO_ENCERRADO");return;}
        if(Math.abs((now-startedWall)-(mono-begun))>2000){finishSession("RELOGIO_ALTERADO");return;}
        availability=b.status.clone();
        boolean settled=engine.settle(b,now);
        durations.observe(b,now);
        if(settled){
            if(!save()){finishSession("FALHA_ARMAZENAMENTO");return;}
            if(engine.uncertain){finishSession("RESULTADO_SELECIONADO_INDISPONIVEL");return;}
        }
        if(engine.pending==null){
            ProspectiveScan.Round q=engine.plan(b,now,startedWall+(deadline-begun));
            if(q!=null){
                if(!save()){engine.invalidate("DECISAO_NAO_PERSISTIDA");finishSession("FALHA_ARMAZENAMENTO");return;}
                if(engine.pending==q){
                    if(!engine.confirmPersisted(q,System.currentTimeMillis())){
                        late++;engine.invalidate("DECISAO_FORA_DO_PRAZO");
                    }else{
                        durations.register(q);
                        if(!save()){engine.invalidate("DECISAO_NAO_PERSISTIDA");finishSession("FALHA_ARMAZENAMENTO");return;}
                        if(System.currentTimeMillis()+5000>=q.target){
                            durations.cancel(q,System.currentTimeMillis());late++;engine.invalidate("DECISAO_FORA_DO_PRAZO");
                        }
                    }
                    if(!save()){finishSession("FALHA_ARMAZENAMENTO");return;}
                }
            }
        }
        next=SystemClock.elapsedRealtime()+15000;
        status.setText(engine.pending==null?"Aguardando próxima janela de decisão.":"Decisão registrada. Aguardando fechamento da vela alvo.");
        if(!save()){finishSession("FALHA_ARMAZENAMENTO");return;}
        render();
    }
    void finishSession(String why){
        if(!running)return;
        running=false;generation++;h.removeCallbacks(ticker);
        if(worker!=null){worker.interrupt();worker=null;}
        reason=why;engine.stop("NAO_LIQUIDADO_"+why);durations.stop(System.currentTimeMillis());
        boolean saved=!storageBlocked&&save();
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);start.setEnabled(!storageBlocked);duration.setEnabled(true);stop.setEnabled(false);share.setEnabled(!report.isEmpty());
        status.setText(why+(saved?" | relatório disponível.":" | exporte o diagnóstico de inicialização. O último relatório confirmado é preservado; reinicie o processo do DT."));if(saved)render();
    }
    @Override protected void onPause(){if(running)finishSession("SAIU_DA_TELA");super.onPause();}
    @Override protected void onDestroy(){if(running)finishSession("TELA_ENCERRADA");super.onDestroy();}
    static String money(int cents){return String.format(new Locale("pt","BR"),"US$ %,.2f",cents/100.0);}
    void render(){
        if(engine==null)return;
        ContextResearch c=engine.challenger;
        StringBuilder s=new StringBuilder("CONTEXTUAL | saldo: ").append(money(c.balance)).append(" | resultado: ").append(money(c.balance-ProspectiveScan.INITIAL)).append(" | drawdown: ").append(money(c.drawdown)).append("\nOperações: ").append(c.stats.n()).append(" | V/D/E: ").append(c.stats.wins).append('/').append(c.stats.losses).append('/').append(c.stats.ties).append(" | abstenções: ").append(c.abstain).append("\n\nCONTROLE 0.12.0 | saldo: ").append(money(engine.balance)).append("\nResultado: ").append(money(engine.balance-ProspectiveScan.INITIAL))
          .append(" | drawdown: ").append(money(engine.drawdown)).append("\nOperações liquidadas: ").append(engine.pickedStats.n())
          .append(" | V/D/E: ").append(engine.pickedStats.wins).append('/').append(engine.pickedStats.losses).append('/').append(engine.pickedStats.ties)
          .append("\nRodadas registradas: ").append(engine.rounds.size()).append(" | consultas: ").append(scans);
        if(running)s.append(" | restante: ").append(Math.max(0,(deadline-SystemClock.elapsedRealtime())/1000)).append(" s");
        if(engine.pending!=null){ProspectiveScan.Round r=engine.pending;s.append("\nVela alvo: ").append(Instant.ofEpochMilli(r.target)).append("\n").append(r.picked==null?"Sem operação na carteira; avaliação paralela":ProspectiveScan.SYMBOLS[r.picked.asset]+" • "+StrategyLab.NAMES[r.picked.rule]+" • "+(r.picked.direction>0?"ALTA":"BAIXA"));}
        if(engine.pending!=null&&engine.pending.context!=null){ContextResearch.Round q=engine.pending.context;s.append("\nContextual: ").append(q.picked==null?q.reason:ProspectiveScan.SYMBOLS[q.picked.asset]+" • "+ContextResearch.name(q.picked.rule)+" • "+MarketContext.NAMES[q.picked.regime]);}
        for(int i=0;i<ProspectiveScan.N;i++){
            int n=0;for(ProspectiveScan.Stats t:engine.shadow[i])n+=t.n();
            s.append("\n").append(ProspectiveScan.SYMBOLS[i]).append(" | ").append(availability[i]).append(" | ").append(n).append(" sinais avaliados");
        }
        s.append("\nMemória: ").append(engine.memory.observations()).append(" avaliações acumuladas | ").append(engine.memory.selected()).append(" seleções avaliadas");
        int ready=0;for(int i=0;i<ProspectiveScan.N;i++)for(int k=StrategyLab.BASE;k<ProspectiveScan.K;k++)if(StrategyLab.gate(engine.memory.histories[i][k]).eligible())ready++;
        s.append("\nLaboratório antigo: ").append(ready).append(" / 168 aprovadas pela regra 0.12.0.").append("\nEvidência contextual: ").append(c.memory.observations()).append(" (variantes novas: ").append(c.memory.variantObservations()).append(").").append("\nLaboratório Alex (sombra): ").append(c.memory.alexObservations()).append(" avaliações acumuladas; 12 hipóteses + 2 controles, sem seleção.");
        s.append("\n\nMULTIDURAÇÃO | somente pesquisa");
        for(int h=0;h<DurationResearch.H;h++)s.append("\n").append(DurationResearch.MINUTES[h]).append(" min: ").append(durationMemory.resolved[h]-durations.beforeResolved[h]).append(" avaliados na sessão | ").append(durationMemory.pending(h)).append(" pendentes | ").append(durationMemory.resolved[h]).append(" acumulados");
        results.setText(s.toString());
    }
    static JSONObject stats(ProspectiveScan.Stats s)throws JSONException{
        return new JSONObject().put("n",s.n()).put("n_decisivos",s.decisive()).put("taxa_acerto_decisiva_pct",s.decisive()==0?JSONObject.NULL:100.0*s.wins/s.decisive()).put("vitorias",s.wins).put("derrotas",s.losses).put("empates",s.ties).put("resultado_teorico_centavos",s.net()).put("score_heuristico",s.score());
    }
    static JSONObject wallet(int balance,int dd,int unresolved,ProspectiveScan.Stats s)throws JSONException{return new JSONObject().put("saldo_centavos",balance).put("drawdown_centavos",dd).put("selecoes_sem_liquidacao",unresolved).put("resultado",stats(s));}
    boolean save(){
        if(storageBlocked)return false;
        try{
            JSONObject j=new JSONObject().put("app","DT "+AppVersion.name()).put("tipo","ROBO_MULTIATIVO_PROSPECTIVO_LOCAL").put("motor",ProspectiveScan.VERSION).put("motor_sinais",ShortDemo.VERSION)
              .put("id_sessao",sessionId).put("estado",reason).put("inicio_utc_ms",startedWall).put("duracao_configurada_ms",deadline-begun).put("atualizado_utc_ms",System.currentTimeMillis())
              .put("fonte",RecentM1.BASE).put("intervalo_segundos",60).put("ordens_corretora",0).put("conta_conectada",false).put("execucao_real",false).put("payout_hipotetico_pct",ShortDemo.PAYOUT_PERCENT)
              .put("capital_inicial_centavos",ProspectiveScan.INITIAL).put("risco_centavos",ProspectiveScan.RISK).put("custo_centavos",0).put("empate_resultado_centavos",0).put("modelo_liquidacao","PAYOUT80_SEM_TAXA_EMPATEREEMBOLSO").put("limite_perda_drawdown_centavos",ProspectiveScan.LIMIT)
              .put("saldo_centavos",engine.balance).put("drawdown_centavos",engine.drawdown).put("operacoes_liquidadas",engine.pickedStats.n()).put("custos_liquidados_centavos",0).put("resultado_carteira",stats(engine.pickedStats))
              .put("selecoes_sem_liquidacao",engine.unresolved).put("consultas",scans).put("erros_consulta",errors).put("decisoes_atrasadas",late)
              .put("nota","Decisões persistidas antes do candle alvo; abertura/fechamento teóricos posteriores, sem fill, spread ou slippage observado. Payout hipotético 80%, sem taxa adicional, empate reembolsado. Histórico inicial congelado por ativo e memória prospectiva separada. Regras originais: mínimo 30 resultados decisivos, resultado positivo e ranking Wilson nominal; após 30 resultados decisivos recentes usa apenas memória recente. Empates não entram na taxa de acerto decisiva. Laboratório: pares de regras concordantes, triagem fixa de 30 resultados decisivos positivos, validação posterior de 50 decisivos com resultado positivo e Wilson nominal superior a 5/9; bloqueio se a validação recente não atender aos critérios. Não são amostras independentes, nem garantia de rentabilidade. Sem Gale. Campos legados descrevem a carteira CONTROLE 0.12.0; carteira_contextual descreve a nova carteira principal. Ambas reiniciadas por sessão. As contagens legadas de selecionadas incluem a seleção do controle e as sessões anteriores. Não são preços IQ Option nem execução Spot.");
            j.put("aprendizado",new JSONObject().put("schema",LearningMemory.VERSION).put("origem",engine.memory.origin).put("sessoes_iniciadas",engine.memory.sessions).put("avaliacoes_antes_sessao",priorEvidence).put("avaliacoes_acumuladas",engine.memory.observations()).put("selecoes_antes_sessao",priorSelections).put("selecoes_acumuladas",engine.memory.selected()).put("ultimo_alvo_comprometido_ms",engine.memory.lastCommitted).put("ultimo_alvo_resolvido_ms",engine.memory.lastResolved).put("janela_recente_max",LearningMemory.RECENT).put("laboratorio",StrategyLab.VERSION).put("regras_originais",StrategyLab.BASE).put("regras_experimentais",ProspectiveScan.K-StrategyLab.BASE));
            ContextResearch challenger=engine.challenger;ContextMemory cm=challenger.memory;
            j.put("carteira_contextual",wallet(challenger.balance,challenger.drawdown,challenger.unresolved,challenger.stats).put("abstencoes_rodadas_avaliadas",challenger.abstain));
            j.put("carteira_controle_0_12",wallet(engine.balance,engine.drawdown,engine.unresolved,engine.pickedStats));
            j.put("comparacao_contextual",new JSONObject().put("motor",ContextResearch.VERSION).put("schema",ContextMemory.VERSION).put("inicio_apos_ultimo_alvo_legado_ms",cm.since).put("avaliacoes_contextuais_antes",priorContext).put("avaliacoes_contextuais_acumuladas",cm.observations()).put("avaliacoes_variantes_acumuladas",cm.variantObservations()).put("rodadas_liquidadas_acumuladas",cm.rounds)
                .put("contextual_acumulado",stats(cm.primary)).put("controle_acumulado",stats(cm.control)).put("abstencoes_contextual",cm.primaryAbstain).put("abstencoes_controle",cm.controlAbstain).put("sem_resultado_contextual",cm.primaryMissing).put("sem_resultado_controle",cm.controlMissing)
                .put("min_global_decisivos",ContextResearch.GLOBAL_MIN).put("min_contexto_decisivos",ContextResearch.CONTEXT_MIN).put("janela_contexto",ContextMemory.WINDOW).put("limite_score",ContextResearch.BREAK_EVEN).put("nota","Campos legados e controle 0.12.0 conservam a seleção anterior. O contextual usa somente resultados prospectivos passados, não histórico inicial: mínimo global 30 e contextual 20 decisivos, ambos lucro positivo e Wilson nominal > 5/9; veto se últimas 10 decisivas globais não forem positivas; experimentais ainda exigem triagem/validação 30/50. Regimes por eficiência direcional 20 candles (>=0.30) e média true range 20 / 40 anteriores (>=1.20 = alta relativa); amostra insuficiente = desconhecido. Limiares são hipóteses fixadas antes dos novos testes, não garantia estatística. Evidências correlacionadas. Rodadas sem sinais de ambos não entram na comparação de rodadas avaliadas; resultados faltantes não são inventados. Não atribui contexto a observações antigas."));
            JSONArray contextRecords=new JSONArray(),variantDefs=new JSONArray();
            for(int k=StrategyLab.COUNT;k<ContextMemory.RULES;k++)variantDefs.put(new JSONObject().put("regra",ContextResearch.name(k)).put("definicao",ContextResearch.definition(k)));
            for(Map.Entry<Integer,LearningMemory.History> entry:cm.records.entrySet()){
                int key=entry.getKey(),asset=ContextMemory.asset(key),rule=ContextMemory.rule(key),regime=ContextMemory.regime(key);LearningMemory.History hist=entry.getValue();
                JSONObject x=new JSONObject().put("ativo",ProspectiveScan.SYMBOLS[asset]).put("regra",ContextResearch.name(rule)).put("contexto",regime==ContextMemory.GLOBAL?"GLOBAL_VARIANTE":MarketContext.NAMES[regime]).put("total",stats(hist.total)).put("recente",stats(hist.window()));
                if(regime==ContextMemory.GLOBAL){StrategyLab.Gate gate=StrategyLab.gate(hist);x.put("estado_laboratorio",gate.state).put("triagem",stats(gate.screen)).put("validacao_posterior",stats(gate.validation));}
                contextRecords.put(x);
            }
            JSONArray alexModels=new JSONArray();
            for(int a=0;a<ProspectiveScan.N;a++)for(int k=ContextMemory.ALEX_START;k<ContextMemory.RULES;k++){
                LearningMemory.History hist=cm.history(a,k,ContextMemory.GLOBAL);StrategyLab.Gate gate=StrategyLab.gate(hist);
                alexModels.put(new JSONObject().put("ativo",ProspectiveScan.SYMBOLS[a]).put("regra",ContextResearch.name(k)).put("modo","SOMBRA")
                    .put("controle",k-ContextMemory.ALEX_START>=AlexResearch.HYPOTHESES).put("total",stats(hist.total)).put("recente",stats(hist.window()))
                    .put("triagem",stats(gate.screen)).put("validacao_posterior",stats(gate.validation)).put("estado_evidencia",gate.state)
                    .put("resultado_hipotetico_payout72_centavos",1800L*hist.total.wins-2500L*hist.total.losses));
            }
            j.put("laboratorio_alex",new JSONObject().put("schema",AlexResearch.VERSION).put("hipoteses",AlexResearch.HYPOTHESES)
                .put("controles",AlexResearch.COUNT-AlexResearch.HYPOTHESES).put("avaliacoes_acumuladas",cm.alexObservations())
                .put("nota","Hipoteses OHLC inspiradas nas transcricoes, parametros proprios nao confirmados pelo autor. Somente sombra, nenhum sinal Alex pode selecionar carteira. Pivos confirmados antes do candle de sinal. Payout72 e sensibilidade hipotetica por modelo, sem soma de carteiras. Sinais correlacionados, sem inferencia de rentabilidade. Dados de volume e intravela nao incluidos. Rodadas apenas Alex podem aumentar abstencoes das carteiras anteriores.")
                .put("modelos",alexModels));
            j.put("memoria_contextual",contextRecords).put("variantes_parametros",variantDefs);
            JSONArray markets=new JSONArray(),rules=new JSONArray(),rounds=new JSONArray();
            for(int i=0;i<ProspectiveScan.N;i++){
                JSONArray models=new JSONArray();
                for(int k=0;k<ProspectiveScan.K;k++){
                    LearningMemory.History hist=engine.memory.histories[i][k];
                    JSONObject model=new JSONObject().put("regra",StrategyLab.NAMES[k]).put("definicao",StrategyLab.definition(k)).put("experimental",k>=StrategyLab.BASE)
                        .put("historico",engine.base[i]==null||k>=StrategyLab.BASE?JSONObject.NULL:stats(engine.base[i][k])).put("prospectivo_paralelo",stats(engine.shadow[i][k]))
                        .put("memoria_prospectiva_total",stats(hist.total)).put("memoria_recente",stats(hist.window())).put("selecionadas_acumuladas",stats(hist.selected));
                    if(k>=StrategyLab.BASE){StrategyLab.Gate gate=StrategyLab.gate(hist);model.put("estado_laboratorio",gate.state).put("triagem",stats(gate.screen)).put("validacao_posterior",stats(gate.validation));}
                    models.put(model);
                }
                markets.put(new JSONObject().put("ativo",ProspectiveScan.SYMBOLS[i]).put("status_dados",availability[i]).put("fim_historico_exclusivo_ms",engine.baselineEnd[i]).put("sha256_historico",engine.baselineDigest[i]==null?JSONObject.NULL:engine.baselineDigest[i]).put("selecionadas",stats(engine.pickedByAsset[i])).put("modelos",models));
            }
            for(int k=0;k<ProspectiveScan.K;k++)rules.put(new JSONObject().put("regra",StrategyLab.NAMES[k]).put("selecionadas",stats(engine.pickedByRule[k])));
            for(ProspectiveScan.Round r:engine.rounds){
                JSONArray cs=new JSONArray(),bars=new JSONArray(),available=new JSONArray();
                for(ProspectiveScan.Candidate c:r.candidates)cs.put(new JSONObject().put("ativo",ProspectiveScan.SYMBOLS[c.asset]).put("regra",StrategyLab.NAMES[c.rule]).put("direcao",c.direction).put("base_score",c.basis).put("n_anterior",c.n).put("vitorias_anteriores",c.wins).put("derrotas_anteriores",c.losses).put("empates_anteriores",c.ties).put("net_anterior_centavos",c.net).put("score",c.score).put("elegivel",c.eligible).put("selecionado",c==r.picked).put("resultado",c.outcome==null?JSONObject.NULL:c.outcome));
                for(int i=0;i<ProspectiveScan.N;i++){
                    available.put(new JSONObject().put("ativo",ProspectiveScan.SYMBOLS[i]).put("status",r.availability[i]).put("sha256_amostra_sinal",r.digests[i]==null?JSONObject.NULL:r.digests[i]));
                    CandleCsv.Candle b=r.outcomes[i];if(b!=null)bars.put(new JSONObject().put("ativo",ProspectiveScan.SYMBOLS[i]).put("abertura_utc_ms",b.time.toEpochMilli()).put("open",b.o.toPlainString()).put("high",b.h.toPlainString()).put("low",b.l.toPlainString()).put("close",b.c.toPlainString()));
                }
                JSONObject round=new JSONObject().put("decisao_utc_ms",r.decision).put("primeira_persistencia_confirmada_utc_ms",r.persistedAt==0?JSONObject.NULL:r.persistedAt).put("fonte_inicio_ms",r.serverStart).put("fonte_fim_ms",r.serverEnd).put("fim_sinais_exclusivo_ms",r.signalEnd).put("alvo_abertura_utc_ms",r.target).put("alvo_fechamento_utc_ms",r.target+60000).put("estado",r.state).put("motivo",r.reason).put("avaliado_utc_ms",r.resolvedAt).put("resultado_carteira_centavos",r.net).put("saldo_centavos",r.balance).put("mercados",available).put("candidatos",cs).put("candles_alvo",bars);
                if(r.context!=null){
                    JSONArray regimes=new JSONArray(),signals=new JSONArray();
                    for(int i=0;i<ProspectiveScan.N;i++){MarketContext x=r.context.markets[i];regimes.put(new JSONObject().put("ativo",ProspectiveScan.SYMBOLS[i]).put("regime",x==null||x.id==MarketContext.UNKNOWN?"DESCONHECIDO":MarketContext.NAMES[x.id]).put("eficiencia_20",x==null?JSONObject.NULL:x.efficiency).put("volatilidade_relativa",x==null?JSONObject.NULL:x.relativeVolatility).put("true_range_fracao_preco",x==null?JSONObject.NULL:x.atrFraction));}
                    for(ContextResearch.Signal z:r.context.signals)signals.put(new JSONObject().put("ativo",ProspectiveScan.SYMBOLS[z.asset]).put("regra",ContextResearch.name(z.rule)).put("direcao",z.direction).put("regime",MarketContext.NAMES[z.regime]).put("evidencia_global_antes",stats(z.global)).put("evidencia_contexto_antes",stats(z.local)).put("ultimas_10_decisivas_antes",stats(z.last10)).put("score",z.score).put("motivo",z.gate).put("selecionado",z==r.context.picked).put("resultado",z.outcome==null?JSONObject.NULL:z.outcome));
                    round.put("contextual",new JSONObject().put("motivo",r.context.reason).put("saldo_centavos",r.context.balance).put("resultado_centavos",r.context.net).put("regimes",regimes).put("sinais",signals));
                }
                rounds.put(round);
            }
            j.put("mercados",markets).put("por_estrategia",rules).put("rodadas",rounds);
            j.put("laboratorio_multiduracao",DurationReport.build(durations));
            String newReport=j.toString(2),oldMemory=engine.memory.encode(),contextMemory=cm.encode(oldMemory),multiMemory=durationMemory.encode(oldMemory,contextMemory);
            SharedPreferences checkpoint=getSharedPreferences("dt_prospective_v1",MODE_PRIVATE);
            SharedPreferences.Editor editor=checkpoint.edit().putString("last",newReport).putString("learning_v1",CheckpointStorage.pack(oldMemory)).putBoolean("learning_initialized",true).putString("context_v1",CheckpointStorage.pack(contextMemory)).putBoolean("context_initialized",true).putString("duration_v1",CheckpointStorage.pack(multiMemory)).putBoolean("duration_initialized",true);
            String previousContext=checkpoint.getString("context_v1","");
            if(!previousContext.isEmpty()&&!checkpoint.contains("context_pre_alex_v1")&&CheckpointStorage.unpack(previousContext).substring(65).startsWith(ContextMemory.PRE_ALEX_VERSION+"\n"))editor.putString("context_pre_alex_v1",previousContext).putString("learning_pre_alex_v1",checkpoint.getString("learning_v1","")).putString("report_pre_alex_v1",checkpoint.getString("last",""));
            if(!legacyToPreserve.isEmpty())editor.putString("legacy_0_11_1",legacyToPreserve);
            boolean ok=editor.commit();if(ok){legacyToPreserve="";report=newReport;durableReport=newReport;}else{storageBlocked=true;recordStartup(stage.equals("PRIMEIRO_CHECKPOINT")?stage:"GRAVAR_CHECKPOINT",new IllegalStateException("commit retornou false"));}return ok;
        }catch(Exception e){storageBlocked=true;recordStartup(stage.equals("PRIMEIRO_CHECKPOINT")?stage:"SERIALIZAR_CHECKPOINT",e);return false;}
    }
    // Diagnostic is independent of the learning checkpoint and never overwrites the last session.
    void recordStartup(String phase,Exception error){
        try{
            JSONObject j=new JSONObject().put("app","DT "+AppVersion.name()).put("codigo_app",AppVersion.code())
                .put("tipo","DIAGNOSTICO_INICIALIZACAO_CONTEXTUAL").put("etapa",phase).put("sucesso",error==null)
                .put("tentativa_utc_ms",startupAttempt).put("atualizado_utc_ms",System.currentTimeMillis())
                .put("android_sdk",Build.VERSION.SDK_INT).put("motor",ProspectiveScan.VERSION).put("checkpoint_nao_confirmado",storageBlocked);
            SharedPreferences prefs=getSharedPreferences("dt_prospective_v1",MODE_PRIVATE);
            j.put("memoria_multiduracao_presente",prefs.contains("duration_v1")).put("memoria_legada_presente",prefs.contains("learning_v1")).put("memoria_contextual_presente",prefs.contains("context_v1")).put("backup_recuperacao_presente",prefs.contains("recovery_backup_original_v1"));
            if(prefs.contains("recovery_checksum_original_coincide"))j.put("checksum_original_coincide",prefs.getBoolean("recovery_checksum_original_coincide",false));
            String old=durableReport.isEmpty()?report:durableReport;
            if(!old.isEmpty())try{JSONObject prev=new JSONObject(old);JSONObject learn=prev.optJSONObject("aprendizado");j.put("ultimo_relatorio_app",prev.optString("app"));if(learn!=null)j.put("avaliacoes_ultimo_relatorio",learn.optLong("avaliacoes_acumuladas"));}catch(JSONException ignored){}
            if(error!=null){
                j.put("classe_erro",error.getClass().getSimpleName());
                JSONArray frames=new JSONArray();for(StackTraceElement f:error.getStackTrace())if(f.getClassName().startsWith("br.dt.iqdemo.")&&frames.length()<8)frames.put(f.getClassName()+"."+f.getMethodName()+":"+f.getLineNumber());
                j.put("local_erro",frames);
                // Internal validation reasons only; do not include arbitrary exception payloads.
                String msg=error.getMessage();
                if(msg!=null&&msg.length()<=100&&msg.matches("[A-Za-z0-9À-ÿ _.-]+")&&!(error instanceof NumberFormatException))j.put("motivo_erro",msg);
            }
            startupDiagnostic=j.toString(2);
            // Separate file: never flush the learning preferences while recording an error.
            getSharedPreferences("dt_startup_diag_v1",MODE_PRIVATE).edit().putString("last",startupDiagnostic).apply();
        }catch(Exception ignored){}
    }
    static final int RECOVERY_REQUEST=13102;
    void chooseRecovery(){
        if(running||storageBlocked){status.setText("Encerre a sessão ou reinicie o processo antes de recuperar.");return;}
        try{
            Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*");
            startActivityForResult(i,RECOVERY_REQUEST);
        }catch(RuntimeException e){status.setText("Seletor de arquivos indisponível.");}
    }
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(request!=RECOVERY_REQUEST||result!=RESULT_OK||data==null||data.getData()==null||running||storageBlocked)return;
        stage="RECUPERAR_MEMORIA";startupAttempt=System.currentTimeMillis();
        try{
            SharedPreferences prefs=getSharedPreferences("dt_prospective_v1",MODE_PRIVATE);
            String old=prefs.getString("learning_v1",""),last=prefs.getString("last","");
            durableReport=last;report=last;
            if(old.isEmpty()||!prefs.contains("learning_initialized")||prefs.contains("context_initialized")||prefs.contains("context_v1")||prefs.contains("recovery_backup_original_v1"))throw new IllegalStateException("Recuperacao nao aplicavel ao estado atual");
            LearningMemory valid=null;
            try{valid=LearningMemory.decode(CheckpointStorage.unpack(old));}catch(IllegalArgumentException expected){}
            if(valid!=null){status.setText("A memória atual já está íntegra: "+valid.observations()+" avaliações. Inicie normalmente.");return;}
            String imported;
            try(InputStream in=getContentResolver().openInputStream(data.getData())){
                if(in==null)throw new IOException("Arquivo indisponivel");
                ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] buf=new byte[8192];int n;
                while((n=in.read(buf))!=-1){if(n==0)continue;if(out.size()+n>3000000)throw new IOException("Arquivo acima do limite");out.write(buf,0,n);}
                imported=new String(out.toByteArray(),StandardCharsets.UTF_8);
            }
            MemoryRecovery.Verified verified=MemoryRecovery.verify(imported,last,old);
            String msg="Recuperar "+verified.memory.observations()+" avaliações e "+verified.memory.selected()+" seleções, conferidas com o último relatório local? "+(verified.originalChecksumMatches?"A assinatura original coincide com a reconstrução. ":"A assinatura original não coincide ou não pôde ser lida; a recuperação foi conferida com os resultados e contagens do relatório local. ")+"A cópia original será preservada. A carteira contextual começa sem dados contextuais antigos.";
            new AlertDialog.Builder(this).setTitle("Confirmar recuperação").setMessage(msg).setNegativeButton("Cancelar",null)
                .setPositiveButton("Recuperar",(d,v)->applyRecovery(old,last,verified)).show();
        }catch(Exception e){recordStartup(stage,e);status.setText("Recuperação não realizada. "+(e.getMessage()==null?e.getClass().getSimpleName():e.getMessage())+". Memória anterior preservada.");}
    }
    void applyRecovery(String old,String last,MemoryRecovery.Verified verified){
        if(running||storageBlocked)return;
        try{
            SharedPreferences prefs=getSharedPreferences("dt_prospective_v1",MODE_PRIVATE);
            if(!old.equals(prefs.getString("learning_v1",""))||!last.equals(prefs.getString("last",""))||prefs.contains("context_v1")||prefs.contains("context_initialized")||prefs.contains("recovery_backup_original_v1"))throw new IllegalStateException("Estado mudou durante a confirmacao");
            String packed=CheckpointStorage.pack(verified.canonical);
            SessionBootstrap.open(packed,true,"",false,null,x->{});
            boolean ok=prefs.edit().putString("recovery_backup_original_v1",CheckpointStorage.backupOriginal(old)).putString("recovery_backup_report_v1",last)
                .putBoolean("recovery_checksum_original_coincide",verified.originalChecksumMatches).putString("learning_v1",packed).putBoolean("learning_initialized",true).commit();
            if(!ok){storageBlocked=true;throw new IOException("Gravacao nao confirmada");}
            stage="MEMORIA_RECUPERADA";recordStartup(stage,null);
            status.setText("Memória recuperada: "+verified.memory.observations()+" avaliações e "+verified.memory.selected()+" seleções. Toque em Iniciar robô multiativo.");
            results.setText("Cópia original preservada. A próxima sessão criará a memória contextual.");start.setEnabled(true);
        }catch(Exception e){recordStartup("GRAVAR_RECUPERACAO",e);status.setText("Recuperação não confirmada. Não limpe dados; exporte o diagnóstico.");if(storageBlocked)start.setEnabled(false);}
    }
    void exportStartup(){
        if(running){status.setText("Encerre a sessão antes de exportar o diagnóstico.");return;}
        if(startupDiagnostic.isEmpty()){status.setText("Nenhuma tentativa de inicialização registrada.");return;}
        shareReport(startupDiagnostic,"Diagnóstico de inicialização");
    }
    void exportLegacy(){
        if(running)return;
        String old=getSharedPreferences("dt_prospective_v1",MODE_PRIVATE).getString("legacy_0_11_1","");
        if(old.isEmpty()){status.setText("Nenhum relatório legado preservado ainda.");return;}
        shareReport(old,"Relatório anterior 0.11.1");
    }
    void shareReport(String content,String title){
        try{android.net.Uri u=ReportProvider.create(this,content);Intent i=new Intent(Intent.ACTION_SEND).setType("application/json").putExtra(Intent.EXTRA_STREAM,u).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);i.setClipData(ClipData.newRawUri("DT_ROBO_PROSPECTIVO.json",u));startActivity(Intent.createChooser(i,title));}
        catch(Exception e){status.setText("Falha ao compartilhar relatório.");}
    }
    void export(){
        if(running||report.isEmpty())return;
        shareReport(report,"Relatório prospectivo");
    }
}
