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
    private static final int PICK=651, PICK_SAMPLE=652;
    private boolean sampleActive;
    private Thread sampleWorker;
    private int dp(int n){return (int)(n*getResources().getDisplayMetrics().density+.5f);}
    private TextView text(String s,int size){TextView v=new TextView(this);v.setTextSize(size);v.setText(s);v.setPadding(0,dp(5),0,dp(5));return v;}
    private void button(LinearLayout b,String label,View.OnClickListener cb){Button v=new Button(this);v.setAllCaps(false);v.setText(label);v.setOnClickListener(cb);b.addView(v);}
    private EditText field(LinearLayout b,String label,String value,int type){b.addView(text(label,14));EditText v=new EditText(this);v.setSingleLine();v.setInputType(type);v.setText(value);v.setSaveEnabled(false);b.addView(v);return v;}
    @Override public void onCreate(Bundle saved){
        super.onCreate(saved);State.stopIfActive("Observação encerrada antes do scanner");
        ScrollView scroll=new ScrollView(this);LinearLayout box=new LinearLayout(this);box.setOrientation(LinearLayout.VERTICAL);box.setPadding(dp(20),dp(42),dp(20),dp(30));scroll.addView(box);
        box.addView(text("Central de oportunidades • V0.7",25));
        box.addView(text("Replay histórico, não monitoramento em tempo real. Capital exclusivamente virtual. Nenhuma ordem na IQ Option. Amostra FXCM salva privadamente após o primeiro carregamento; outros dados e relatórios são temporários.",15));
        box.addView(text("Histórico FXCM — EUR/USD, EUR/JPY e GBP/USD. 1.388 candles M1 por ativo, 07–08/01/2020 UTC. BID, não cotações IQ Option. Uso pessoal. O DT compara o SHA-256 das séries normalizadas com os CSVs enviados.",14));
        button(box,"Carregar 3 ativos FXCM e executar teste",v->loadPinned());
        button(box,"Abrir pacote FXCM (ZIP, alternativa)",v->pickSample());
        button(box,"Apagar histórico FXCM do aparelho",v->deleteSample());
        button(box,"Carregar 6 mercados fictícios",v->loadExample());
        duration=field(box,"Duração da sessão histórica (1 a 240 minutos)","240",android.text.InputType.TYPE_CLASS_NUMBER);
        button(box,"Executar scanner multi-mercado",v->runStudy());
        result=text("Nenhum replay executado.",15);box.addView(result);
        button(box,"Compartilhar JSON do scanner",v->share());
        box.addView(text("Mercados carregados",20));inventory=text("",14);box.addView(inventory);refreshList();
        button(box,"Limpar séries e resultados",v->{if(!loading){markets.clear();sampleActive=false;invalidateStudy();refreshList();}});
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
        if(getIntent().getBooleanExtra("load_fxcm",false))loadPinned();else if(sampleFile().exists())loadSample(false,null,false);
    }
    private void msg(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
    private void invalidateStudy(){report="";result.setText("Séries alteradas; execute um novo replay.");}
    private void refreshList(){
        StringBuilder b=new StringBuilder();if(markets.isEmpty())b.append("Nenhuma série.");
        for(MultiScanner.Market m:markets)b.append(m.key()).append(" | ").append(m.series.rows.size()).append(" candles | ").append(m.series.seconds).append(" s | ").append(m.synthetic?"FICTÍCIO":sampleActive?"FXCM • SHA-256 OK":"EXTERNO").append('\n');
        inventory.setText(b.toString());
    }
    private File sampleFile(){return new File(getNoBackupFilesDir(),"fxcm_m1_sample_v1.zip");}
    private android.util.AtomicFile sampleStore(){return new android.util.AtomicFile(sampleFile());}
    private void loadPinned(){
        if(loading)return;
        if(sampleActive){runStudy();return;}
        if(sampleFile().exists()){loadSample(false,null,true);return;}
        new AlertDialog.Builder(this).setTitle("Carregar histórico FXCM")
            .setMessage("Obter diretamente da fonte pública três arquivos históricos para uso pessoal, sujeitos aos termos FXCM. O DT fará somente três solicitações HTTPS aos endereços fixos da amostra, sem login, dados da IQ Option ou envio de relatórios. A conexão revela os dados normais de rede, como IP, ao provedor. As séries ficam armazenadas privadamente para uso offline. Se você já baixou o pacote ZIP, use a alternativa local.\n\nTermos: "+FxcmSample.EULA)
            .setNegativeButton("Cancelar",null).setPositiveButton("Concordo e carregar",(d,w)->loadSample(true,null,true)).show();
    }
    private void pickSample(){
        if(loading)return;
        Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_LOCAL_ONLY,true);
        try{startActivityForResult(i,PICK_SAMPLE);}catch(Exception e){msg("Seletor de arquivos indisponível.");}
    }
    private void deleteSample(){
        if(loading)return;
        new AlertDialog.Builder(this).setTitle("Apagar histórico local?").setMessage("Remove a amostra FXCM do armazenamento privado do DT. Não altera os arquivos originais da pasta Downloads.")
            .setNegativeButton("Cancelar",null).setPositiveButton("Apagar",(d,w)->{
                synchronized(FxcmSample.class){sampleStore().delete();}
                if(sampleActive){markets.clear();sampleActive=false;invalidateStudy();refreshList();}
                msg("Histórico local removido.");
            }).show();
    }
    private void loadSample(boolean network,Uri selected,boolean execute){
        if(loading)return;
        loading=true;report="";
        result.setText(network?"Obtendo os três históricos públicos FXCM...":"Validando os três arquivos FXCM...");
        sampleWorker=new Thread(()->{
            try{
                byte[][] files;
                if(network)files=FxcmSample.downloadAll();
                else if(selected!=null){try(InputStream in=getContentResolver().openInputStream(selected)){files=FxcmSample.readZip(in);}}
                else synchronized(FxcmSample.class){try(InputStream in=sampleStore().openRead()){files=FxcmSample.readZip(in);}}
                List<MultiScanner.Market> loaded=FxcmSample.markets(files);
                if(Thread.currentThread().isInterrupted())return;
                if(network||selected!=null)synchronized(FxcmSample.class){
                    android.util.AtomicFile store=sampleStore();FileOutputStream out=null;
                    try{out=store.startWrite();FxcmSample.writeZip(out,files);store.finishWrite(out);}
                    catch(IOException|RuntimeException e){if(out!=null)store.failWrite(out);throw e;}
                }
                runOnUiThread(()->{
                    if(isDestroyed()||isFinishing())return;
                    loading=false;markets.clear();markets.addAll(loaded);sampleActive=true;invalidateStudy();refreshList();
                    result.setText("3 ativos, 4.164 candles M1, SHA-256 conferido. Histórico salvo no aparelho.");
                    if(execute)runStudy();
                });
            }catch(Exception e){
                if(Thread.currentThread().isInterrupted())return;
                fail(network?"Não foi possível obter a amostra idêntica da FXCM. Use o pacote ZIP original; não desative proteções.":"Pacote ou cache rejeitado. Escolha o ZIP original; se necessário, apague o histórico local.");
            }
        },"dt-fxcm-personal");sampleWorker.start();
    }
    private void loadExample(){
        if(loading)return;loading=true;markets.clear();sampleActive=false;invalidateStudy();refreshList();result.setText("Gerando seis séries fictícias...");
        new Thread(()->{try{
            List<MultiScanner.Market> m=MultiScanner.synthetic();
            runOnUiThread(()->{if(isDestroyed()||isFinishing())return;loading=false;markets.addAll(m);invalidateStudy();refreshList();});
        }catch(Exception e){fail("Não foi possível gerar o exemplo.");}},"dt-scanner-example").start();
    }
    private void pick(){
        if(loading)return;if(sampleActive){msg("Limpe as séries FXCM antes de adicionar outro CSV.");return;}if(markets.size()>=MultiScanner.MAX_MARKETS){msg("Limite de 8 mercados.");return;}
        if(!markets.isEmpty()&&markets.get(0).synthetic){msg("Limpe os dados fictícios antes de importar.");return;}
        String m=String.valueOf(mode.getSelectedItem());if(!MultiScanner.supported(m)){msg("Modalidade bloqueada: faltam dados do contrato.");return;}
        Intent i=new Intent(Intent.ACTION_GET_CONTENT).setType("text/*").addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_LOCAL_ONLY,true);
        try{startActivityForResult(i,PICK);}catch(Exception e){msg("Seletor de arquivos indisponível.");}
    }
    private double number(EditText f){return Double.parseDouble(f.getText().toString().trim().replace(',','.'));}
    @Override protected void onActivityResult(int request,int status,Intent data){
        super.onActivityResult(request,status,data);
        if(request==PICK_SAMPLE){
            if(status==RESULT_OK&&data!=null&&data.getData()!=null&&!loading&&"content".equals(data.getData().getScheme()))loadSample(false,data.getData(),true);
            return;
        }
        if(request!=PICK||status!=RESULT_OK||data==null||data.getData()==null||loading)return;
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
        final List<MultiScanner.Market> all=new ArrayList<>(markets);final boolean fxcm=sampleActive;loading=true;result.setText("Executando replay offline...");
        new Thread(()->{try{
            MultiScanner.Study study=MultiScanner.evaluate(all,minutes);
            org.json.JSONObject data=ScannerReport.make(study);
            if(fxcm){
                data.put("origem","FXCM_AMOSTRA_BID_2020_SHA256_CONFERIDO");
                data.put("fonte_declarada","FXCM MarketData - amostra de uso pessoal, candles BID");
                data.put("documentacao_fonte",FxcmSample.DOC);data.put("termos_fonte",FxcmSample.EULA);
                data.put("igualdade_com_csvs_enviados",true);data.put("integridade_autenticidade_independente",false);
                data.put("primeiro_candle_utc",FxcmSample.START.toString());data.put("ultimo_candle_utc",FxcmSample.END.toString());
                org.json.JSONObject hashes=new org.json.JSONObject();
                for(int i=0;i<3;i++)hashes.put(FxcmSample.SYMBOLS[i],FxcmSample.HASHES[i]);
                data.put("sha256_csv_normalizado",hashes);
                data.put("nota_fxcm","Séries idênticas aos CSVs enviados após normalização. Candles de BID e amostra histórica antiga; não comprovam preços executáveis, spread, payout ou preços da IQ Option. Custo linear hipotético de 10 bps, sem alavancagem.");
            }
            String json=data.toString(2),summary=(fxcm?"FXCM • 3 ativos • M1 • SHA-256 OK\n":"")+ScannerReport.summary(study);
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
    @Override protected void onDestroy(){if(sampleWorker!=null)sampleWorker.interrupt();markets.clear();report="";super.onDestroy();}
}
