package br.dt.iqdemo;
import android.app.*;
import android.content.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.util.*;
import org.json.*;

public final class FrameStudyActivity extends Activity{
    final Handler h=new Handler(Looper.getMainLooper());
    final int[] minutes={60,120,240};
    Spinner duration;Button start,stop,share;TextView status,results;
    FrameStudy study;Thread worker;boolean running,blocked;int generation,scans,errors,late;
    long begun,deadline,startedWall,next;String sessionId="",reason="",report="";
    final JSONArray attempts=new JSONArray();
    final Runnable ticker=new Runnable(){public void run(){
        if(!running)return;
        long t=SystemClock.elapsedRealtime();
        if(t>=deadline){finishStudy("PRAZO_ENCERRADO");return;}
        if(worker==null&&t>=next)fetch();
        if(running)h.postDelayed(this,1000);
    }};
    TextView text(LinearLayout p,String s,int size){TextView v=new TextView(this);v.setText(s);v.setTextSize(size);v.setPadding(0,8,0,8);p.addView(v);return v;}
    Button button(LinearLayout p,String s,View.OnClickListener click){Button b=new Button(this);b.setText(s);b.setAllCaps(false);b.setMinHeight(48);b.setOnClickListener(click);p.addView(b);return b;}
    SharedPreferences prefs(){return getSharedPreferences("dt_native_frames_v1",MODE_PRIVATE);}
    @Override public void onCreate(Bundle saved){
        super.onCreate(saved);ScrollView scroll=new ScrollView(this);LinearLayout p=new LinearLayout(this);p.setOrientation(1);p.setPadding(24,48,24,30);scroll.addView(p);
        text(p,"DT "+AppVersion.display()+" | Pesquisa multitemporal",24);
        text(p,"M5 / 5 min • M15 / 15 min • M30 / 30 min",20);
        text(p,"56 regras × 6 ativos × 3 gráficos = 1.008 combinações. Candles nativos fechados da Binance Spot; entrada futura teórica em M1 e vencimento exato. Memória própria, sem ordens, sem carteira, sem credenciais. A Pesquisa Contextual M1 continua independente.",15);
        text(p,"Duração da sessão",16);duration=new Spinner(this);
        ArrayAdapter<String> a=new ArrayAdapter<>(this,android.R.layout.simple_spinner_item,new String[]{"60 minutos","120 minutos","4 horas"});a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);duration.setAdapter(a);duration.setSelection(2);p.addView(duration);
        start=button(p,"Iniciar pesquisa multitemporal",v->begin());stop=button(p,"Encerrar sessão",v->finishStudy("ENCERRADO_PELO_USUARIO"));stop.setEnabled(false);
        status=text(p,"Mantenha esta tela aberta. Não execute os dois módulos simultaneamente.",15);results=text(p,"Nenhuma sessão iniciada.",16);
        report=prefs().getString("last","");share=button(p,"Exportar relatório multitemporal",v->export());share.setEnabled(!report.isEmpty());setContentView(scroll);
    }
    void begin(){
        if(running||blocked)return;
        try{
            SharedPreferences p=prefs();String raw=p.getString("memory","");
            if(raw.isEmpty()&&(p.contains("initialized")||!report.isEmpty()))throw new IllegalArgumentException("Memoria temporal ausente");
            if(!raw.isEmpty()&&!p.contains("initialized"))throw new IllegalArgumentException("Marcador temporal ausente");
            FrameStudy.Memory m=raw.isEmpty()?new FrameStudy.Memory():FrameStudy.Memory.decode(CheckpointStorage.unpack(raw));m.abandon();study=new FrameStudy(m);
            while(attempts.length()>0)attempts.remove(attempts.length()-1);
        }catch(Exception e){status.setText("Inicialização temporal bloqueada. Memória não alterada: "+e.getClass().getSimpleName());return;}
        sessionId=UUID.randomUUID().toString();scans=errors=late=0;generation++;running=true;reason="EM_ANDAMENTO";
        begun=SystemClock.elapsedRealtime();startedWall=System.currentTimeMillis();deadline=begun+minutes[duration.getSelectedItemPosition()]*60000L;next=begun;
        start.setEnabled(false);duration.setEnabled(false);stop.setEnabled(true);share.setEnabled(false);getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        if(!save()){finishStudy("FALHA_ARMAZENAMENTO");return;}h.post(ticker);render();
    }
    void fetch(){
        int ticket=generation;long[] last=study.memory.lastEnd.clone();scans++;
        status.setText("Consultando candles públicos fechados...");
        worker=new Thread(()->{
            try{FrameFeed.Result b=FrameFeed.fetch(last);h.post(()->{if(running&&ticket==generation)try{accept(b);}catch(RuntimeException e){finishStudy("FALHA_INTERNA");}});}
            catch(Exception e){h.post(()->{if(!running||ticket!=generation)return;worker=null;errors++;
                if(e instanceof RecentM1Public.HttpStatusException&&((RecentM1Public.HttpStatusException)e).stopAutomatic()){finishStudy("BLOQUEIO_FONTE");return;}
                next=SystemClock.elapsedRealtime()+30000;status.setText("Consulta inválida; aguardando nova janela.");if(!save())finishStudy("FALHA_ARMAZENAMENTO");});}
        });worker.start();
    }
    void accept(FrameFeed.Result data){
        worker=null;long mono=SystemClock.elapsedRealtime(),now=System.currentTimeMillis();
        if(mono>=deadline){finishStudy("PRAZO_ENCERRADO");return;}
        if(Math.abs((now-startedWall)-(mono-begun))>2000){finishStudy("RELOGIO_ALTERADO");return;}
        ProspectiveScan.Batch b=data.minute;
        study.settle(b,now);List<FrameStudy.Trial> fresh=new ArrayList<>();
        if(now>=b.serverEnd-5000&&now<=b.serverEnd+10000)for(int f=0;f<FrameStudy.F;f++)if(data.attempted[f]){
            FrameStudy.Trial t=study.plan(f,b.end,now,startedWall+deadline-begun,data.samples[f]);
            if(t!=null)fresh.add(t);else late++;
            try{attempts.put(new JSONObject().put("grafico",FrameStudy.FRAMES[f]).put("fim_sinais_ms",b.end).put("fonte_inicio_ms",b.serverStart).put("fonte_fim_ms",b.serverEnd).put("status",new JSONArray(Arrays.asList(data.status[f]))).put("registrado",t!=null));}catch(JSONException e){throw new IllegalStateException(e);}
        }
        if(!save()){finishStudy("FALHA_ARMAZENAMENTO");return;}
        for(FrameStudy.Trial t:fresh)if(!study.confirm(t,System.currentTimeMillis()))late++;
        if(!fresh.isEmpty()){
            if(!save()){finishStudy("FALHA_ARMAZENAMENTO");return;}
            boolean cancelled=false;
            for(FrameStudy.Trial t:fresh)if(t.persistedAt>0&&System.currentTimeMillis()+5000>=t.target){study.cancel(t,System.currentTimeMillis());late++;cancelled=true;}
            if(cancelled&&!save()){finishStudy("FALHA_ARMAZENAMENTO");return;}
        }
        // Check the next closed minute; do not fetch the same boundary repeatedly.
        long until=b.end+FrameStudy.M+5000-System.currentTimeMillis();
        next=SystemClock.elapsedRealtime()+Math.max(3000,until);status.setText("Pesquisa em andamento. Sinais em sombra; sem operações.");render();
    }
    void render(){
        if(study==null)return;StringBuilder s=new StringBuilder();
        for(int f=0;f<FrameStudy.F;f++){
            FrameStudy.Memory m=study.memory;s.append("M").append(FrameStudy.FRAMES[f]).append(" / ").append(FrameStudy.FRAMES[f]).append(" min | ").append(m.resolved[f]-study.beforeResolved[f]).append(" avaliados na sessão | ").append(m.pending(f)).append(" pendentes | ").append(m.resolved[f]).append(" acumulados\n");
        }
        s.append("Consultas: ").append(scans).append(" | erros: ").append(errors).append(" | janelas não registradas: ").append(late);results.setText(s.toString());
    }
    static Object bar(CandleCsv.Candle b)throws JSONException{return b==null?JSONObject.NULL:new JSONArray().put(b.time.toEpochMilli()).put(b.o.toPlainString()).put(b.h.toPlainString()).put(b.l.toPlainString()).put(b.c.toPlainString());}
    boolean save(){
        if(blocked)return false;
        try{
            FrameStudy.Memory m=study.memory;JSONArray models=new JSONArray(),rounds=new JSONArray(),frames=new JSONArray(),rules=new JSONArray(),assets=new JSONArray(),regimes=new JSONArray();
            for(int k=0;k<FrameStudy.K;k++)rules.put(ContextResearch.name(k));for(String a:ProspectiveScan.SYMBOLS)assets.put(a);for(String r:MarketContext.NAMES)regimes.put(r);regimes.put("DESCONHECIDO");
            for(int f=0;f<FrameStudy.F;f++)frames.put(new JSONObject().put("grafico_minutos",FrameStudy.FRAMES[f]).put("expiracao_minutos",FrameStudy.FRAMES[f]).put("emitidos",m.issued[f]).put("avaliados",m.resolved[f]).put("sem_dados",m.missing[f]).put("censurados",m.censored[f]).put("pendentes",m.pending(f)).put("avaliados_sessao",m.resolved[f]-study.beforeResolved[f]).put("emitidos_sessao",m.issued[f]-study.beforeIssued[f]));
            for(Map.Entry<Integer,FrameStudy.Entry> x:m.records.entrySet()){
                int k=x.getKey();FrameStudy.Entry e=x.getValue();models.put(new JSONArray().put(FrameStudy.frame(k)).put(FrameStudy.asset(k)).put(FrameStudy.rule(k)).put(FrameStudy.regime(k)).put(e.last).put(e.stats.wins).put(e.stats.losses).put(e.stats.ties));
            }
            for(FrameStudy.Trial t:study.trials){
                JSONArray items=new JSONArray();
                for(int a=0;a<FrameStudy.A;a++)if(t.samples[a]!=null){
                    FrameStudy.Sample sm=t.samples[a];JSONArray ss=new JSONArray();for(int k=0;k<FrameStudy.K;k++)if(sm.signals[k]!=0)ss.put(new JSONArray().put(k).put(sm.signals[k]));
                    items.put(new JSONObject().put("ativo",a).put("contexto",sm.regime).put("sha256_amostra",sm.digest).put("sinais",ss).put("direcao_realizada",t.code[a]).put("avaliado_ms",t.assessed[a]).put("candle_entrada",bar(t.entries[a])).put("candle_saida",bar(t.exits[a])));
                }
                rounds.put(new JSONObject().put("grafico_minutos",FrameStudy.FRAMES[t.frame]).put("fim_sinais_exclusivo_ms",t.end).put("decisao_ms",t.decision).put("entrada_ms",t.target).put("expiracao_ms",t.expiry).put("persistida_ms",t.persistedAt==0?JSONObject.NULL:t.persistedAt).put("mercados",items));
            }
            JSONObject j=new JSONObject().put("app","DT "+AppVersion.name()).put("tipo","PESQUISA_MULTITEMPORAL_LOCAL").put("schema",FrameStudy.VERSION).put("id_sessao",sessionId).put("estado",reason).put("inicio_utc_ms",startedWall).put("duracao_configurada_ms",deadline-begun).put("atualizado_utc_ms",System.currentTimeMillis()).put("fonte",RecentM1.BASE).put("ordens_corretora",0).put("conta_conectada",false).put("execucao_real",false).put("payout_hipotetico_pct",80).put("risco_centavos",2500).put("consultas",scans).put("erros_consulta",errors).put("janelas_nao_registradas",late)
                .put("nota","Indicadores calculados sobre 600 candles nativos fechados de cada gráfico. Decisão somente na janela após fechamento do quadro; entrada futura 1 minuto após esse fechamento; saída no close M1 exato da expiração de 5/15/30 minutos. Sem aproximar dados, sem recuperar sinais no passado, sem carteira, sem misturar M1. Pendências censuradas ao encerrar/reiniciar. Amostras correlacionadas e parâmetros experimentais. As sessões dos módulos separados podem ocorrer em regimes diferentes.")
                .put("ativos",assets).put("regras",rules).put("contextos",regimes).put("quadros",frames).put("colunas_memoria",new JSONArray(Arrays.asList("indice_grafico","indice_ativo","indice_regra","indice_contexto","ultimo_alvo_ms","v","d","e"))).put("memoria",models).put("colunas_sinais",new JSONArray(Arrays.asList("indice_regra","direcao"))).put("colunas_candles",new JSONArray(Arrays.asList("abertura_ms","open","high","low","close"))).put("legenda_direcao","-1 queda,0 igual,1 alta: multiplicar pelo sinal; 2 sem dados,3 pendente,4 censurado,5 sem sinal").put("tentativas",attempts).put("rodadas",rounds);
            String nextReport=j.toString(2);
            if(!prefs().edit().putString("memory",CheckpointStorage.pack(m.encode())).putBoolean("initialized",true).putString("last",nextReport).commit()){blocked=true;return false;}
            report=nextReport;return true;
        }catch(Exception e){blocked=true;return false;}
    }
    void finishStudy(String why){
        if(!running)return;running=false;generation++;h.removeCallbacks(ticker);if(worker!=null){worker.interrupt();worker=null;}
        reason=why;study.stop(System.currentTimeMillis());boolean ok=!blocked&&save();getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        start.setEnabled(!blocked);duration.setEnabled(true);stop.setEnabled(false);share.setEnabled(!report.isEmpty());status.setText(why+(ok?" | relatório disponível.":" | falha de gravação; relatório anterior confirmado preservado."));render();
    }
    @Override protected void onPause(){if(running)finishStudy("SAIU_DA_TELA");super.onPause();}
    @Override protected void onDestroy(){if(running)finishStudy("TELA_ENCERRADA");super.onDestroy();}
    void export(){if(running||report.isEmpty())return;try{android.net.Uri u=ReportProvider.create(this,report);Intent i=new Intent(Intent.ACTION_SEND).setType("application/json").putExtra(Intent.EXTRA_STREAM,u).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);i.setClipData(ClipData.newRawUri("DT_IQ_DIAGNOSTICO.json",u));startActivity(Intent.createChooser(i,"Relatório multitemporal"));}catch(Exception e){status.setText("Falha ao compartilhar relatório.");}}
}
