package br.dt.iqdemo;

import android.app.*;
import android.content.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.time.Instant;
import java.util.*;
import org.json.*;

public final class RecentM1Activity extends Activity{
    private final Handler h=new Handler(Looper.getMainLooper());
    private Spinner symbol,duration;
    private Button start,cancel,share;
    private TextView status,summary;
    private ProgressBar progress;
    private Thread worker;
    private int generation;
    private String report="";
    private int dp(int n){return (int)(n*getResources().getDisplayMetrics().density+.5f);}
    private TextView text(LinearLayout p,String s,int size){TextView v=new TextView(this);v.setText(s);v.setTextSize(size);v.setPadding(0,dp(7),0,dp(7));p.addView(v);return v;}
    private Spinner spinner(LinearLayout p,String[] items){Spinner v=new Spinner(this);ArrayAdapter<String> a=new ArrayAdapter<>(this,android.R.layout.simple_spinner_item,items);a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);v.setAdapter(a);p.addView(v);return v;}
    private Button button(LinearLayout p,String s,View.OnClickListener listener){Button b=new Button(this);b.setAllCaps(false);b.setText(s);b.setMinHeight(dp(48));b.setOnClickListener(listener);p.addView(b);return b;}
    @Override public void onCreate(Bundle saved){
        super.onCreate(saved);State.stopIfActive("Pesquisa pública M1");stopService(new Intent(this,WindowProjectionService.class));
        ScrollView sc=new ScrollView(this);LinearLayout p=new LinearLayout(this);p.setOrientation(LinearLayout.VERTICAL);p.setPadding(dp(20),dp(48),dp(20),dp(28));sc.addView(p);
        text(p,"DT 0.9.5 • Pesquisa M1 recente",24);
        text(p,"Dados públicos Binance Spot, apenas para simulação direcional local. Nenhuma conta conectada, nenhuma API de ordens, nenhum clique externo. Não representa preços da IQ Option, Forex ou negociação Spot real.",16);
        text(p,"Ativo público (cotação em USDT)",14);symbol=spinner(p,RecentM1.SYMBOLS);
        text(p,"Duração de cada sessão histórica",14);duration=spinner(p,new String[]{"5 minutos","10 minutos","15 minutos"});
        text(p,"600 candles M1 encerrados; 360 de aquecimento, 240 avaliados em blocos consecutivos sem sobreposição. O lote roda de forma acelerada, não ao vivo. Oito regras fixas, G0 e estudos hipotéticos G1/G2. Cada carteira e sessão começa com US$ 10.000 virtuais. Não somar saldos; resultado médio por sessão, somas de resultados e drawdown máximo por sessão. Payout e custo hipotéticos, sem spread ou execução observada. Não há aprendizado automático ou promoção de estratégias.",15);
        start=button(p,"Baixar candles recentes e testar",v->confirm());
        cancel=button(p,"Cancelar pesquisa",v->cancel("Pesquisa cancelada"));cancel.setEnabled(false);
        progress=new ProgressBar(this);p.addView(progress);progress.setVisibility(View.GONE);
        status=text(p,"Pronto. A internet só será utilizada após sua confirmação.",16);
        summary=text(p,"Nenhum resultado nesta tela.",15);
        share=button(p,"Compartilhar relatório JSON completo",v->share());share.setEnabled(false);
        text(p,"Fonte documentada: data-api.binance.vision (GET /time e /klines). Uma janela por pedido; sem retentativas, sem alternância de domínio, sem credenciais. A amostra pode se sobrepor a testes anteriores. Exporte os resultados antes de sair; não há histórico automático neste módulo.",14);
        setContentView(sc);
    }
    private void confirm(){
        if(worker!=null)return;
        final String s=RecentM1.SYMBOLS[symbol.getSelectedItemPosition()];final int m=new int[]{5,10,15}[duration.getSelectedItemPosition()];
        new AlertDialog.Builder(this).setTitle("Consultar dados públicos?")
            .setMessage("O DT fará duas consultas HTTPS ao domínio público data-api.binance.vision: horário da fonte e 600 candles M1 de "+s+". A fonte recebe a conexão de rede e o símbolo, mas não recebe saldo, histórico, credenciais ou dados da IQ Option. As operações serão apenas simulações locais.")
            .setNegativeButton("Cancelar",null).setPositiveButton("Baixar e pesquisar",(d,w)->runStudy(s,m)).show();
    }
    private void setBusy(boolean busy){
        start.setEnabled(!busy);symbol.setEnabled(!busy);duration.setEnabled(!busy);cancel.setEnabled(busy);share.setEnabled(!busy&&!report.isEmpty());progress.setVisibility(busy?View.VISIBLE:View.GONE);
    }
    private void runStudy(String s,int minutes){
        if(worker!=null)return;final int ticket=++generation;report="";summary.setText("Nenhum resultado para esta nova amostra.");setBusy(true);
        status.setText("Obtendo horário e candles encerrados de "+s+"...");
        worker=new Thread(()->{
            try{
                RecentM1.Snapshot data=RecentM1Public.fetch(s);
                h.post(()->{if(generation==ticket&&worker!=null)status.setText("Amostra validada. Simulando blocos M1...");});
                RecentM1.Result r=new RecentM1.Result(data,minutes);
                String json=json(r).toString(2);String display=format(r);
                h.post(()->{if(generation!=ticket||worker==null)return;worker=null;report=json;setBusy(false);summary.setText(display);status.setText("Pesquisa concluída. Operações na corretora: 0.");});
            }catch(Exception e){
                String msg=e instanceof java.io.IOException?e.getMessage():"Formato ou pesquisa incompatível. Nenhum resultado utilizado.";
                h.post(()->{if(generation!=ticket||worker==null)return;worker=null;setBusy(false);status.setText("Pesquisa não concluída: "+(msg==null?"fonte indisponível":msg));});
            }
        },"DT-RecentM1");worker.start();
    }
    private void cancel(String message){
        if(worker==null)return;++generation;Thread t=worker;worker=null;t.interrupt();setBusy(false);status.setText(message);
    }
    @Override protected void onPause(){cancel("Pesquisa interrompida ao sair da tela.");super.onPause();}
    @Override protected void onDestroy(){cancel("Pesquisa interrompida.");h.removeCallbacksAndMessages(null);super.onDestroy();}
    private static String usd(double cents){return String.format(new Locale("pt","BR"),"US$ %,.2f",cents/100.0);}
    private static String format(RecentM1.Result r){
        StringBuilder b=new StringBuilder();
        b.append(r.data.symbol).append(" • ").append(r.windows.size()).append(" sessões de ").append(r.minutes).append(" min\n");
        b.append("Avaliação UTC: ").append(r.data.series.rows.get(RecentM1.WARMUP).time).append(" até ").append(Instant.ofEpochMilli(r.data.end)).append("\n");
        b.append("G0 — resultados somados de sessões reiniciadas, não saldo acumulado\n");
        List<Integer> ids=new ArrayList<>();for(int s=0;s<8;s++)ids.add(s);ids.sort((x,y)->Long.compare(r.totals[y][0].net,r.totals[x][0].net));
        for(int s:ids){
            RecentM1.Total t=r.totals[s][0];
            b.append("\n").append(ShortDemo.NAMES[s]).append(": ").append(usd(t.net)).append(" • ").append(t.n).append(" ops • ").append(t.wins).append("V/").append(t.losses).append("D/").append(t.ties).append("E\n");
            b.append("Média por sessão: ").append(usd((double)t.net/t.windows)).append(" • DD máximo por sessão: ").append(usd(t.maxDrawdown)).append("\n");
            b.append("Metade inicial: ").append(usd(t.firstNet)).append(" • metade final: ").append(usd(t.lastNet)).append("\n");
            for(int g=1;g<=2;g++){RecentM1.Total u=r.totals[s][g];b.append("G").append(g).append(" hipotético: ").append(usd(u.net)).append(" • ").append(u.n).append(" ops • ").append(u.blocked).append(" bloqueios • DD ").append(usd(u.maxDrawdown)).append("\n");}
        }
        b.append("\nAmostra descritiva, não prova de vantagem futura. Gales não melhoram a probabilidade de acerto do sinal.");
        return b.toString();
    }
    private static JSONObject json(RecentM1.Result r)throws JSONException{
        JSONObject j=new JSONObject().put("app","DT 0.9.5 - Pesquisa M1 recente").put("motor",RecentM1.VERSION).put("motor_sinais",ShortDemo.VERSION)
          .put("origem","BINANCE_SPOT_DADOS_PUBLICOS_REPLAY_ENCERRADO").put("ativo",r.data.symbol).put("fonte",RecentM1.url(r.data.symbol,r.data.serverMs))
          .put("horario_fonte_utc",Instant.ofEpochMilli(r.data.serverMs).toString()).put("relatorio_utc",Instant.now().toString())
          .put("inicio_amostra_utc",r.data.series.rows.get(0).time.toString()).put("inicio_avaliacao_utc",r.data.series.rows.get(RecentM1.WARMUP).time.toString()).put("fim_exclusivo_utc",Instant.ofEpochMilli(r.data.end).toString())
          .put("sha256_csv_canonico",r.data.digest).put("csv_canonico",r.data.csv).put("integridade_nota","SHA-256 local dos dados usados, não assinatura da fonte.")
          .put("candles_totais",RecentM1.ROWS).put("candles_aquecimento",RecentM1.WARMUP).put("candles_avaliacao",RecentM1.EVAL).put("duracao_sessao_minutos",r.minutes).put("sessoes",r.windows.size())
          .put("capital_inicial_por_carteira_sessao_usd",10000).put("payout_hipotetico_pct",80).put("risco_base_usd",25).put("custo_base_usd",0.25).put("limite_perda_e_drawdown_por_carteira_sessao_usd",200)
          .put("cliques_android",0).put("ordens_enviadas_corretora",0).put("conta_conectada",false).put("tempo_real_mercado",false).put("amostra_independente_garantida",false).put("aprendizado_online",false)
          .put("nota","Cada janela e estratégia usa capital virtual reiniciado. Somas de resultados não são saldo acumulado. Preço USDT do mercado Spot não é cotação da IQ Option. Modelo direcional de duração fixa, não negociação Spot, Forex, CFD ou Digital. Entrada idealizada na abertura seguinte ao sinal de candle fechado. Payout/custo hipotéticos, não observados. G1/G2 contrafactuais com multiplicador 2, custo proporcional, interrupção antes de perda potencial acima do limite. Sem recuperação automática, sem recomendação de valor. As duas metades são avaliações descritivas, não treino e validação independente.");
        JSONArray aggregates=new JSONArray();
        for(int s=0;s<8;s++){
            JSONObject k=new JSONObject().put("estrategia",ShortDemo.NAMES[s]).put("regra",ShortDemo.RULES[s]);
            JSONArray modes=new JSONArray();
            for(int g=0;g<3;g++){RecentM1.Total t=r.totals[s][g];
                modes.put(new JSONObject().put("modelo","G"+g).put("resultado_somado_usd",t.net/100.0).put("media_resultado_por_sessao_usd",t.net/100.0/t.windows)
                  .put("operacoes",t.n).put("vitorias",t.wins).put("derrotas",t.losses).put("empates",t.ties).put("taxa_acerto_pct",t.n==0?JSONObject.NULL:100.0*t.wins/t.n)
                  .put("sinais",t.signals).put("abstencoes",t.abstain).put("bloqueios_risco",t.blocked).put("custos_hipoteticos_usd",t.costs/100.0).put("drawdown_maximo_por_sessao_usd",t.maxDrawdown/100.0)
                  .put("melhor_sessao_usd",t.bestWindow/100.0).put("pior_sessao_usd",t.worstWindow/100.0).put("sessoes_positivas",t.positiveWindows).put("sessoes_negativas",t.negativeWindows).put("sessoes_neutras",t.zeroWindows)
                  .put("operacoes_metade_inicial",t.firstN).put("resultado_metade_inicial_usd",t.firstNet/100.0).put("operacoes_metade_final",t.lastN).put("resultado_metade_final_usd",t.lastNet/100.0));
            }k.put("modelos",modes);aggregates.put(k);
        }
        j.put("comparacao_estrategias",aggregates);
        JSONArray windows=new JSONArray();
        for(RecentM1.Window w:r.windows){
            JSONObject q=new JSONObject().put("inicio_utc",r.data.series.rows.get(w.start).time.toString()).put("fim_exclusivo_utc",r.data.series.rows.get(w.start+w.minutes-1).time.plusSeconds(60).toString());
            JSONArray books=new JSONArray();
            for(int s=0;s<8;s++)for(int g=0;g<3;g++){
                RecentM1.Trial t=w.trials[s][g];DemoJournal.Study b=t.book;
                books.put(new JSONObject().put("estrategia",ShortDemo.NAMES[s]).put("modelo","G"+g).put("saldo_final_virtual_usd",b.balance/100.0).put("resultado_usd",(b.balance-ShortDemo.INITIAL)/100.0)
                  .put("operacoes",b.processed).put("vitorias",b.win).put("derrotas",b.loss).put("empates",b.tie).put("bloqueios",b.blocked).put("abstencoes",w.abstain[s]).put("custos_usd",t.costs/100.0).put("drawdown_usd",b.drawdown/100.0));
            }q.put("carteiras",books);windows.put(q);
        }j.put("janelas",windows);
        JSONArray signals=new JSONArray();for(int[] row:r.directions){JSONArray a=new JSONArray();for(int v:row)a.put(v);signals.put(a);}j.put("sinais_por_candle_ordinal",signals).put("nota_sinais","240 linhas consecutivas desde inicio_avaliacao_utc. Colunas na ordem comparacao_estrategias; -1 venda, 0 abstenção, +1 compra, somente no replay.");
        return j;
    }
    private void share(){
        if(worker!=null||report.isEmpty())return;
        new AlertDialog.Builder(this).setTitle("Compartilhar pesquisa M1").setMessage("Inclui os candles públicos utilizados, parâmetros e resultados fictícios. Não inclui dados da conta IQ Option. Escolha o destinatário.")
          .setNegativeButton("Cancelar",null).setPositiveButton("Compartilhar",(d,w)->{
            try{android.net.Uri u=ReportProvider.create(this,report);Intent i=new Intent(Intent.ACTION_SEND).setType("application/json").putExtra(Intent.EXTRA_STREAM,u).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);i.setClipData(ClipData.newRawUri("DT_PESQUISA_M1.json",u));startActivity(Intent.createChooser(i,"Pesquisa M1"));}
            catch(Exception e){status.setText("Não foi possível compartilhar o relatório.");}
          }).show();
    }
}
