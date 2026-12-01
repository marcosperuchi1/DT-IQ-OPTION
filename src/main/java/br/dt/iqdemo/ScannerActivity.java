package br.dt.iqdemo;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.*;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.*;
import java.io.*;
import java.util.*;

public final class ScannerActivity extends Activity {
    private final List<MultiScanner.Market> markets=new ArrayList<>();
    private EditText asset,period,payout,fee,bps,duration;
    private Spinner mode;
    private TextView inventory,result;
    private String report="";
    private boolean loading;
    private static final int PICK=651;
    private int dp(int n){return (int)(n*getResources().getDisplayMetrics().density+.5f);}
    private TextView text(String s,int size){TextView v=new TextView(this);v.setTextSize(size);v.setText(s);v.setPadding(0,dp(5),0,dp(5));return v;}
    private void button(LinearLayout b,String label,View.OnClickListener cb){Button v=new Button(this);v.setAllCaps(false);v.setText(label);v.setOnClickListener(cb);b.addView(v);}
    private EditText field(LinearLayout b,String label,String value,int type){b.addView(text(label,14));EditText v=new EditText(this);v.setSingleLine();v.setInputType(type);v.setText(value);v.setSaveEnabled(false);b.addView(v);return v;}
    @Override public void onCreate(Bundle saved){
        super.onCreate(saved);State.stopIfActive("Observação encerrada antes do scanner");
        ScrollView scroll=new ScrollView(this);LinearLayout box=new LinearLayout(this);box.setOrientation(LinearLayout.VERTICAL);box.setPadding(dp(20),dp(42),dp(20),dp(30));scroll.addView(box);
        box.addView(text("Central de oportunidades • V0.6",25));
        box.addView(text("Replay histórico, não monitoramento em tempo real. Capital exclusivamente virtual. Nenhuma ordem na IQ Option. Dados temporários; exporte antes de sair.",15));
        button(box,"Carregar 6 mercados fictícios",v->loadExample());
        duration=field(box,"Duração da sessão histórica (1 a 240 minutos)","240",android.text.InputType.TYPE_CLASS_NUMBER);
        button(box,"Executar scanner multi-mercado",v->runStudy());
        result=text("Nenhum replay executado.",15);box.addView(result);
        button(box,"Compartilhar JSON do scanner",v->share());
        box.addView(text("Mercados carregados",20));inventory=text("",14);box.addView(inventory);refreshList();
        button(box,"Limpar séries e resultados",v->{if(!loading){markets.clear();invalidateStudy();refreshList();}});
        box.addView(text("Adicionar CSV autorizado",20));
        box.addView(text("Adicione 2 a 8 séries, cada CSV com timestamp,open,high,low,close (UTF-8; horário de abertura UTC; ponto decimal). 600 a 5000 candles contínuos com horários e intervalo exatamente iguais. Não misture sintético e externo. O intervalo de um candle é a duração hipotética da operação. Digital e Perpétuos bloqueados nesta versão.",14));
        asset=field(box,"Ativo declarado","EUR/USD",android.text.InputType.TYPE_CLASS_TEXT);
        mode=new Spinner(this);ArrayAdapter<String> a=new ArrayAdapter<>(this,android.R.layout.simple_spinner_item,MultiScanner.MODES);a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);mode.setAdapter(a);box.addView(mode);
        period=field(box,"Intervalo em segundos","30",android.text.InputType.TYPE_CLASS_NUMBER);
        int decimal=android.text.InputType.TYPE_CLASS_NUMBER|android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL;
        payout=field(box,"Payout hipotético (%)","80",decimal);fee=field(box,"Custo sobre stake (%)","0",decimal);bps=field(box,"Custo linear ida e volta (bps)","10",decimal);
        button(box,"Selecionar CSV e adicionar mercado",v->pick());
        button(box,"Voltar",v->finish());
        setContentView(scroll);
    }
    private void msg(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
    private void invalidateStudy(){report="";result.setText("Séries alteradas; execute um novo replay.");}
    private void refreshList(){
        StringBuilder b=new StringBuilder();if(markets.isEmpty())b.append("Nenhuma série.");
        for(MultiScanner.Market m:markets)b.append(m.key()).append(" | ").append(m.series.rows.size()).append(" candles | ").append(m.series.seconds).append(" s | ").append(m.synthetic?"FICTÍCIO":"EXTERNO").append('\n');
        inventory.setText(b.toString());
    }
    private void loadExample(){
        if(loading)return;loading=true;markets.clear();invalidateStudy();refreshList();result.setText("Gerando seis séries fictícias...");
        new Thread(()->{try{
            List<MultiScanner.Market> m=MultiScanner.synthetic();
            runOnUiThread(()->{if(isDestroyed()||isFinishing())return;loading=false;markets.addAll(m);invalidateStudy();refreshList();});
        }catch(Exception e){fail("Não foi possível gerar o exemplo.");}},"dt-scanner-example").start();
    }
    private void pick(){
        if(loading)return;if(markets.size()>=MultiScanner.MAX_MARKETS){msg("Limite de 8 mercados.");return;}
        if(!markets.isEmpty()&&markets.get(0).synthetic){msg("Limpe os dados fictícios antes de importar.");return;}
        String m=String.valueOf(mode.getSelectedItem());if(!MultiScanner.supported(m)){msg("Modalidade bloqueada: faltam dados do contrato.");return;}
        Intent i=new Intent(Intent.ACTION_GET_CONTENT).setType("text/*").addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_LOCAL_ONLY,true);
        try{startActivityForResult(i,PICK);}catch(Exception e){msg("Seletor de arquivos indisponível.");}
    }
    private double number(EditText f){return Double.parseDouble(f.getText().toString().trim().replace(',','.'));}
    @Override protected void onActivityResult(int request,int status,Intent data){
        super.onActivityResult(request,status,data);if(request!=PICK||status!=RESULT_OK||data==null||data.getData()==null||loading)return;
        Uri u=data.getData();if(!"content".equals(u.getScheme())){msg("Arquivo local indisponível.");return;}
        final String symbol=asset.getText().toString().trim().toUpperCase(Locale.ROOT),product=String.valueOf(mode.getSelectedItem());final int seconds;final StrategyEngine.Config cfg;
        try{seconds=Integer.parseInt(period.getText().toString().trim());cfg=new StrategyEngine.Config(number(payout),number(fee),number(bps));}catch(Exception e){msg("Confira os parâmetros.");return;}
        final List<MultiScanner.Market> existing=new ArrayList<>(markets);
        loading=true;report="";result.setText("Validando série...");
        new Thread(()->{
            try(InputStream in=getContentResolver().openInputStream(u)){
                MultiScanner.Market market=new MultiScanner.Market(symbol,product,CandleCsv.parse(in,seconds),cfg,false);
                List<MultiScanner.Market> all=new ArrayList<>(existing);all.add(market);if(all.size()>1)MultiScanner.check(all);
                runOnUiThread(()->{if(isDestroyed()||isFinishing())return;loading=false;markets.add(market);invalidateStudy();refreshList();});
            }catch(Exception e){fail("CSV rejeitado. Confira formato, continuidade, modalidade e sincronização com os demais mercados.");}
        },"dt-scanner-import").start();
    }
    private void runStudy(){
        if(loading)return;report="";
        final int minutes;
        try{minutes=Integer.parseInt(duration.getText().toString().trim());MultiScanner.check(markets);if(minutes<1||minutes>240)throw new IllegalArgumentException();}
        catch(Exception e){msg("Adicione 2 a 8 séries sincronizadas e informe duração de 1 a 240 minutos.");return;}
        final List<MultiScanner.Market> all=new ArrayList<>(markets);loading=true;result.setText("Executando replay offline...");
        new Thread(()->{try{
            MultiScanner.Study study=MultiScanner.evaluate(all,minutes);String json=ScannerReport.make(study).toString(2),summary=ScannerReport.summary(study);
            runOnUiThread(()->{if(isDestroyed()||isFinishing())return;loading=false;report=json;result.setText(summary);});
        }catch(Exception e){fail("Não foi possível executar o replay. Confira a duração e o intervalo.");}},"dt-scanner-run").start();
    }
    private void fail(String s){runOnUiThread(()->{if(isDestroyed()||isFinishing())return;loading=false;report="";result.setText(s);});}
    private void share(){
        if(loading||report.isEmpty()){msg("Execute o scanner antes de compartilhar.");return;}
        final String json=report;
        new AlertDialog.Builder(this).setTitle("Compartilhar replay virtual").setMessage("O JSON contém resultados e horários simulados, sem dados de conta. Compartilhar somente se você autoriza o uso destes dados.").setNegativeButton("Cancelar",null).setPositiveButton("Compartilhar",(d,w)->{
            try{Uri u=ReportProvider.create(this,json);Intent i=new Intent(Intent.ACTION_SEND).setType("application/json");i.putExtra(Intent.EXTRA_STREAM,u);i.setClipData(ClipData.newRawUri("DT_IQ_DIAGNOSTICO.json",u));i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);Intent c=Intent.createChooser(i,"Compartilhar JSON do scanner");c.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);startActivity(c);}
            catch(Exception e){msg("Falha ao compartilhar.");}
        }).show();
    }
    @Override protected void onDestroy(){markets.clear();report="";super.onDestroy();}
}
