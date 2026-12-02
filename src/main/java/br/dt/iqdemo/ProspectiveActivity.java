package br.dt.iqdemo;
import android.app.*;
import android.content.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.time.Instant;
import java.util.*;
import org.json.*;

public final class ProspectiveActivity extends Activity {
    final Handler h=new Handler(Looper.getMainLooper());
    final int[] minutes={15,30,60,240};
    Spinner duration;Button start,stop,share;TextView status,results;
    ProspectiveScan engine;
    Thread worker;int generation,scans,errors,late;
    long begun,deadline,startedWall,next;
    boolean running;
    long priorEvidence,priorSelections;
    String sessionId="",reason="",report="",legacyToPreserve="";
    String[] availability=new String[ProspectiveScan.N];
    final Runnable ticker=new Runnable(){public void run(){
        if(!running)return;
        long now=SystemClock.elapsedRealtime();
        if(now>=deadline){finishSession("PRAZO_ENCERRADO");return;}
        render();
        if(worker==null&&now>=next){
            if(engine.pending==null||System.currentTimeMillis()>=engine.pending.target+ProspectiveScan.MINUTE+3000)fetch();
        }
        if(running)h.postDelayed(this,1000);
    }};
    TextView text(LinearLayout p,String s,int size){TextView v=new TextView(this);v.setText(s);v.setTextSize(size);v.setPadding(0,8,0,8);p.addView(v);return v;}
    Button button(LinearLayout p,String s,View.OnClickListener click){Button b=new Button(this);b.setText(s);b.setAllCaps(false);b.setMinHeight(48);b.setOnClickListener(click);p.addView(b);return b;}
    @Override public void onCreate(Bundle saved){
        super.onCreate(saved);
        ScrollView sc=new ScrollView(this);LinearLayout p=new LinearLayout(this);p.setOrientation(1);p.setPadding(24,48,24,30);sc.addView(p);
        text(p,"DT "+AppVersion.display()+" | Robô prospectivo",24);
        text(p,"6 ativos • 8 regras originais + 28 combinações experimentais",18);
        text(p,"Dados públicos Binance Spot. Simulação direcional local de 1 minuto, com abertura e fechamento teóricos do candle FUTURO. Não envia ordens, não é execução Spot nem IQ Option. Sem credenciais.",15);
        text(p,"Capital virtual US$ 10.000 • risco fixo US$ 25 • perda/drawdown máximo US$ 200 • payout hipotético 80%, sem taxa adicional, empate devolvido integralmente. Sem Gale. A seleção pode ficar sem operar.",14);
        text(p,"Duração da sessão",16);
        duration=new Spinner(this);ArrayAdapter<String> a=new ArrayAdapter<>(this,android.R.layout.simple_spinner_item,new String[]{"15 minutos","30 minutos","60 minutos","4 horas"});a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);duration.setAdapter(a);p.addView(duration);
        start=button(p,"Iniciar robô multiativo",v->confirm());
        stop=button(p,"Encerrar sessão",v->finishSession("ENCERRADO_PELO_USUARIO"));stop.setEnabled(false);
        status=text(p,"Pronto. Mantenha o DT aberto durante a sessão.",15);
        results=text(p,"Nenhuma sessão iniciada nesta tela.",16);
        share=button(p,"Exportar relatório do robô",v->export());
        report=getSharedPreferences("dt_prospective_v1",MODE_PRIVATE).getString("last","");
        share.setEnabled(!report.isEmpty());
        if(!report.isEmpty()){
            try{JSONObject prev=new JSONObject(report);results.setText("Último relatório: "+prev.optString("estado")+" | "+prev.optInt("operacoes_liquidadas")+" operações liquidadas | saldo "+money(prev.optInt("saldo_centavos",ProspectiveScan.INITIAL))+". Pendências de sessão interrompida não são liquidadas.");}catch(JSONException ignored){}
        }
        button(p,"Exportar relatório anterior 0.11.1 preservado",v->exportLegacy());
        setContentView(sc);
    }
    void confirm(){
        if(running)return;
        int m=minutes[duration.getSelectedItemPosition()];
        new AlertDialog.Builder(this).setTitle("Iniciar sessão prospectiva").setMessage("Monitorar BTC, ETH, SOL, BNB, XRP e ADA/USDT por "+m+" minutos? O DT consultará somente a fonte pública HTTPS. Registra decisões antes da vela alvo e avalia após o fechamento. A carteira é fictícia. A memória persistente é mantida. A carteira virtual reinicia por sessão; o último relatório detalhado é substituído. Exporte-o antes se necessário. Sair da tela encerra a sessão.")
            .setNegativeButton("Cancelar",null).setPositiveButton("Iniciar",(d,w)->begin(m)).show();
    }
    void begin(int m){
        if(running)return;
        try{
            SharedPreferences prefs=getSharedPreferences("dt_prospective_v1",MODE_PRIVATE);
            String raw=prefs.getString("learning_v1","");
            LearningMemory memory=raw.isEmpty()?new LearningMemory():LearningMemory.decode(raw);
            if(raw.isEmpty()&&prefs.contains("learning_initialized"))throw new IllegalStateException("Memoria ausente");
            if(raw.isEmpty()){
                String old=prefs.getString("last","");
                if(!old.isEmpty()){memory=ProspectiveMigration.read(old);legacyToPreserve=old;}
            }
            priorEvidence=memory.observations();priorSelections=memory.selected();memory.sessions++;
            engine=new ProspectiveScan(memory);
        }catch(Exception e){status.setText("Memória anterior inválida ou incompatível. Sessão bloqueada para não apagar o aprendizado. Exporte o último relatório.");return;}
        sessionId=UUID.randomUUID().toString();scans=errors=late=0;Arrays.fill(availability,"AGUARDANDO");
        generation++;running=true;reason="EM_ANDAMENTO";begun=SystemClock.elapsedRealtime();startedWall=System.currentTimeMillis();deadline=begun+m*60000L;next=begun;
        start.setEnabled(false);duration.setEnabled(false);stop.setEnabled(true);share.setEnabled(false);getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        if(!save()){finishSession("FALHA_ARMAZENAMENTO");return;}
        h.post(ticker);
    }
    void fetch(){
        int ticket=generation;boolean[] train=engine.needsHistory();scans++;next=SystemClock.elapsedRealtime()+30000;
        status.setText("Consultando mercados públicos e validando candles...");
        worker=new Thread(()->{
            try{
                ProspectiveScan.Batch b=ProspectiveFeed.fetch(train);
                h.post(()->accept(ticket,b));
            }catch(RecentM1Public.HttpStatusException e){
                h.post(()->{if(valid(ticket)){worker=null;errors++;finishSession("FONTE_HTTP_"+e.status);}});
            }catch(Exception e){h.post(()->{if(valid(ticket)){worker=null;errors++;status.setText("Lote indisponível; nenhuma decisão criada.");next=SystemClock.elapsedRealtime()+30000;if(!save())finishSession("FALHA_ARMAZENAMENTO");}});}
        },"DT-Prospective");worker.start();
    }
    boolean valid(int ticket){return running&&generation==ticket;}
    void accept(int ticket,ProspectiveScan.Batch b){
        if(!valid(ticket))return;
        worker=null;long mono=SystemClock.elapsedRealtime(),now=System.currentTimeMillis();
        if(mono>=deadline){finishSession("PRAZO_ENCERRADO");return;}
        if(Math.abs((now-startedWall)-(mono-begun))>2000){finishSession("RELOGIO_ALTERADO");return;}
        availability=b.status.clone();
        if(engine.settle(b,now)){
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
                    }else if(!save()){
                        engine.invalidate("DECISAO_NAO_PERSISTIDA");finishSession("FALHA_ARMAZENAMENTO");return;
                    }else if(System.currentTimeMillis()+5000>=q.target){
                        late++;engine.invalidate("DECISAO_FORA_DO_PRAZO");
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
        reason=why;engine.stop("NAO_LIQUIDADO_"+why);
        boolean saved=save();
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);start.setEnabled(true);duration.setEnabled(true);stop.setEnabled(false);share.setEnabled(!report.isEmpty());
        status.setText(why+(saved?" | relatório disponível.":" | falha de gravação; último registro persistido preservado, relatório em memória se disponível."));render();
    }
    @Override protected void onPause(){if(running)finishSession("SAIU_DA_TELA");super.onPause();}
    @Override protected void onDestroy(){if(running)finishSession("TELA_ENCERRADA");super.onDestroy();}
    static String money(int cents){return String.format(new Locale("pt","BR"),"US$ %,.2f",cents/100.0);}
    void render(){
        if(engine==null)return;
        StringBuilder s=new StringBuilder("Saldo virtual: ").append(money(engine.balance)).append("\nResultado: ").append(money(engine.balance-ProspectiveScan.INITIAL))
          .append(" | drawdown: ").append(money(engine.drawdown)).append("\nOperações liquidadas: ").append(engine.pickedStats.n())
          .append(" | V/D/E: ").append(engine.pickedStats.wins).append('/').append(engine.pickedStats.losses).append('/').append(engine.pickedStats.ties)
          .append("\nRodadas registradas: ").append(engine.rounds.size()).append(" | consultas: ").append(scans);
        if(running)s.append(" | restante: ").append(Math.max(0,(deadline-SystemClock.elapsedRealtime())/1000)).append(" s");
        if(engine.pending!=null){ProspectiveScan.Round r=engine.pending;s.append("\nVela alvo: ").append(Instant.ofEpochMilli(r.target)).append("\n").append(r.picked==null?"Sem operação na carteira; avaliação paralela":ProspectiveScan.SYMBOLS[r.picked.asset]+" • "+StrategyLab.NAMES[r.picked.rule]+" • "+(r.picked.direction>0?"ALTA":"BAIXA"));}
        for(int i=0;i<ProspectiveScan.N;i++){
            int n=0;for(ProspectiveScan.Stats t:engine.shadow[i])n+=t.n();
            s.append("\n").append(ProspectiveScan.SYMBOLS[i]).append(" | ").append(availability[i]).append(" | ").append(n).append(" sinais avaliados");
        }
        s.append("\nMemória: ").append(engine.memory.observations()).append(" avaliações acumuladas | ").append(engine.memory.selected()).append(" seleções avaliadas");
        int ready=0;for(int i=0;i<ProspectiveScan.N;i++)for(int k=StrategyLab.BASE;k<ProspectiveScan.K;k++)if(StrategyLab.gate(engine.memory.histories[i][k]).eligible())ready++;
        s.append("\nLaboratório: ").append(ready).append(" / 168 combinações liberadas para simulação.");
        results.setText(s.toString());
    }
    static JSONObject stats(ProspectiveScan.Stats s)throws JSONException{
        return new JSONObject().put("n",s.n()).put("n_decisivos",s.decisive()).put("taxa_acerto_decisiva_pct",s.decisive()==0?JSONObject.NULL:100.0*s.wins/s.decisive()).put("vitorias",s.wins).put("derrotas",s.losses).put("empates",s.ties).put("resultado_teorico_centavos",s.net()).put("score_heuristico",s.score());
    }
    boolean save(){
        try{
            JSONObject j=new JSONObject().put("app","DT "+AppVersion.name()).put("tipo","ROBO_MULTIATIVO_PROSPECTIVO_LOCAL").put("motor",ProspectiveScan.VERSION).put("motor_sinais",ShortDemo.VERSION)
              .put("id_sessao",sessionId).put("estado",reason).put("inicio_utc_ms",startedWall).put("duracao_configurada_ms",deadline-begun).put("atualizado_utc_ms",System.currentTimeMillis())
              .put("fonte",RecentM1.BASE).put("intervalo_segundos",60).put("ordens_corretora",0).put("conta_conectada",false).put("execucao_real",false).put("payout_hipotetico_pct",ShortDemo.PAYOUT_PERCENT)
              .put("capital_inicial_centavos",ProspectiveScan.INITIAL).put("risco_centavos",ProspectiveScan.RISK).put("custo_centavos",0).put("empate_resultado_centavos",0).put("modelo_liquidacao","PAYOUT80_SEM_TAXA_EMPATEREEMBOLSO").put("limite_perda_drawdown_centavos",ProspectiveScan.LIMIT)
              .put("saldo_centavos",engine.balance).put("drawdown_centavos",engine.drawdown).put("operacoes_liquidadas",engine.pickedStats.n()).put("custos_liquidados_centavos",0).put("resultado_carteira",stats(engine.pickedStats))
              .put("selecoes_sem_liquidacao",engine.unresolved).put("consultas",scans).put("erros_consulta",errors).put("decisoes_atrasadas",late)
              .put("nota","Decisões persistidas antes do candle alvo; abertura/fechamento teóricos posteriores, sem fill, spread ou slippage observado. Payout hipotético 80%, sem taxa adicional, empate reembolsado. Histórico inicial congelado por ativo e memória prospectiva separada. Regras originais: mínimo 30 resultados decisivos, resultado positivo e ranking Wilson nominal; após 30 resultados decisivos recentes usa apenas memória recente. Empates não entram na taxa de acerto decisiva. Laboratório: pares de regras concordantes, triagem fixa de 30 resultados decisivos positivos, validação posterior de 50 decisivos com resultado positivo e Wilson nominal superior a 5/9; bloqueio se a validação recente não atender aos critérios. Não são amostras independentes, nem garantia de rentabilidade. Sem Gale. Carteira única, reiniciada por sessão. Não são preços IQ Option nem execução Spot.");
            j.put("aprendizado",new JSONObject().put("schema",LearningMemory.VERSION).put("origem",engine.memory.origin).put("sessoes_iniciadas",engine.memory.sessions).put("avaliacoes_antes_sessao",priorEvidence).put("avaliacoes_acumuladas",engine.memory.observations()).put("selecoes_antes_sessao",priorSelections).put("selecoes_acumuladas",engine.memory.selected()).put("ultimo_alvo_comprometido_ms",engine.memory.lastCommitted).put("ultimo_alvo_resolvido_ms",engine.memory.lastResolved).put("janela_recente_max",LearningMemory.RECENT).put("laboratorio",StrategyLab.VERSION).put("regras_originais",StrategyLab.BASE).put("regras_experimentais",ProspectiveScan.K-StrategyLab.BASE));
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
                rounds.put(new JSONObject().put("decisao_utc_ms",r.decision).put("primeira_persistencia_confirmada_utc_ms",r.persistedAt==0?JSONObject.NULL:r.persistedAt).put("fonte_inicio_ms",r.serverStart).put("fonte_fim_ms",r.serverEnd).put("fim_sinais_exclusivo_ms",r.signalEnd).put("alvo_abertura_utc_ms",r.target).put("alvo_fechamento_utc_ms",r.target+60000).put("estado",r.state).put("motivo",r.reason).put("avaliado_utc_ms",r.resolvedAt).put("resultado_carteira_centavos",r.net).put("saldo_centavos",r.balance).put("mercados",available).put("candidatos",cs).put("candles_alvo",bars));
            }
            j.put("mercados",markets).put("por_estrategia",rules).put("rodadas",rounds);
            String newReport=j.toString(2);report=newReport;
            SharedPreferences.Editor editor=getSharedPreferences("dt_prospective_v1",MODE_PRIVATE).edit().putString("last",newReport).putString("learning_v1",engine.memory.encode()).putBoolean("learning_initialized",true);
            if(!legacyToPreserve.isEmpty())editor.putString("legacy_0_11_1",legacyToPreserve);
            boolean ok=editor.commit();if(ok)legacyToPreserve="";return ok;
        }catch(Exception e){return false;}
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
