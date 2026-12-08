package br.dt.iqdemo;

import android.app.*;
import android.content.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.time.Instant;
import java.util.*;
import org.json.*;

// Foreground-only, read-only public market feed and local paper ledgers.
// No broker access, order endpoint, financial control or external gesture.
public final class FocusedM1Activity extends Activity {
    private static final String PREF="dt_focused_m1_v1";
    private static final int[] MINUTES={15,30,60};
    private static final long POLL=15000L;
    private static final int ETH=1;
    private final Handler h=new Handler(Looper.getMainLooper());
    private Spinner duration;
    private Button start,stop,share;
    private TextView status,results;
    private FocusedM1 engine;
    private Thread worker;
    private boolean running;
    private static boolean storageBlocked;
    private int generation,errors,consecutiveErrors,queries;
    private long begun,deadline,startedWall,next;
    private String id="",reason="",report="";
    private int[][] baseline;
    private final Runnable ticker=new Runnable(){@Override public void run(){
        if(!running)return;
        try{
            long mono=SystemClock.elapsedRealtime(),wall=System.currentTimeMillis();
            if(mono>=deadline){finishSession("PRAZO_ENCERRADO");return;}
            if(!clockOk(mono,wall)){finishSession("RELOGIO_ALTERADO");return;}
            if(engine.pending!=null&&wall>engine.pending.target+3*FocusedM1.MINUTE){
                engine.discard("CANDLE_ALVO_INDISPONIVEL");finishSession("RESULTADO_INCONCLUSIVO");return;
            }
            if(worker==null&&mono>=next&&(engine.pending==null||wall>=engine.pending.target+FocusedM1.MINUTE+FocusedM1.CLOSE_LAG))fetch();
            if(running)h.postDelayed(this,1000);
        }catch(RuntimeException e){finishSession("FALHA_INTERNA");}
    }};
    private TextView text(LinearLayout p,String value,int size){
        TextView t=new TextView(this);t.setText(value);t.setTextSize(size);t.setPadding(0,8,0,8);p.addView(t);return t;
    }
    private Button button(LinearLayout p,String title,View.OnClickListener click){
        Button b=new Button(this);b.setText(title);b.setAllCaps(false);b.setMinHeight(48);b.setOnClickListener(click);p.addView(b);return b;
    }
    private SharedPreferences prefs(){return getSharedPreferences(PREF,MODE_PRIVATE);}
    @Override public void onCreate(Bundle b){
        super.onCreate(b);State.stopIfActive("Laboratorio M1 local");
        ScrollView sc=new ScrollView(this);LinearLayout p=new LinearLayout(this);p.setOrientation(1);
        p.setPadding(24,48,24,30);sc.addView(p);
        text(p,"DT "+AppVersion.display()+" | Simulação M1 ETH",24);
        text(p,"Carteiras fictícias • ETH/USDT Binance Spot público • somente candles fechados de 1 minuto. Não é a cotação, o payout, o saldo ou a execução da IQ Option. Nenhuma ordem externa.",16);
        text(p,"Oito regras originais, carteira de confluência e carteira adaptativa experimental. As carteiras são independentes; não some os saldos. Decisões antes da vela-alvo; resultado após seu fechamento. Memória prospectiva local separada dos módulos antigos.",15);
        text(p,"Cada carteira começa com US$ 10.000 fictícios por sessão. Hipótese: risco máximo US$ 25 incluindo US$ 0,25 de custo; payout de 80% sobre US$ 24,75; vitória +US$ 19,55, derrota -US$ 25, empate -US$ 0,25. Limite de perda/drawdown US$ 200. Sem Gale. Não garante lucro.",15);
        text(p,"A adaptativa se abstém até haver ao menos 30 resultados direcionais da regra, saldo teórico positivo e filtro conservador superior ao ponto de equilíbrio. A confluência é apenas uma referência experimental.",14);
        text(p,"Duração (mantenha esta tela aberta)",16);
        duration=new Spinner(this);ArrayAdapter<String> a=new ArrayAdapter<>(this,android.R.layout.simple_spinner_item,new String[]{"15 minutos","30 minutos","60 minutos"});a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);duration.setAdapter(a);duration.setSelection(1);p.addView(duration);
        start=button(p,"Iniciar simulação M1 local",v->confirm());
        stop=button(p,"Encerrar sessão",v->finishSession("ENCERRADO_PELO_USUARIO"));stop.setEnabled(false);
        status=text(p,"Pronto. A fonte será consultada somente após sua autorização.",15);
        results=text(p,"Nenhuma sessão nesta execução.",15);
        share=button(p,"Exportar último relatório JSON",v->export());
        report=prefs().getString("last","");
        share.setEnabled(!report.isEmpty());
        if(storageBlocked){start.setEnabled(false);status.setText("Gravação incerta. Reinicie o processo do DT antes de outra sessão.");}
        if(!report.isEmpty())try{
            JSONObject j=new JSONObject(report);
            if(!FocusedM1.VERSION.equals(j.getString("schema")))throw new JSONException("Schema");
            results.setText("Sessão anterior: "+j.optString("estado")+" | "+j.optJSONArray("decisoes").length()+" decisões registradas. Exporte antes de iniciar outra sessão. Uma pendência anterior nunca será liquidada retroativamente.");
        }catch(Exception e){start.setEnabled(false);status.setText("Relatório incompatível; preservado. Simulação bloqueada.");}
        setContentView(sc);
    }
    private void confirm(){
        if(running||storageBlocked)return;
        final int m=MINUTES[duration.getSelectedItemPosition()];
        new AlertDialog.Builder(this).setTitle("Simulação local autorizada")
            .setMessage("Consultar dados públicos ETH/USDT por "+m+" minutos? As compras e vendas serão somente hipóteses direcionais na carteira virtual do DT. Não conecta nem altera a IQ Option. Cada carteira reinicia com US$ 10.000 fictícios; a evidência prospectiva acumulada é preservada. O último relatório será substituído. Sair da tela encerra a sessão e invalida pendências.")
            .setNegativeButton("Cancelar",null).setPositiveButton("Iniciar",(d,w)->begin(m)).show();
    }
    private void begin(int minutes){
        if(running||storageBlocked)return;
        try{
            baseline=new int[FocusedM1.RULES][3];long cursor=0;
            String raw=prefs().getString("last","");
            if(raw.isEmpty()&&prefs().getBoolean("initialized",false))throw new JSONException("Memoria ausente");
            if(!raw.isEmpty()){
                JSONObject old=new JSONObject(raw);
                if(!prefs().getBoolean("initialized",false)||!FocusedM1.VERSION.equals(old.getString("schema"))||!FocusedM1.SYMBOL.equals(old.getString("ativo")))throw new JSONException("Memoria incompativel");
                JSONArray evidence=old.getJSONArray("evidencia_acumulada");
                if(evidence.length()!=FocusedM1.RULES)throw new JSONException("Memoria invalida");
                for(int i=0;i<FocusedM1.RULES;i++){
                    JSONObject e=evidence.getJSONObject(i);
                    if(!ShortDemo.NAMES[i].equals(e.getString("regra")))throw new JSONException("Regra divergente");
                    baseline[i][0]=e.getInt("v");baseline[i][1]=e.getInt("d");baseline[i][2]=e.getInt("e");
                }
                cursor=old.getLong("ultimo_alvo_registrado_ms");
                if(cursor>System.currentTimeMillis()+FocusedM1.MINUTE)throw new JSONException("Cursor futuro");
            }
            engine=new FocusedM1(baseline,cursor);
            if(!FocusedM1.SYMBOL.equals(ProspectiveScan.SYMBOLS[ETH])||ShortDemo.NAMES.length!=FocusedM1.RULES)throw new IllegalStateException("Perfil fonte");
        }catch(Exception e){status.setText("Memória local inválida; não foi reiniciada. Exporte o relatório anterior.");return;}
        begun=SystemClock.elapsedRealtime();startedWall=System.currentTimeMillis();deadline=begun+minutes*FocusedM1.MINUTE;
        next=begun;queries=errors=consecutiveErrors=0;id=UUID.randomUUID().toString();reason="EM_ANDAMENTO";
        generation++;running=true;start.setEnabled(false);stop.setEnabled(true);duration.setEnabled(false);share.setEnabled(false);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        if(!save()){finishSession("FALHA_ARMAZENAMENTO");return;}
        render();h.post(ticker);
    }
    private boolean clockOk(long mono,long wall){return Math.abs((wall-startedWall)-(mono-begun))<=2000;}
    private boolean valid(int ticket){return running&&ticket==generation;}
    private void fetch(){
        final int ticket=generation;queries++;next=SystemClock.elapsedRealtime()+POLL;
        status.setText("Consultando candles públicos ETH/USDT...");
        worker=new Thread(()->{
            try{
                long ss=ProspectiveFeed.clock(),end=(ss-FocusedM1.CLOSE_LAG)/FocusedM1.MINUTE*FocusedM1.MINUTE;
                ProspectiveFeed.Item item=ProspectiveFeed.market(ETH,end,false);
                long sf=ProspectiveFeed.clock();
                h.post(()->{if(valid(ticket))try{accept(item,ss,sf,end);}catch(RuntimeException e){finishSession("FALHA_PROCESSAMENTO");}});
            }catch(RecentM1Public.HttpStatusException e){
                h.post(()->{if(valid(ticket)){worker=null;errors++;finishSession("FONTE_HTTP_"+e.status);}});
            }catch(Exception e){h.post(()->{if(valid(ticket))unavailable("FONTE_INDISPONIVEL");});}
        },"DT-Focused-M1");worker.start();
    }
    private void unavailable(String why){
        worker=null;errors++;consecutiveErrors++;next=SystemClock.elapsedRealtime()+30000L;
        status.setText(why+" | nenhuma nova decisão.");
        if(consecutiveErrors>=3){finishSession("FONTE_INDISPONIVEL_REPETIDA");return;}
        if(!save())finishSession("FALHA_ARMAZENAMENTO");
    }
    private void accept(ProspectiveFeed.Item item,long ss,long sf,long end){
        worker=null;long mono=SystemClock.elapsedRealtime(),now=System.currentTimeMillis();
        if(mono>=deadline){finishSession("PRAZO_ENCERRADO");return;}
        if(!clockOk(mono,now)){finishSession("RELOGIO_ALTERADO");return;}
        ProspectiveScan.Market m=item.market;
        if(m==null||m.asset!=ETH||m.end!=end||sf<ss||sf-ss>30000||Math.abs(now-sf)>5000){
            unavailable("LOTE_NAO_VALIDADO");return;
        }
        consecutiveErrors=0;
        FocusedM1.Round p=engine.pending;
        if(p!=null&&end>=p.target+FocusedM1.MINUTE){
            CandleCsv.Candle row=m.at(p.target);
            if(row==null){engine.discard("CANDLE_ALVO_AUSENTE_OU_SEM_NEGOCIOS");finishSession("RESULTADO_INCONCLUSIVO");return;}
            if(!engine.settle(row.time.toEpochMilli(),Integer.signum(row.c.compareTo(row.o)),row.o.toPlainString(),row.c.toPlainString(),now,sf)){
                engine.discard("RESULTADO_NAO_VALIDADO");finishSession("RESULTADO_INCONCLUSIVO");return;
            }
            if(!save()){finishSession("FALHA_ARMAZENAMENTO");return;}
        }
        if(engine.pending==null&&"DISPONIVEL".equals(item.status)){
            boolean recent=true;
            for(int i=m.traded.length-ShortDemo.WARMUP;i<m.traded.length;i++)if(!m.traded[i])recent=false;
            if(recent){
                int[] signals=ShortDemo.signals(m.rows,m.rows.size());
                FocusedM1.Round q=engine.plan(end,ss,sf,System.currentTimeMillis(),startedWall+(deadline-begun),m.digest,signals);
                if(q!=null){
                    // Checkpoint the decision and cursor before accepting it.
                    if(!save()){engine.discard("DECISAO_NAO_PERSISTIDA");finishSession("FALHA_ARMAZENAMENTO");return;}
                    if(!engine.confirm(q,System.currentTimeMillis()))engine.discard("DECISAO_FORA_DO_PRAZO");
                    if(!save()){engine.discard("DECISAO_NAO_PERSISTIDA");finishSession("FALHA_ARMAZENAMENTO");return;}
                    if(engine.pending==q&&System.currentTimeMillis()+5000>=q.target){
                        engine.discard("GRAVACAO_FORA_DO_PRAZO");
                        if(!save()){finishSession("FALHA_ARMAZENAMENTO");return;}
                    }
                }
            }
        }
        next=SystemClock.elapsedRealtime()+POLL;
        if(!save()){finishSession("FALHA_ARMAZENAMENTO");return;}
        render();
    }
    private static String name(int i){return i<FocusedM1.RULES?ShortDemo.NAMES[i]:i==FocusedM1.CONSENSUS?"CONFLUENCIA":"ADAPTATIVA";}
    private static String money(long cents){return String.format(new Locale("pt","BR"),"US$ %,.2f",cents/100.0);}
    private void render(){
        if(engine==null)return;
        StringBuilder b=new StringBuilder();
        int[] order={8,9,0,1,2,3,4,5,6,7};
        for(int i:order){
            FocusedM1.Book k=engine.books[i];FocusedM1.Stats s=k.results;
            b.append(name(i)).append(" | ").append(money(k.balance)).append(" | resultado ").append(money(k.balance-FocusedM1.INITIAL))
                .append("\n").append(s.n()).append(" entradas | V/D/E ").append(s.wins).append('/').append(s.losses).append('/').append(s.ties)
                .append(" | DD ").append(money(k.drawdown)).append(k.allows()?"":" | LIMITE").append("\n");
            if(i<FocusedM1.RULES)b.append("Evidência acumulada: ").append(engine.evidence[i].decisive()).append(" resultados direcionais\n");
            b.append('\n');
        }
        results.setText(b.toString());
        if(running){
            FocusedM1.Round p=engine.pending;
            status.setText(p==null?"Aguardando janela válida.":"Decisão local registrada para "+Instant.ofEpochMilli(p.target)+" UTC. Aguardando fechamento.");
        }else status.setText(reason+" | relatório local disponível.");
    }
    private boolean save(){
        if(storageBlocked)return false;
        try{
            JSONArray evidence=new JSONArray(),books=new JSONArray(),decisions=new JSONArray();
            for(int i=0;i<FocusedM1.RULES;i++){
                FocusedM1.Stats s=engine.evidence[i];
                evidence.put(new JSONObject().put("regra",name(i)).put("v",s.wins).put("d",s.losses).put("e",s.ties)
                    .put("v_antes",baseline[i][0]).put("d_antes",baseline[i][1]).put("e_antes",baseline[i][2])
                    .put("saldo_hipotetico_acumulado_centavos",s.net()).put("limite_inferior_descritivo",s.lower()).put("elegivel",s.eligible()));
            }
            for(int i=0;i<FocusedM1.MODELS;i++){
                FocusedM1.Book k=engine.books[i];FocusedM1.Stats s=k.results;
                books.put(new JSONObject().put("modelo",name(i)).put("saldo_centavos",k.balance).put("resultado_centavos",k.balance-FocusedM1.INITIAL)
                    .put("v",s.wins).put("d",s.losses).put("e",s.ties).put("drawdown_centavos",k.drawdown).put("sem_sinal",k.abstain)
                    .put("bloqueios_risco",k.blocked).put("limite_atingido",!k.allows()));
            }
            for(FocusedM1.Round r:engine.rounds){
                JSONArray signals=new JSONArray();
                for(int i=0;i<FocusedM1.MODELS;i++)signals.put(new JSONObject().put("modelo",name(i)).put("direcao",r.directions[i])
                    .put("entrada_virtual_planejada",r.entries[i]).put("liquidada",r.actual!=2&&r.entries[i]));
                decisions.put(new JSONObject().put("fim_sinais_ms",r.signalEnd).put("alvo_ms",r.target).put("decisao_ms",r.decision)
                    .put("fonte_inicio_ms",r.sourceStart).put("fonte_fim_ms",r.sourceEnd).put("sha256_fonte",r.digest)
                    .put("gravado_ms",r.persistedAt).put("liquidado_ms",r.resolvedAt).put("estado",r.state)
                    .put("regra_adaptativa",r.picked<0?"":name(r.picked)).put("sinais",signals)
                    .put("abertura_teorica",r.open).put("fechamento_teorico",r.close).put("direcao_observada",r.actual==2?JSONObject.NULL:r.actual));
            }
            JSONObject j=new JSONObject().put("app","DT "+AppVersion.name()).put("schema",FocusedM1.VERSION).put("tipo","SIMULACAO_PROSPECTIVA_LOCAL_M1")
                .put("id_sessao",id).put("estado",reason).put("inicio_utc_ms",startedWall).put("atualizado_utc_ms",System.currentTimeMillis())
                .put("duracao_configurada_ms",deadline-begun).put("ativo",FocusedM1.SYMBOL).put("fonte",RecentM1.BASE)
                .put("periodo_segundos",60).put("horizonte_teorico_segundos",60).put("historico_aquecimento_candles",ProspectiveScan.ROWS)
                .put("ordens_corretora",0).put("conta_corretora_conectada",false).put("saldo_iq_option_verificado",false)
                .put("capital_centavos",FocusedM1.INITIAL).put("risco_maximo_por_entrada_centavos",FocusedM1.RISK)
                .put("custo_hipotetico_centavos",FocusedM1.FEE).put("payout_hipotetico_pct",FocusedM1.PAYOUT)
                .put("vitoria_centavos",FocusedM1.WIN).put("derrota_centavos",FocusedM1.LOSS).put("empate_centavos",FocusedM1.TIE)
                .put("limite_perda_drawdown_centavos",FocusedM1.LIMIT).put("gale",false).put("consultas",queries).put("erros",errors)
                .put("ultimo_alvo_registrado_ms",engine.cursor).put("evidencia_acumulada",evidence).put("carteiras",books).put("decisoes",decisions)
                .put("nota","Dados publicos Binance Spot; nao sao dados IQ Option. Direcao teorica do candle futuro exato; nao e execucao ou negociacao Spot. Modelos independentes, capital reinicia por sessao. Evidencia prospectiva de regras acumulada, sem recuperar sinais no passado. Confluencia exige dois votos sem oposicao; indicadores podem ser correlacionados. Adaptativa seleciona somente com evidencia anterior e filtro descritivo. Custos/payout hipoteticos, sem garantia de lucro. Pendencias nao liquidadas nao contam no saldo.");
            String candidate=j.toString(2);
            if(!prefs().edit().putString("last",candidate).putBoolean("initialized",true).commit())throw new IllegalStateException("Gravacao");
            report=candidate;return true;
        }catch(Exception e){storageBlocked=true;return false;}
    }
    private void finishSession(String why){
        if(!running)return;
        running=false;generation++;h.removeCallbacks(ticker);
        if(worker!=null){worker.interrupt();worker=null;}
        reason=why;
        if(engine!=null)engine.discard("NAO_LIQUIDADO_"+why);
        boolean saved=!storageBlocked&&save();
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        start.setEnabled(!storageBlocked);stop.setEnabled(false);duration.setEnabled(true);share.setEnabled(!report.isEmpty());
        if(saved)render();else status.setText("Gravação incerta. Último relatório confirmado preservado; reinicie o processo.");
    }
    @Override protected void onPause(){if(running)finishSession("SAIU_DA_TELA");super.onPause();}
    @Override protected void onDestroy(){if(running)finishSession("TELA_ENCERRADA");super.onDestroy();}
    private void export(){
        if(running||report.isEmpty())return;
        try{
            android.net.Uri u=ReportProvider.create(this,report);
            Intent i=new Intent(Intent.ACTION_SEND).setType("application/json").putExtra(Intent.EXTRA_STREAM,u).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            i.setClipData(ClipData.newRawUri("DT_M1_SIMULACAO_LOCAL.json",u));startActivity(Intent.createChooser(i,"Exportar simulação M1"));
        }catch(Exception e){status.setText("Não foi possível exportar o relatório.");}
    }
}
