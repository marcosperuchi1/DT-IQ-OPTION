package br.dt.iqdemo;
import android.app.*;
import android.content.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import org.json.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.*;

public final class DemoJournalActivity extends Activity {
    private static final String FILE="dt_demo_journal_v1.json";
    private final Handler h=new Handler(Looper.getMainLooper());
    private JSONArray sessions=new JSONArray();
    private JSONObject current;
    private long deadline;
    private boolean storageOK=true;
    private TextView summary,feedback,timer;
    private EditText initial,asset,amount,net,after,finalBalance;
    private Spinner mode,strategy,direction,duration;
    private CheckBox onlyDemo;
    private Button start,add,end,share,erase;
    private int count;
    private final Runnable clock=new Runnable(){public void run(){
        if(current!=null){long ms=Math.max(0,deadline-SystemClock.elapsedRealtime());timer.setText(ms==0?"Janela de observação encerrada. Registre somente liquidações do período, depois finalize.":String.format(Locale.ROOT,"Janela de observação: %02d:%02d",(ms/1000)/60,(ms/1000)%60));h.postDelayed(this,1000);}
    }};
    private int dp(int x){return (int)(x*getResources().getDisplayMetrics().density+.5f);}
    private TextView text(LinearLayout p,String s,int size){TextView v=new TextView(this);v.setText(s);v.setTextSize(size);v.setPadding(0,dp(6),0,dp(6));p.addView(v);return v;}
    private EditText field(LinearLayout p,String label,String value,boolean money){text(p,label,14);EditText e=new EditText(this);e.setSingleLine();e.setSaveEnabled(false);e.setInputType(money?android.text.InputType.TYPE_CLASS_NUMBER|android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL|android.text.InputType.TYPE_NUMBER_FLAG_SIGNED:android.text.InputType.TYPE_CLASS_TEXT);e.setText(value);p.addView(e);return e;}
    private Spinner spinner(LinearLayout p,String label,String[] items){text(p,label,14);Spinner s=new Spinner(this);ArrayAdapter<String> a=new ArrayAdapter<>(this,android.R.layout.simple_spinner_item,items);a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);s.setAdapter(a);p.addView(s);return s;}
    private Button button(LinearLayout p,String label,View.OnClickListener cb){Button b=new Button(this);b.setAllCaps(false);b.setMinHeight(dp(48));b.setText(label);b.setOnClickListener(cb);p.addView(b);return b;}
    private android.util.AtomicFile store(){return new android.util.AtomicFile(new File(getNoBackupFilesDir(),FILE));}
    @Override public void onCreate(Bundle saved){
        super.onCreate(saved);State.stopIfActive("Diário DEMO local");stopService(new Intent(this,WindowProjectionService.class));
        ScrollView scroll=new ScrollView(this);LinearLayout p=new LinearLayout(this);p.setOrientation(LinearLayout.VERTICAL);p.setPadding(dp(20),dp(48),dp(20),dp(28));scroll.addView(p);
        text(p,"DT 0.9.1 • Diário DEMO IQ Option",24);
        text(p,"Registre operações fictícias já liquidadas na conta de prática da corretora, em USD. O DT não lê o saldo automaticamente, não envia ordens e não dá sinais com dados não verificados. Os valores são informados por você; não são autenticados pela corretora.",15);
        onlyDemo=new CheckBox(this);onlyDemo.setText("Confirmo que os valores que vou registrar são exclusivamente da conta de prática, em dólares virtuais. Sem saldo real, torneio ou recarga durante o período.");p.addView(onlyDemo);
        initial=field(p,"Saldo DEMO inicial exibido (USD)", "10000",true);
        duration=spinner(p,"Janela planejada para observação",new String[]{"5 minutos","10 minutos","15 minutos"});
        start=button(p,"Iniciar diário da sessão DEMO",v->begin());
        timer=text(p,"Sem sessão aberta",16);
        button(p,"Abrir IQ Option para conferir conta prática",v->openBroker());
        text(p,"Após liquidar uma operação, volte ao DT e copie o resultado líquido e o saldo exibido. Registre em ordem, sem posições simultâneas. Este diário não determina entradas ou valores de operações.",15);
        asset=field(p,"Ativo (ex.: EUR/USD)", "EUR/USD",false);
        mode=spinner(p,"Modalidade",new String[]{"Forex","Blitz","Binária","Digital","Commodities","Criptomoedas","Outra"});
        strategy=spinner(p,"Estratégia declarada",ShortDemo.NAMES);
        direction=spinner(p,"Direção",new String[]{"Compra / Alta","Venda / Baixa"});
        amount=field(p,"Valor da operação informado (USD)", "",true);
        net=field(p,"Resultado líquido após custos, com sinal (USD)", "",true);
        after=field(p,"Saldo DEMO após liquidação (USD)", "",true);
        add=button(p,"Registrar operação liquidada",v->append());
        finalBalance=field(p,"Saldo DEMO final conferido (USD)", "",true);
        end=button(p,"Finalizar sessão e reconciliar saldo",v->finishSession());
        feedback=text(p,"",15);
        summary=text(p,"",15);
        share=button(p,"Compartilhar diário e estudo de Gale (JSON)",v->share());
        erase=button(p,"Apagar diário local",v->new AlertDialog.Builder(this).setTitle("Apagar diário?").setMessage("Remove todas as sessões armazenadas neste aparelho. Exporte antes se desejar.").setNegativeButton("Cancelar",null).setPositiveButton("Apagar",(d,w)->{h.removeCallbacks(clock);store().delete();sessions=new JSONArray();current=null;count=0;storageOK=true;refresh();}).show());
        setContentView(scroll);load();refresh();
    }
    private void load(){
        if(!store().getBaseFile().exists()&&!new File(store().getBaseFile().getPath()+".bak").exists())return;
        try(InputStream in=store().openRead()){
            JSONArray a=new JSONArray(new String(CandleCsv.bytes(in,1024*1024),StandardCharsets.UTF_8));
            if(a.length()>DemoJournal.MAX_SESSIONS)throw new IOException();
            int total=0;
            for(int i=0;i<a.length();i++){
                JSONObject s=a.getJSONObject(i);int balance=s.getInt("saldo_inicial_centavos");
                if(balance<0||!s.getBoolean("declaracao_pratica"))throw new IOException();
                JSONArray trades=s.getJSONArray("operacoes");
                for(int k=0;k<trades.length();k++){
                    JSONObject t=trades.getJSONObject(k);
                    int n=t.getInt("liquido_centavos"),b=t.getInt("saldo_apos_centavos");
                    if(!DemoJournal.reconciled(balance,n,b)||t.getInt("valor_centavos")<=0||!Arrays.asList(ShortDemo.NAMES).contains(t.getString("estrategia")))throw new IOException();
                    balance=b;
                    if(++total>DemoJournal.MAX_ROWS)throw new IOException();
                }
                if(balance!=s.getInt("saldo_registrado_centavos"))throw new IOException();
                if(!s.getBoolean("encerrada")){
                    // A process restart cannot recover timing or verify the account state.
                    s.put("encerrada",true);s.put("reconciliada",false);s.put("estado","INTERROMPIDA_SEM_CONFERENCIA_FINAL");
                }
            }
            sessions=a;count=total;
        }catch(Exception e){storageOK=false;feedback.setText("Diário existente não pôde ser validado. Não será sobrescrito; apague explicitamente se desejar reiniciar.");}
    }
    private boolean save(){
        if(!storageOK)return false;
        FileOutputStream out=null;
        try{
            byte[] bytes=sessions.toString().getBytes(StandardCharsets.UTF_8);
            if(bytes.length>1024*1024)throw new IOException();
            out=store().startWrite();out.write(bytes);store().finishWrite(out);return true;
        }catch(Exception e){if(out!=null)store().failWrite(out);storageOK=false;feedback.setText("Falha de armazenamento. Registro local bloqueado; exporte o que estiver visível.");return false;}
    }
    private void begin(){
        if(current!=null||!storageOK||!onlyDemo.isChecked()||sessions.length()>=DemoJournal.MAX_SESSIONS||count>=DemoJournal.MAX_ROWS){feedback.setText("Confirme conta de prática e confira os limites do diário.");return;}
        try{
            int b=DemoJournal.cents(initial.getText().toString(),false),m=new int[]{5,10,15}[duration.getSelectedItemPosition()];
            JSONObject s=new JSONObject().put("inicio_utc",Instant.now().toString()).put("declaracao_pratica",true)
                .put("duracao_planejada_minutos",m).put("intervalo_grafico_declarado_segundos",60).put("saldo_inicial_centavos",b)
                .put("saldo_registrado_centavos",b).put("encerrada",false).put("reconciliada",false).put("estado","ABERTA").put("operacoes",new JSONArray());
            sessions.put(s);
            if(!save()){sessions.remove(sessions.length()-1);refresh();return;}
            current=s;deadline=SystemClock.elapsedRealtime()+m*60000L;h.removeCallbacks(clock);h.post(clock);
            finalBalance.setText("");feedback.setText("Sessão aberta. Confira a conta de prática na corretora; não há cliques automáticos.");
        }catch(Exception e){feedback.setText("Saldo inicial inválido.");}
        refresh();
    }
    private void append(){
        if(current==null||!storageOK||count>=DemoJournal.MAX_ROWS||!onlyDemo.isChecked()){feedback.setText("Sessão ou confirmação DEMO indisponível.");return;}
        try{
            String a=asset.getText().toString().trim().toUpperCase(Locale.ROOT);
            if(!a.matches("[A-Z][A-Z0-9]{0,11}(?:[/.-][A-Z0-9]{1,12})?(?: OTC)?"))throw new IllegalArgumentException("Ativo inválido.");
            int v=DemoJournal.cents(amount.getText().toString(),false),n=DemoJournal.cents(net.getText().toString(),true),b=DemoJournal.cents(after.getText().toString(),false),before=current.getInt("saldo_registrado_centavos");
            if(v<=0||!DemoJournal.reconciled(before,n,b))throw new IllegalArgumentException("O saldo anterior mais o resultado líquido deve ser exatamente o novo saldo. Não inclua recargas ou outras posições.");
            String st=String.valueOf(strategy.getSelectedItem()),m=String.valueOf(mode.getSelectedItem());
            JSONArray trades=current.getJSONArray("operacoes");
            JSONObject t=new JSONObject().put("registro_utc",Instant.now().toString()).put("ativo_declarado",a).put("modalidade_declarada",m).put("estrategia",st)
                .put("direcao_declarada",direction.getSelectedItemPosition()==0?"COMPRA":"VENDA").put("valor_centavos",v).put("liquido_centavos",n).put("saldo_apos_centavos",b).put("registrado_apos_janela",SystemClock.elapsedRealtime()>=deadline);
            trades.put(t);current.put("saldo_registrado_centavos",b);
            if(!save()){trades.remove(trades.length()-1);current.put("saldo_registrado_centavos",before);refresh();return;}
            count++;amount.setText("");net.setText("");after.setText("");finalBalance.setText("");feedback.setText("Operação registrada e saldo reconciliado por aritmética. Dados declarados, não autenticação.");
        }catch(Exception e){feedback.setText(e instanceof IllegalArgumentException?e.getMessage():"Não foi possível registrar.");}
        refresh();
    }
    private void finishSession(){
        if(current==null||!storageOK)return;
        try{
            int b=DemoJournal.cents(finalBalance.getText().toString(),false);
            if(b!=current.getInt("saldo_registrado_centavos")){feedback.setText("Saldo final divergente. Confira operações e valores; não encerra como reconciliado.");return;}
            current.put("saldo_final_declarado_centavos",b).put("reconciliada",true).put("encerrada",true).put("estado","ENCERRADA_DECLARADA").put("fim_utc",Instant.now().toString());
            if(!save()){current.put("reconciliada",false).put("encerrada",false).put("estado","ABERTA");refresh();return;}
            current=null;onlyDemo.setChecked(false);h.removeCallbacks(clock);timer.setText("Sessão encerrada");feedback.setText("Sessão concluída. Saldo final confere com os valores informados.");
        }catch(Exception e){feedback.setText("Informe o saldo DEMO final.");}
        refresh();
    }
    private void openBroker(){
        new AlertDialog.Builder(this).setTitle("Abrir aplicativo").setMessage("Confira manualmente a conta de prática. O DT não enviará sinais, cliques ou ordens.").setItems(new String[]{"IQ Option","IQ Option Trading Online"},(d,w)->{
            try{Intent i=getPackageManager().getLaunchIntentForPackage(w==0?"com.iqoption":"com.iqoption.twa");if(i==null)feedback.setText("Aplicativo não encontrado.");else startActivity(i);}catch(Exception e){feedback.setText("Aplicativo indisponível.");}
        }).setNegativeButton("Cancelar",null).show();
    }
    private static String usd(long v){return String.format(new Locale("pt","BR"),"US$ %,.2f",v/100.0);}
    private Map<String,List<Integer>> groups()throws JSONException{
        Map<String,List<Integer>> map=new TreeMap<>();
        // Only finalized, reconciled sessions are included. No pooling across markets/modes.
        for(int i=0;i<sessions.length();i++){
            JSONObject s=sessions.getJSONObject(i);if(!s.getBoolean("encerrada")||!s.getBoolean("reconciliada"))continue;
            JSONArray a=s.getJSONArray("operacoes");
            for(int k=0;k<a.length();k++){
                JSONObject t=a.getJSONObject(k);String key=t.getString("ativo_declarado")+" | "+t.getString("modalidade_declarada")+" | "+t.getString("estrategia");
                map.computeIfAbsent(key,x->new ArrayList<>()).add(t.getInt("liquido_centavos"));
            }
        }return map;
    }
    private JSONObject report()throws JSONException{
        JSONObject j=new JSONObject().put("app","DT 0.9.1 - Diário DEMO IQ Option").put("origem","RESULTADOS_DEMO_DECLARADOS_MANUALMENTE_NAO_VERIFICADOS")
            .put("conta_demo_autenticada",false).put("ordens_enviadas_corretora",0).put("saldo_consultado_automaticamente",false).put("sessoes",sessions)
            .put("nota","Sessões separadas, não somar saldos. Conciliação aritmética dos valores declarados não comprova autenticidade. Horários são do registro, não da execução. Sem aprendizado online, sinais, seleção automática, recarga ou cliques externos.")
            .put("nota_estudo","G0/G1/G2 são contrafactuais locais apenas sobre sinais dos resultados registrados, agrupados por ativo, modalidade e estratégia em ordem de registro. Modelo fixo hipotético: 10.000 USD iniciais, 80% payout, 24,75 de aposta + 0,25 de custo, fator de 2 após perda, reset após acerto, empate ou limite de Gales. Limite de perda e drawdown 200 USD. Se próxima perda possível exceder limite, interrompe a variante; não força entrada. Não equivale aos valores reais da corretora, não aumenta taxa de acerto, não recomenda aumentar apostas.")
            .put("nota_validacao","Divisão cronológica descritiva: dois terços iniciais e terço final, sem otimização automática nem amostra independente garantida.");
        JSONArray a=new JSONArray();
        for(Map.Entry<String,List<Integer>> e:groups().entrySet()){
            DemoJournal.Stats s=new DemoJournal.Stats(e.getValue());
            JSONObject k=new JSONObject().put("grupo",e.getKey()).put("operacoes",s.n).put("vitorias",s.wins).put("derrotas",s.losses).put("empates",s.ties).put("resultado_declarado_usd",s.net/100.0)
                .put("drawdown_resultados_declarados_usd",s.dd/100.0).put("n_primeiro_segmento",s.earlyN).put("resultado_primeiro_segmento_usd",s.earlyNet/100.0).put("n_segmento_final",s.lateN).put("resultado_segmento_final_usd",s.lateNet/100.0);
            JSONArray variants=new JSONArray();
            for(DemoJournal.Study g:s.study)variants.put(new JSONObject().put("modelo","G"+g.level).put("saldo_hipotetico_usd",g.balance/100.0).put("resultado_hipotetico_usd",(g.balance-DemoJournal.INITIAL)/100.0)
                .put("drawdown_hipotetico_usd",g.drawdown/100.0).put("resultados_processados",g.processed).put("bloqueados_por_limite",g.blocked).put("vitorias",g.win).put("derrotas",g.loss).put("empates",g.tie).put("maior_perda_possivel_por_operacao_usd",g.maxRisk/100.0));
            k.put("comparacao_hipotetica",variants);a.put(k);
        }j.put("estudo_por_grupo",a);return j;
    }
    private void refresh(){
        start.setEnabled(storageOK&&current==null&&count<DemoJournal.MAX_ROWS&&sessions.length()<DemoJournal.MAX_SESSIONS);duration.setEnabled(current==null);initial.setEnabled(current==null);
        add.setEnabled(storageOK&&current!=null&&count<DemoJournal.MAX_ROWS);end.setEnabled(storageOK&&current!=null);share.setEnabled(sessions.length()>0);
        StringBuilder s=new StringBuilder("Sessões: "+sessions.length()+" • operações registradas: "+count+" / "+DemoJournal.MAX_ROWS+"\n");
        if(current!=null)s.append("Saldo DEMO registrado: ").append(usd(current.optInt("saldo_registrado_centavos"))).append("\n");
        try{
            Map<String,List<Integer>> g=groups();
            if(g.isEmpty())s.append("Finalize e reconcilie uma sessão para iniciar a comparação.");
            for(Map.Entry<String,List<Integer>> e:g.entrySet()){
                DemoJournal.Stats k=new DemoJournal.Stats(e.getValue());
                s.append("\n").append(e.getKey()).append("\nResultados declarados: ").append(usd(k.net)).append(" • ").append(k.n).append(" ops • ").append(k.wins).append("V/").append(k.losses).append("D/").append(k.ties).append("E\n");
                for(DemoJournal.Study v:k.study)s.append("G").append(v.level).append(" hipotético: ").append(usd(v.balance-DemoJournal.INITIAL)).append(" • DD ").append(usd(v.drawdown)).append(" • ").append(v.blocked).append(" bloqueios\n");
                s.append("Amostra descritiva; nenhuma estratégia promovida automaticamente.\n");
            }
        }catch(JSONException e){s.append("Erro no resumo.");}
        summary.setText(s);
    }
    private void share(){
        try{
            String json=report().toString(2);
            new AlertDialog.Builder(this).setTitle("Compartilhar diário DEMO").setMessage("O JSON contém valores virtuais informados, estratégia e horário do registro. Nenhuma credencial ou saldo real. Escolha o destinatário.")
              .setNegativeButton("Cancelar",null).setPositiveButton("Compartilhar",(d,w)->{
                try{android.net.Uri u=ReportProvider.create(this,json);Intent i=new Intent(Intent.ACTION_SEND).setType("application/json").putExtra(Intent.EXTRA_STREAM,u).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);i.setClipData(ClipData.newRawUri("DT_DIARIO_DEMO.json",u));startActivity(Intent.createChooser(i,"Diário DEMO"));}
                catch(Exception e){feedback.setText("Falha ao compartilhar.");}
            }).show();
        }catch(Exception e){feedback.setText("Falha ao gerar relatório.");}
    }
    @Override protected void onDestroy(){h.removeCallbacksAndMessages(null);super.onDestroy();}
}
