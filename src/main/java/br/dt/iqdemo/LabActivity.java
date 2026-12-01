package br.dt.iqdemo;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.*;
import android.graphics.*;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.*;
import java.io.*;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.*;
import org.json.*;

public final class LabActivity extends Activity {
    private static final int CSV=601, IMAGE=602;
    private EditText asset,period,time,price;
    private Spinner mode;
    private TextView result,manualResult;
    private ImageView preview;
    private Bitmap image;
    private String csvReport="",manualReport="";
    private boolean loading;
    private CandleCsv.Series currentSeries;
    private String seriesSymbol="",seriesMode="",studyReport="";
    private boolean seriesSynthetic;
    private CandleChart chart;
    private EditText payout,fee,bps;
    private TextView studyResult;
    private int dp(int n){return (int)(n*getResources().getDisplayMetrics().density+.5f);}
    private TextView text(String s,int size){TextView v=new TextView(this);v.setText(s);v.setTextSize(size);v.setPadding(0,dp(6),0,dp(6));return v;}
    private void button(LinearLayout b,String s,View.OnClickListener l){Button v=new Button(this);v.setText(s);v.setAllCaps(false);v.setOnClickListener(l);b.addView(v);}
    private EditText field(LinearLayout b,String label,String initial,int type){b.addView(text(label,14));EditText e=new EditText(this);e.setSingleLine();e.setInputType(type);e.setText(initial);e.setSaveEnabled(false);b.addView(e);return e;}
    @Override public void onCreate(Bundle b){
        super.onCreate(b);
        State.stopIfActive("Observação encerrada antes do laboratório");
        ScrollView s=new ScrollView(this);LinearLayout box=new LinearLayout(this);box.setOrientation(LinearLayout.VERTICAL);box.setPadding(dp(22),dp(42),dp(22),dp(30));s.addView(box);
        box.addView(text("Laboratório de mercado • V0.5",25));
        box.addView(text("Somente pesquisa offline. Não é integração com a corretora. Nenhuma ordem, captura de tela ou envio automático. Dados mantidos na memória desta tela; exporte antes de fechar.",15));
        asset=field(box,"Ativo declarado (ex.: EUR/USD)","EUR/USD",android.text.InputType.TYPE_CLASS_TEXT);
        box.addView(text("Modalidade declarada (não confirmada pela IQ Option)",14));
        mode=new Spinner(this);ArrayAdapter<String> a=new ArrayAdapter<>(this,android.R.layout.simple_spinner_item,new String[]{"Forex","Digital","Blitz","Commodities","Perpétuo","Outra / não informada"});a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);mode.setAdapter(a);box.addView(mode);
        box.addView(text("1. Importar candles",20));
        box.addView(text("CSV UTF-8, até 5000 linhas e 1 MiB. Cabeçalho: timestamp,open,high,low,close. Horários UTC, preços com ponto decimal, ordem cronológica. Um único ativo e intervalo por arquivo. Use apenas dados que você tem autorização para utilizar.",14));
        period=field(box,"Intervalo do candle em segundos","60",android.text.InputType.TYPE_CLASS_NUMBER);
        button(box,"Selecionar CSV de mercado",v->pick(CSV,"text/*"));
        button(box,"Testar exemplo sintético (4 candles)",v->example());
        button(box,"Carregar 1200 candles fictícios para backtest",v->largeExample());
        result=text("Nenhum arquivo importado",15);box.addView(result);
        button(box,"Compartilhar JSON dos candles",v->share(csvReport,"Relatório de candles"));
        chart=new CandleChart(this);box.addView(chart,new LinearLayout.LayoutParams(-1,dp(245)));
        box.addView(text("2. Strategy Engine — simulação offline",20));
        box.addView(text("Seis estratégias fixas; referência 70% e avaliação cronológica 30%. Mínimo 200 candles; cada segmento tem aquecimento de 60. Capital fictício 1000 por cenário. O modelo de pagamento e o linear são hipóteses, não taxas da IQ Option. Sem operações reais ou demo.",14));
        payout=field(box,"Pagamento hipotético por acerto (%)","80",android.text.InputType.TYPE_CLASS_NUMBER|android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL);
        fee=field(box,"Custo hipotético sobre stake (%)","0",android.text.InputType.TYPE_CLASS_NUMBER|android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL);
        bps=field(box,"Custo linear ida e volta (bps)","10",android.text.InputType.TYPE_CLASS_NUMBER|android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL);
        button(box,"Executar 6 estratégias e estudo G0/G1/G2",v->backtest());
        studyResult=text("Nenhuma simulação executada",15);box.addView(studyResult);
        button(box,"Compartilhar JSON do backtest",v->share(studyReport,"Relatório de backtest"));
        box.addView(text("3. Referência visual manual",20));
        box.addView(text("Selecione somente uma imagem já recortada do gráfico, sem saldo, conta, nome ou dados pessoais. A imagem será exibida localmente, não interpretada automaticamente, salva ou exportada pelo DT. Você pode transcrever uma cotação para teste.",14));
        button(box,"Escolher imagem recortada (opcional)",v->pick(IMAGE,"image/*"));
        preview=new ImageView(this);preview.setAdjustViewBounds(true);preview.setMaxHeight(dp(280));box.addView(preview,new LinearLayout.LayoutParams(-1,-2));
        button(box,"Remover imagem da tela",v->clearImage());
        time=field(box,"Horário UTC da cotação (AAAA-MM-DDTHH:MM:SSZ)","",android.text.InputType.TYPE_CLASS_TEXT);
        price=field(box,"Cotação transcrita (ponto decimal)","",android.text.InputType.TYPE_CLASS_NUMBER|android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL);
        button(box,"Registrar observação manual",v->recordManual());
        manualResult=text("Nenhuma observação manual registrada",15);box.addView(manualResult);
        button(box,"Compartilhar JSON da observação",v->share(manualReport,"Observação manual"));
        button(box,"Voltar ao diagnóstico",v->finish());
        setContentView(s);
    }
    private String instrument(){
        String a=Vision.value("ATIVO",asset.getText());
        if(a.isEmpty())throw new IllegalArgumentException("Ativo não reconhecido. Use um símbolo como EUR/USD, XAU ou BTC.");
        return a;
    }
    private void pick(int request,String type){
        if(loading)return;
        Intent i=new Intent(Intent.ACTION_GET_CONTENT);i.setType(type);i.addCategory(Intent.CATEGORY_OPENABLE);i.putExtra(Intent.EXTRA_LOCAL_ONLY,true);
        try{startActivityForResult(i,request);}catch(Exception e){message("Seletor de arquivos indisponível.");}
    }
    private void example(){
        if(loading)return;
        resetSeries();result.setText("Validando exemplo fictício...");
        try{showSeries(CandleCsv.parse(new ByteArrayInputStream(CandleCsv.EXAMPLE.getBytes(StandardCharsets.UTF_8)),60),"EUR/USD","Forex",true);}
        catch(Exception e){result.setText("Falha no exemplo sintético.");}
    }
    @Override protected void onActivityResult(int request,int status,Intent data){
        super.onActivityResult(request,status,data);
        if(status!=RESULT_OK||data==null||data.getData()==null||loading)return;
        Uri u=data.getData();if(!"content".equals(u.getScheme())){message("Arquivo local indisponível.");return;}
        if(request==CSV){
            final String symbol,mod;final int seconds;
            resetSeries();
            try{symbol=instrument();mod=String.valueOf(mode.getSelectedItem());seconds=Integer.parseInt(period.getText().toString().trim());if(seconds<1||seconds>86400)throw new IllegalArgumentException("Intervalo inválido");}
            catch(Exception e){result.setText("Confira ativo e intervalo (1 a 86400 segundos).");return;}
            loading=true;result.setText("Validando CSV local...");
            new Thread(()->{
                try(InputStream in=getContentResolver().openInputStream(u)){
                    CandleCsv.Series series=CandleCsv.parse(in,seconds);
                    runOnUiThread(()->{if(isDestroyed()||isFinishing())return;loading=false;try{showSeries(series,symbol,mod,false);}catch(JSONException e){result.setText("Não foi possível gerar o relatório.");}});
                }catch(Exception e){
                    String error=e instanceof IOException&&e.getMessage()!=null&&e.getMessage().matches("^(Linha [0-9]+: .*|CSV deve usar UTF-8|Cabeçalho esperado: .*|Limite de 5000 candles|São necessários pelo menos dois candles|Arquivo excede o limite|Arquivo indisponível)$")?e.getMessage():"Não foi possível importar o arquivo.";
                    runOnUiThread(()->{if(isDestroyed()||isFinishing())return;loading=false;result.setText("Importação rejeitada: "+error);});
                }
            },"dt-csv").start();
        }else if(request==IMAGE){
            loading=true;clearImage();
            new Thread(()->{
                Bitmap b=null;
                try(InputStream in=getContentResolver().openInputStream(u)){
                    byte[] bytes=CandleCsv.bytes(in,8*1024*1024);
                    BitmapFactory.Options opts=new BitmapFactory.Options();opts.inJustDecodeBounds=true;BitmapFactory.decodeByteArray(bytes,0,bytes.length,opts);
                    if(opts.outWidth<=0||opts.outHeight<=0||opts.outWidth>12000||opts.outHeight>12000)throw new IOException();
                    int sample=1;while(Math.max(opts.outWidth,opts.outHeight)/sample>1600)sample*=2;
                    opts.inSampleSize=sample;opts.inJustDecodeBounds=false;b=BitmapFactory.decodeByteArray(bytes,0,bytes.length,opts);
                }catch(Exception ignored){}
                final Bitmap loaded=b;runOnUiThread(()->{
                    if(isDestroyed()||isFinishing()){if(loaded!=null)loaded.recycle();return;}
                    loading=false;if(loaded==null){message("Imagem inválida ou maior que 8 MiB.");return;}
                    clearImage();image=loaded;preview.setImageBitmap(image);
                });
            },"dt-image").start();
        }
    }
    private JSONObject base(String source,String symbol,String mod) throws JSONException{
        JSONObject j=new JSONObject();j.put("app","DT "+AppVersion.name()+" - Laboratório offline");j.put("origem",source);
        j.put("ativo_declarado",symbol);j.put("modalidade_declarada",mod);j.put("dados_corretora_verificados",false);
        j.put("conta_demo_confirmada",false);j.put("ordens_enviadas",0);return j;
    }
    private void showSeries(CandleCsv.Series series,String symbol,String mod,boolean synthetic) throws JSONException{
        JSONObject j=base(synthetic?"EXEMPLO_SINTETICO":"CSV_EXTERNO_NAO_VERIFICADO",symbol,mod);
        j.put("intervalo_segundos",series.seconds);j.put("candles_validos_estrutura",series.rows.size());
        j.put("lacunas",series.gapCount);j.put("intervalos_ausentes",series.missing);j.put("continuidade_estrutural",series.gapCount==0);
        j.put("nota","Estrutura OHLC e ordem temporal validadas; não confirma a origem, o ativo, a modalidade, a integridade do mercado ou a completude do candle. Lacunas podem incluir sessões fechadas.");
        JSONArray arr=new JSONArray();
        for(CandleCsv.Candle c:series.rows){JSONObject row=new JSONObject();row.put("timestamp",c.time.toString());row.put("open",c.o.toPlainString());row.put("high",c.h.toPlainString());row.put("low",c.l.toPlainString());row.put("close",c.c.toPlainString());arr.put(row);}
        j.put("candles",arr);csvReport=j.toString(2);
        currentSeries=series;seriesSymbol=symbol;seriesMode=mod;seriesSynthetic=synthetic;studyReport="";studyResult.setText("Série pronta. Execute o backtest se houver pelo menos 200 candles.");chart.setSeries(series);
        result.setText((synthetic?"EXEMPLO FICTÍCIO, não é mercado real":"CSV externo - origem não verificada")+"\nAtivo declarado: "+symbol+" | "+mod+"\nCandles estruturalmente válidos: "+series.rows.size()+"\nIntervalo: "+series.seconds+" s | Lacunas: "+series.gapCount+" | Intervalos ausentes: "+series.missing+"\nInício UTC: "+series.rows.get(0).time+"\nFim UTC: "+series.rows.get(series.rows.size()-1).time+"\n"+(series.gapCount==0?"Série regular no intervalo informado.":"Série descontínua; não preencher lacunas artificialmente."));
    }
    private void resetSeries(){
        currentSeries=null;csvReport=studyReport="";seriesSymbol=seriesMode="";chart.setSeries(null);studyResult.setText("Nenhuma simulação executada");
    }
    private void largeExample(){
        if(loading)return;resetSeries();loading=true;result.setText("Gerando dados fictícios...");
        new Thread(()->{
            try{
                CandleCsv.Series s=CandleCsv.parse(new ByteArrayInputStream(StrategyEngine.synthetic().getBytes(StandardCharsets.UTF_8)),60);
                runOnUiThread(()->{if(isDestroyed()||isFinishing())return;loading=false;try{showSeries(s,"EUR/USD","Forex",true);}catch(JSONException e){result.setText("Falha ao gerar relatório.");}});
            }catch(Exception e){runOnUiThread(()->{if(isDestroyed()||isFinishing())return;loading=false;result.setText("Falha no exemplo fictício.");});}
        },"dt-synthetic").start();
    }
    private void backtest(){
        if(loading)return;
        studyReport="";
        final CandleCsv.Series data=currentSeries;
        if(data==null||data.rows.size()<StrategyEngine.MIN_ROWS){studyResult.setText("Importe pelo menos 200 candles ou carregue o exemplo de 1200 candles fictícios.");return;}
        final StrategyEngine.Config config;
        try{config=new StrategyEngine.Config(Double.parseDouble(payout.getText().toString().trim().replace(',','.')),Double.parseDouble(fee.getText().toString().trim().replace(',','.')),Double.parseDouble(bps.getText().toString().trim().replace(',','.')));}
        catch(Exception e){studyResult.setText("Parâmetros inválidos: pagamento 10-100%, taxa 0-5%, custo 0-100 bps.");return;}
        final String symbol=seriesSymbol,mod=seriesMode;final boolean synthetic=seriesSynthetic;
        loading=true;studyResult.setText("Simulando cenários offline...");
        new Thread(()->{
            try{
                StrategyEngine.Study study=StrategyEngine.evaluate(data,config);
                String json=StrategyReport.make(data,study,config,symbol,mod,synthetic).toString(2),summary=StrategyReport.summary(study,synthetic);
                runOnUiThread(()->{if(isDestroyed()||isFinishing())return;loading=false;studyReport=json;studyResult.setText(summary);});
            }catch(Exception e){runOnUiThread(()->{if(isDestroyed()||isFinishing())return;loading=false;studyResult.setText("Não foi possível executar a simulação.");});}
        },"dt-backtest").start();
    }
    private void recordManual(){
        manualReport="";
        try{
            String symbol=instrument(),mod=String.valueOf(mode.getSelectedItem());
            Instant when=CandleCsv.timestamp(time.getText().toString().trim());
            BigDecimal p=CandleCsv.price(price.getText().toString().trim());
            JSONObject j=base("TRANSCRICAO_MANUAL_NAO_VERIFICADA",symbol,mod);
            j.put("timestamp_declarado",when.toString());j.put("cotacao_declarada",p.toPlainString());j.put("imagem_exportada",false);
            j.put("nota","Cotação isolada informada pelo usuário; não é candle nem leitura automática.");
            manualReport=j.toString(2);manualResult.setText("Observação registrada: "+symbol+" • "+p.toPlainString()+"\n"+when+" UTC\nTranscrição não verificada.");
        }catch(Exception e){manualResult.setText("Confira o ativo, o horário UTC e a cotação positiva com ponto decimal.");}
    }
    private void share(String json,String title){
        if(loading||json.isEmpty()){message("Gere o relatório antes de compartilhar.");return;}
        new AlertDialog.Builder(this).setTitle(title).setMessage("Compartilhar somente os valores estruturados deste relatório? Nenhuma imagem será anexada. Escolha o destinatário.").setNegativeButton("Cancelar",null).setPositiveButton("Compartilhar",(d,w)->{
            try{
                Uri u=ReportProvider.create(this,json);Intent send=new Intent(Intent.ACTION_SEND).setType("application/json");
                send.putExtra(Intent.EXTRA_STREAM,u);send.setClipData(ClipData.newRawUri("DT_IQ_DIAGNOSTICO.json",u));send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                Intent c=Intent.createChooser(send,title);c.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);startActivity(c);
            }catch(Exception e){message("Não foi possível compartilhar.");}
        }).show();
    }
    private void message(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
    private void clearImage(){preview.setImageDrawable(null);if(image!=null){image.recycle();image=null;}}
    @Override protected void onDestroy(){clearImage();csvReport=manualReport=studyReport="";currentSeries=null;super.onDestroy();}
}
