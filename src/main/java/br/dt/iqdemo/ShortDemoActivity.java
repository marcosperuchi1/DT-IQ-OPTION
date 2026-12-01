package br.dt.iqdemo;
import android.app.*;
import android.content.*;
import android.graphics.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import org.json.*;
import java.io.*;
import java.util.*;

public final class ShortDemoActivity extends Activity {
    private static ShortDemoActivity active;
    private final Handler h=new Handler(Looper.getMainLooper());
    private ShortDemo.Replay replay;
    private boolean running,mechanical,issued,ack,actionAccepted,foreground;
    private int expected,mechanicalStage,clickRequests,clickAccepted,clickConfirmed,manualRejected,unitMs;
    private long begun,deadline,clickDeadline;
    private String result="",source="",asset="",reason="",started="";
    private TextView banner,stats,status,clock,ranking;
    private Spinner data,market,duration,strategy,speed,segment;
    private CheckBox consent;
    private Button start,mechanicalButton,stop,share,buy,sell,importZip;
    private Chart chart;
    private byte[][] imported;
    private final Runnable countdown=new Runnable(){public void run(){
        if(!running)return;
        long left=Math.max(0,deadline-SystemClock.elapsedRealtime());
        clock.setText(mechanical?"Teste de 2 cliques, sem ordens":String.format(Locale.ROOT,"Candle %d/%d • %ds restantes",Math.min(replay.done+1,replay.minutes),replay.minutes,(left+999)/1000));
        h.postDelayed(this,250);
    }};
    private int dp(int n){return (int)(n*getResources().getDisplayMetrics().density+.5f);}
    private void text(LinearLayout p,String s,int size){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setPadding(0,dp(6),0,dp(6));p.addView(t);}
    private TextView label(LinearLayout p,String s,int size){TextView t=new TextView(this);t.setTextSize(size);t.setText(s);t.setPadding(0,dp(8),0,dp(8));p.addView(t);return t;}
    private Spinner spinner(LinearLayout p,String title,String[] entries,int selected){
        text(p,title,14);Spinner s=new Spinner(this);ArrayAdapter<String> a=new ArrayAdapter<>(this,android.R.layout.simple_spinner_item,entries);a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);s.setAdapter(a);s.setSelection(selected);p.addView(s);return s;
    }
    private Button button(LinearLayout p,String title,View.OnClickListener listener){Button b=new Button(this);b.setAllCaps(false);b.setText(title);b.setMinHeight(dp(48));b.setOnClickListener(listener);p.addView(b);return b;}
    @Override public void onCreate(Bundle saved){
        super.onCreate(saved);State.stopIfActive("Encerrado para laboratório de execução local");stopService(new Intent(this,WindowProjectionService.class));
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        ScrollView scroll=new ScrollView(this);LinearLayout p=new LinearLayout(this);p.setOrientation(LinearLayout.VERTICAL);p.setPadding(dp(20),dp(48),dp(20),dp(28));scroll.addView(p);
        banner=label(p,"DT "+AppVersion.display()+" • DEMO LOCAL • SEM CORRETORA",21);
        text(p,"Sessões curtas em M1. Replay offline, não são cotações ao vivo. Compra e venda são cliques Android nos controles abaixo, nunca na IQ Option. Saldo virtual independente de US$ 10.000 por estratégia. Este modelo direcional de um minuto usa payout e custos hipotéticos, não replica Forex ou Digital da corretora.",15);
        data=spinner(p,"Fonte dos candles",new String[]{"FXCM 2020 (amostra histórica verificada)","Dados artificiais (teste técnico)"},0);
        market=spinner(p,"Ativo histórico",FxcmSample.ASSETS,0);
        String[] segments=new String[27];for(int i=0;i<segments.length;i++)segments[i]="Bloco "+(i+1)+" • início "+(971+15*i);
        segment=spinner(p,"Bloco cronológico fixo (amostra já estudada, não independente)",segments,0);
        duration=spinner(p,"Duração no gráfico M1",new String[]{"5 minutos","10 minutos","15 minutos"},0);
        strategy=spinner(p,"Estratégia principal (as oito são comparadas em paralelo)",ShortDemo.NAMES,7);
        speed=spinner(p,"Velocidade do replay",new String[]{"1 minuto real por candle","Acelerado: 1 segundo por candle (teste técnico)"},0);
        importZip=button(p,"Abrir ZIP original FXCM (se ainda não armazenado)",v->pickZip());
        consent=new CheckBox(this);consent.setText("Autorizo cliques automáticos exclusivamente nos dois botões do DEMO LOCAL do DT. Não autorizo operações na corretora, depósito, conta real ou ações em outros aplicativos.");p.addView(consent);
        mechanicalButton=button(p,"Testar 2 cliques Android (sem operações)",v->begin(true));
        start=button(p,"Iniciar sessão automática M1",v->begin(false));
        stop=button(p,"Encerrar imediatamente",v->halt("ENCERRADO_PELO_USUARIO"));stop.setEnabled(false);
        clock=label(p,"Sessão não iniciada",17);stats=label(p,"Saldo virtual inicial: US$ 10.000,00",22);
        chart=new Chart();p.addView(chart,new LinearLayout.LayoutParams(-1,dp(200)));
        TextView marker=label(p,"DEMO LOCAL DT • controles automáticos",14);marker.setId(R.id.dt_local_demo_marker);marker.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
        LinearLayout actions=new LinearLayout(this);actions.setOrientation(LinearLayout.HORIZONTAL);p.addView(actions);
        buy=new Button(this);buy.setText("COMPRA DEMO LOCAL");buy.setAllCaps(false);buy.setId(R.id.dt_local_demo_buy);buy.setOnClickListener(v->clicked(1));buy.setOnTouchListener((v,e)->true);actions.addView(buy,new LinearLayout.LayoutParams(0,dp(62),1));
        sell=new Button(this);sell.setText("VENDA DEMO LOCAL");sell.setAllCaps(false);sell.setId(R.id.dt_local_demo_sell);sell.setOnClickListener(v->clicked(-1));sell.setOnTouchListener((v,e)->true);actions.addView(sell,new LinearLayout.LayoutParams(0,dp(62),1));
        buy.setEnabled(false);sell.setEnabled(false);
        status=label(p,"Pronto. Nenhuma ordem na corretora.",15);ranking=label(p,"Comparação das oito estratégias após o primeiro candle.",14);
        share=button(p,"Compartilhar relatório JSON da sessão",v->share());share.setEnabled(false);
        text(p,"Risco total por operação: US$ 25,00 (US$ 24,75 de aposta virtual + US$ 0,25 de custo hipotético). Payout fixo 80%; vitória +US$ 19,55; perda -US$ 25,00; empate -US$ 0,25. Limite preventivo de perda e drawdown: US$ 200 por carteira. Sem Gale, sem alavancagem, sem promessa de rentabilidade. A abertura/fechamento do candle histórico é uma hipótese de execução perfeita.",14);
        setContentView(scroll);
        if(saved!=null)status.setText("Sessão não restaurada após recriação. Inicie outra com nova autorização.");
    }
    private void pickZip(){
        if(running)return;
        try{Intent i=new Intent(Intent.ACTION_GET_CONTENT);i.setType("*/*");i.addCategory(Intent.CATEGORY_OPENABLE);i.putExtra(Intent.EXTRA_LOCAL_ONLY,true);startActivityForResult(i,909);}
        catch(Exception e){status.setText("Seletor indisponível.");}
    }
    @Override protected void onActivityResult(int request,int code,Intent data){
        super.onActivityResult(request,code,data);
        if(request!=909||code!=RESULT_OK||data==null||data.getData()==null||!"content".equals(data.getData().getScheme()))return;
        try(InputStream in=getContentResolver().openInputStream(data.getData())){
            imported=FxcmSample.readZip(in);status.setText("ZIP original validado por SHA-256. Dados disponíveis nesta tela.");
        }catch(Exception e){imported=null;status.setText("ZIP rejeitado. Utilize o pacote original com os três CSVs.");}
    }
    private void begin(boolean test){
        if(running)return;
        if(!consent.isChecked()){status.setText("Confirme a autorização local.");return;}
        if(!State.connected){status.setText("Serviço de acessibilidade DT não conectado. Habilite-o voluntariamente nas configurações; não desative proteções do Android.");return;}
        if(!foreground||!hasWindowFocus()||active!=null){status.setText("Janela local não está ativa.");return;}
        State.stopIfActive("Laboratório local");stopService(new Intent(this,WindowProjectionService.class));
        int minutes=new int[]{5,10,15}[duration.getSelectedItemPosition()];
        int selected=strategy.getSelectedItemPosition();
        unitMs=speed.getSelectedItemPosition()==0?60000:1000;
        replay=null;
        try{
            if(!test){
                CandleCsv.Series series;int begin;
                if(data.getSelectedItemPosition()==0){
                    byte[][] files=imported;
                    if(files==null){
                        android.util.AtomicFile store=new android.util.AtomicFile(new File(getNoBackupFilesDir(),"fxcm_m1_sample_v1.zip"));
                        synchronized(FxcmSample.class){try(InputStream in=store.openRead()){files=FxcmSample.readZip(in);}}
                    }
                    int index=market.getSelectedItemPosition();
                    series=CandleCsv.parse(new ByteArrayInputStream(files[index]),60);
                    source="FXCM_BID_2020_SHA256_CONFERIDO";asset=FxcmSample.ASSETS[index];begin=971+15*segment.getSelectedItemPosition();
                }else{
                    series=ShortDemo.artificial();source="ARTIFICIAL_SEED_909";asset="SINTETICO";begin=100+15*segment.getSelectedItemPosition();
                }
                replay=new ShortDemo.Replay(series,begin,minutes,selected);
            }else{source="TESTE_MECANICO_SEM_MERCADO";asset="NENHUM";}
        }catch(Exception e){status.setText("Dados indisponíveis ou inválidos. Abra o ZIP FXCM original ou selecione dados artificiais para testar o mecanismo.");return;}
        mechanical=test;mechanicalStage=0;expected=0;issued=false;ack=false;actionAccepted=false;
        clickRequests=clickAccepted=clickConfirmed=manualRejected=0;
        reason="EM_ANDAMENTO";result="";started=java.time.Instant.now().toString();begun=SystemClock.elapsedRealtime();deadline=begun;
        running=true;active=this;controls(false);consent.setChecked(false);refresh();
        scrollToControls();
        // Allow the layout/accessibility tree to settle before resolving the node.
        h.postDelayed(()->{if(running){h.post(countdown);if(mechanical)mechanicalNext();else next();}},500);
    }
    private void scrollToControls(){
        buy.requestRectangleOnScreen(new Rect(0,-dp(56),Math.max(1,buy.getWidth()),Math.max(1,buy.getHeight())),true);
    }
    private void controls(boolean ready){
        for(View v:new View[]{data,market,duration,strategy,speed,segment,consent,start,mechanicalButton,importZip})v.setEnabled(ready);
        stop.setEnabled(!ready);share.setEnabled(ready&&!result.isEmpty());
    }
    private void mechanicalNext(){
        if(!running)return;
        if(mechanicalStage==2){halt("DOIS_CLIQUES_CONFIRMADOS");return;}
        requestClick(mechanicalStage==0?1:-1);
    }
    private void next(){
        if(!running)return;
        if(replay.finished()){halt("FIM_SESSAO");return;}
        try{
            int d=replay.prepare();
            if(d==0){replay.enter(0);status.setText("Sem entrada principal: abstenção ou limite. Comparações independentes em andamento.");scheduleBar();}
            else requestClick(d);
        }catch(RuntimeException e){halt("ERRO_MOTOR_LOCAL");}
    }
    private void requestClick(int d){
        if(!running||!foreground||!hasWindowFocus()||!State.connected){halt("JANELA_OU_SERVICO_INDISPONIVEL");return;}
        expected=d;issued=false;ack=false;actionAccepted=false;
        buy.setEnabled(d==1);sell.setEnabled(d==-1);
        status.setText("Solicitando clique Android local: "+(d==1?"COMPRA":"VENDA"));
        scrollToControls();h.postDelayed(()->{
            if(!running||expected!=d)return;
            issued=true;clickRequests++;
            actionAccepted=ObserveService.clickLocalDemo(d);
            if(!actionAccepted){halt("CLIQUE_ANDROID_REJEITADO");return;}
            clickAccepted++;clickDeadline=SystemClock.elapsedRealtime()+2000;waitAck();
        },250);
    }
    static boolean expectedLocalClick(int d){
        ShortDemoActivity a=active;
        return a!=null&&a.running&&a.foreground&&a.hasWindowFocus()&&a.issued&&!a.ack&&a.expected==d&&(d==1||d==-1);
    }
    private void clicked(int d){
        if(!expectedLocalClick(d)){if(running)manualRejected++;return;}
        ack=true;buy.setEnabled(false);sell.setEnabled(false);
    }
    private void waitAck(){
        if(!running)return;
        if(ack&&actionAccepted){
            int d=expected;expected=0;issued=false;clickConfirmed++;
            if(mechanical){mechanicalStage++;status.setText("Clique confirmado pelo próprio controle local: "+mechanicalStage+"/2");h.postDelayed(this::mechanicalNext,500);}
            else{try{replay.enter(d);status.setText((d==1?"COMPRA":"VENDA")+" local confirmada. Aguardando fechamento do candle.");scheduleBar();}catch(RuntimeException e){halt("ERRO_CONFIRMACAO_LOCAL");}}
        }else if(SystemClock.elapsedRealtime()>=clickDeadline)halt("CLIQUE_SEM_CONFIRMACAO_DO_CONTROLE");
        else h.postDelayed(this::waitAck,50);
    }
    private void scheduleBar(){
        deadline=SystemClock.elapsedRealtime()+unitMs;
        h.postAtTime(()->{
            if(!running)return;
            if(!foreground||!hasWindowFocus()||!State.connected){halt("JANELA_OU_SERVICO_INDISPONIVEL");return;}
            try{replay.finishBar();refresh();next();}catch(RuntimeException e){halt("ERRO_LIQUIDACAO_LOCAL");}
        },SystemClock.uptimeMillis()+unitMs);
    }
    private void halt(String why){
        if(!running)return;
        running=false;active=null;expected=0;issued=false;buy.setEnabled(false);sell.setEnabled(false);h.removeCallbacksAndMessages(null);
        reason=why;if(replay!=null&&!replay.finished())replay.stop();
        try{result=json().toString(2);}catch(JSONException e){result="";}
        controls(true);refresh();status.setText("Encerrado: "+why+" • cliques locais "+clickConfirmed+"/"+clickRequests+" • ordens na corretora: 0.");
        clock.setText("Sessão encerrada");consent.setChecked(false);
    }
    private static String money(int cents){return String.format(new Locale("pt","BR"),"US$ %,.2f",cents/100.0);}
    private void refresh(){
        if(replay==null){stats.setText("Teste mecânico • nenhum saldo alterado");ranking.setText("Cliques confirmados: "+clickConfirmed+"/2");chart.invalidate();return;}
        ShortDemo.Book b=replay.books[replay.primary];stats.setText("Saldo principal: "+money(b.balance)+"\nResultado liquidado: "+money(b.net())+" • "+b.trades.size()+" operações");
        StringBuilder s=new StringBuilder("Comparação independente • capital inicial de cada carteira: US$ 10.000\n");
        List<Integer> order=new ArrayList<>();for(int i=0;i<8;i++)order.add(i);
        order.sort((a,z)->Integer.compare(replay.books[z].net(),replay.books[a].net()));
        for(int i:order){
            ShortDemo.Book k=replay.books[i];s.append(ShortDemo.NAMES[i]).append(i==replay.primary?" [principal]":" [sombra]").append(": ").append(money(k.net())).append(" • ").append(k.trades.size()).append(" ops • ").append(k.wins).append("V/").append(k.losses).append("D/").append(k.ties).append("E\n");
        }
        ranking.setText(s.toString());chart.invalidate();
    }
    private JSONObject json()throws JSONException{
        JSONObject j=new JSONObject();
        j.put("app","DT "+AppVersion.name()+" - Auto Trader DEMO LOCAL");j.put("motor",ShortDemo.VERSION);j.put("origem",source);j.put("ativo",asset);
        j.put("inicio_teste_utc",started);j.put("duracao_real_ms",SystemClock.elapsedRealtime()-begun);j.put("estado",reason);
        j.put("conta_iq_option_verificada",false);j.put("ordens_enviadas_corretora",0);j.put("saldo_corretora_consultado",false);
        j.put("tempo_real_mercado",false);j.put("cliques_android_solicitados_local",clickRequests);j.put("cliques_android_aceitos_local",clickAccepted);j.put("cliques_confirmados_pelo_controle_local",clickConfirmed);j.put("interacoes_fora_da_solicitacao_rejeitadas",manualRejected);
        j.put("teste_mecanico",mechanical);j.put("nota","Somente DT local. Cliques Android no próprio aplicativo, não na IQ Option. Carteiras virtuais independentes, não somar saldos. Sem execução, preço ou payout verificado na corretora. Amostra histórica já estudada ou dados artificiais; nenhuma prova de rentabilidade futura.");
        if(replay==null)return j;
        j.put("intervalo_grafico_segundos",60);j.put("duracao_grafico_planejada_minutos",replay.minutes);j.put("candles_processados",replay.done);j.put("replay_acelerado",unitMs!=60000);j.put("ms_por_candle",unitMs);
        j.put("primeiro_candle_replay_utc",replay.bars.get(replay.start).time.toString());j.put("indice_inicio_zero_based",replay.start);j.put("aquecimento_candles",replay.start);
        j.put("estrategia_principal",ShortDemo.NAMES[replay.primary]);j.put("capital_inicial_usd",ShortDemo.INITIAL/100.0);j.put("risco_maximo_por_operacao_usd",ShortDemo.RISK/100.0);j.put("aposta_usd",ShortDemo.STAKE/100.0);j.put("custo_hipotetico_usd",ShortDemo.FEE/100.0);j.put("payout_hipotetico_pct",ShortDemo.PAYOUT_PERCENT);j.put("limite_perda_drawdown_usd",ShortDemo.LIMIT/100.0);
        j.put("modelo","Direção: sinal no último candle fechado; entrada na abertura seguinte, liquidação no fechamento desse candle. Payout fixo hipotético, não Forex/CFD/Digital real. Sem spread ou slippage observados. Custo fixo hipotético; sem Gale.");
        if(source.startsWith("FXCM")){int index=Arrays.asList(FxcmSample.ASSETS).indexOf(asset);j.put("sha256_canonico",FxcmSample.HASHES[index]);j.put("fonte",FxcmSample.url(index));j.put("amostra_independente",false);}
        JSONArray a=new JSONArray();
        for(int i=0;i<8;i++){
            ShortDemo.Book b=replay.books[i];JSONObject k=new JSONObject();
            k.put("estrategia",ShortDemo.NAMES[i]);k.put("regra",ShortDemo.RULES[i]);k.put("principal_com_cliques",i==replay.primary);
            k.put("saldo_liquidado_usd",b.balance/100.0);k.put("resultado_liquido_usd",b.net()/100.0);k.put("retorno_pct",100.0*b.net()/ShortDemo.INITIAL);k.put("drawdown_maximo_usd",b.drawdown/100.0);
            k.put("operacoes_liquidadas",b.trades.size());k.put("vitorias",b.wins);k.put("derrotas",b.losses);k.put("empates",b.ties);
            k.put("taxa_acerto_pct",b.trades.isEmpty()?JSONObject.NULL:100.0*b.wins/b.trades.size());
            k.put("ganho_bruto_usd",b.grossProfit/100.0);k.put("perda_bruta_usd",b.grossLoss/100.0);k.put("custos_usd",b.fees/100.0);
            k.put("abstencoes",b.skips);k.put("bloqueios_risco",b.riskBlocks);k.put("entradas_sem_liquidacao",b.unresolved);
            if(b.unresolved>0){k.put("entrada_sem_liquidacao_utc",b.unresolvedTime);k.put("direcao_sem_liquidacao",b.unresolvedDirection);}
            JSONArray trades=new JSONArray();
            for(ShortDemo.Trade t:b.trades){JSONObject x=new JSONObject();x.put("abertura_candle_utc",t.time);x.put("fechamento_candle_utc",t.closedAt);x.put("direcao",t.direction==1?"COMPRA":"VENDA");x.put("preco_abertura_historico",t.open);x.put("preco_fechamento_historico",t.close);x.put("resultado_liquido_usd",t.net/100.0);x.put("saldo_usd",t.balance/100.0);trades.put(x);}
            k.put("operacoes",trades);a.put(k);
        }
        j.put("carteiras_independentes",a);return j;
    }
    private void share(){
        if(running||result.isEmpty())return;
        new AlertDialog.Builder(this).setTitle("Compartilhar relatório DEMO local").setMessage("Contém configurações, horários históricos e resultados fictícios. Não contém credenciais, imagens ou saldo da corretora. Escolha o destinatário.")
        .setNegativeButton("Cancelar",null).setPositiveButton("Compartilhar",(d,w)->{
            try{android.net.Uri u=ReportProvider.create(this,result);Intent i=new Intent(Intent.ACTION_SEND).setType("application/json").putExtra(Intent.EXTRA_STREAM,u).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);i.setClipData(ClipData.newRawUri("DT_DEMO_LOCAL.json",u));startActivity(Intent.createChooser(i,"Relatório DEMO local"));}
            catch(Exception e){status.setText("Não foi possível compartilhar.");}
        }).show();
    }
    @Override protected void onResume(){super.onResume();foreground=true;}
    @Override protected void onPause(){foreground=false;if(running)halt("SAIU_DA_TELA_LOCAL");super.onPause();}
    @Override public void onWindowFocusChanged(boolean focus){super.onWindowFocusChanged(focus);if(!focus&&running)halt("FOCO_LOCAL_PERDIDO");}
    @Override protected void onDestroy(){if(running)halt("TELA_ENCERRADA");h.removeCallbacksAndMessages(null);super.onDestroy();}
    private final class Chart extends View{
        final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        Chart(){super(ShortDemoActivity.this);setContentDescription("Gráfico de candles históricos ou artificiais já encerrados, não ao vivo.");}
        @Override protected void onDraw(Canvas c){
            super.onDraw(c);c.drawColor(Color.rgb(22,33,44));
            if(replay==null)return;
            List<CandleCsv.Candle> rows=replay.visible();double min=Double.MAX_VALUE,max=-Double.MAX_VALUE;
            for(CandleCsv.Candle b:rows){min=Math.min(min,b.l.doubleValue());max=Math.max(max,b.h.doubleValue());}
            double range=Math.max(1e-10,max-min);float dx=(getWidth()-20f)/rows.size(),height=getHeight()-22f;
            p.setStrokeWidth(1);p.setColor(Color.rgb(52,66,78));for(int i=1;i<4;i++)c.drawLine(10,10+height*i/4,getWidth()-10,10+height*i/4,p);
            for(int i=0;i<rows.size();i++){
                CandleCsv.Candle b=rows.get(i);float x=10+(i+.5f)*dx;
                float hi=10+(float)((max-b.h.doubleValue())/range)*height,lo=10+(float)((max-b.l.doubleValue())/range)*height,o=10+(float)((max-b.o.doubleValue())/range)*height,z=10+(float)((max-b.c.doubleValue())/range)*height;
                p.setColor(b.c.compareTo(b.o)>=0?Color.rgb(48,186,134):Color.rgb(223,88,90));c.drawLine(x,hi,x,lo,p);c.drawRect(x-dx*.32f,Math.min(o,z),x+dx*.32f,Math.max(Math.min(o,z)+1,Math.max(o,z)),p);
            }
        }
    }
}
