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
import java.util.*;
import org.json.*;

// Local, explicitly selected screenshots only. No automatic acquisition, OCR, trading,
// or communication with the IQ Option or FXCM network modules.
public final class ChartImageActivity extends Activity {
    private static final int PICK=683;
    private Bitmap image;
    private boolean loading;
    private EditText left,top,right,bottom;
    private TextView info;
    private ImageView original;
    private GeometryView geometry;
    private String report="";
    private int dp(int n){return (int)(n*getResources().getDisplayMetrics().density+.5f);}
    private TextView text(String s,int size){TextView v=new TextView(this);v.setText(s);v.setTextSize(size);v.setPadding(0,dp(6),0,dp(6));return v;}
    private void button(LinearLayout p,String title,View.OnClickListener cb){Button b=new Button(this);b.setAllCaps(false);b.setText(title);b.setOnClickListener(cb);p.addView(b);}
    private EditText field(LinearLayout p,String title,String initial){p.addView(text(title,14));EditText e=new EditText(this);e.setSingleLine();e.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);e.setSaveEnabled(false);e.setText(initial);p.addView(e);return e;}
    @Override protected void onCreate(Bundle b){
        super.onCreate(b);State.stopIfActive("Observação encerrada antes do laboratório visual");
        ScrollView scroll=new ScrollView(this);LinearLayout box=new LinearLayout(this);box.setOrientation(LinearLayout.VERTICAL);box.setPadding(dp(20),dp(42),dp(20),dp(30));scroll.addView(box);
        box.addView(text("Laboratório visual • V0.8.1",24));
        box.addView(text("Escolha um print que você obteve normalmente, já recortado para mostrar o gráfico sem saldo, conta, nome ou dados pessoais. Apenas processamento local. Se a captura original estiver bloqueada, respeite o bloqueio. Este laboratório não acessa a tela da corretora.",15));
        button(box,"Escolher print do gráfico",v->pick());
        original=new ImageView(this);original.setAdjustViewBounds(true);original.setMaxHeight(dp(250));box.addView(original,new LinearLayout.LayoutParams(-1,-2));
        box.addView(text("Região de análise (% da imagem selecionada)",18));
        box.addView(text("Exclua indicadores laterais, eixos e botões. O preset horizontal reproduz o recorte percentual testado na amostra de referência; ajuste conforme sua imagem. Não é uma calibração de preços.",14));
        left=field(box,"Esquerda","3");top=field(box,"Superior","25");right=field(box,"Direita","63");bottom=field(box,"Inferior","85");
        button(box,"Preset horizontal (3 / 25 / 63 / 85)",v->setCrop(3,25,63,85));
        button(box,"Usar toda a imagem já recortada",v->setCrop(0,0,100,100));
        button(box,"Reconhecer formas de candles",v->analyze());
        info=text("Nenhuma imagem analisada.",16);box.addView(info);
        box.addView(text("Reconstrução geométrica — sem preços",18));geometry=new GeometryView(this);box.addView(geometry,new LinearLayout.LayoutParams(-1,dp(220)));
        button(box,"Compartilhar JSON visual local",v->share());
        button(box,"Apagar imagem e resultados",v->{if(!loading){clear();info.setText("Imagem e resultado removidos da memória do DT.");}});
        button(box,"Voltar",v->finish());
        setContentView(scroll);
    }
    private void setCrop(int l,int t,int r,int b){if(loading)return;left.setText(""+l);top.setText(""+t);right.setText(""+r);bottom.setText(""+b);}
    private void pick(){
        if(loading)return;
        new AlertDialog.Builder(this).setTitle("Selecionar imagem local").setMessage("Confirme que você tem autorização de uso desta imagem e que ela já exclui informações pessoais. Nenhuma imagem será salva ou enviada pelo DT. O resultado contém apenas formas geométricas candidatas.")
            .setNegativeButton("Cancelar",null).setPositiveButton("Escolher",(d,w)->{
                Intent i=new Intent(Intent.ACTION_GET_CONTENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_LOCAL_ONLY,true);
                try{startActivityForResult(i,PICK);}catch(Exception e){info.setText("Seletor de imagens indisponível.");}
            }).show();
    }
    @Override protected void onActivityResult(int req,int code,Intent data){
        super.onActivityResult(req,code,data);
        if(req!=PICK||code!=RESULT_OK||data==null||data.getData()==null||loading)return;
        Uri uri=data.getData();if(!"content".equals(uri.getScheme())){info.setText("Imagem local indisponível.");return;}
        clear();loading=true;info.setText("Lendo imagem selecionada...");
        new Thread(()->{
            Bitmap b=null;byte[] bytes=null;
            try(InputStream in=getContentResolver().openInputStream(uri)){
                bytes=CandleCsv.bytes(in,8*1024*1024);
                BitmapFactory.Options o=new BitmapFactory.Options();o.inJustDecodeBounds=true;BitmapFactory.decodeByteArray(bytes,0,bytes.length,o);
                if(o.outWidth<96||o.outHeight<80||o.outWidth>12000||o.outHeight>12000)throw new IOException();
                int sample=1;while(Math.max(o.outWidth,o.outHeight)/sample>1600)sample*=2;
                o.inSampleSize=sample;o.inJustDecodeBounds=false;o.inPreferredConfig=Bitmap.Config.ARGB_8888;
                b=BitmapFactory.decodeByteArray(bytes,0,bytes.length,o);
            }catch(Exception|OutOfMemoryError ignored){}finally{if(bytes!=null)Arrays.fill(bytes,(byte)0);}
            final Bitmap loaded=b;
            runOnUiThread(()->{
                if(isDestroyed()||isFinishing()){if(loaded!=null)loaded.recycle();return;}
                loading=false;
                if(loaded==null){info.setText("Imagem inválida, incompatível ou acima de 8 MiB.");return;}
                image=loaded;original.setImageBitmap(image);
                if(image.getWidth()>image.getHeight())setCrop(3,25,63,85);else setCrop(6,25,80,65);
                info.setText("Imagem carregada ("+image.getWidth()+" × "+image.getHeight()+"). Confira a região e pressione Reconhecer formas de candles.");
            });
        },"dt-local-chart-image").start();
    }
    private void analyze(){
        if(loading)return;report="";geometry.set(null);
        if(image==null){info.setText("Escolha primeiro um print do gráfico.");return;}
        int l,t,r,b;
        try{
            l=Integer.parseInt(left.getText().toString().trim());t=Integer.parseInt(top.getText().toString().trim());r=Integer.parseInt(right.getText().toString().trim());b=Integer.parseInt(bottom.getText().toString().trim());
            if(!ChartPixels.validImportedCrop(l,t,r,b))throw new IllegalArgumentException();
        }catch(Exception e){info.setText("Use percentuais de 0 a 100, com largura e altura de pelo menos 10%.");return;}
        int width=image.getWidth(),height=image.getHeight(),x0=width*l/100,y0=height*t/100,cw=width*r/100-x0,ch=height*b/100-y0;
        double scale=Math.min(1,Math.min((double)ChartPixels.MAX_W/cw,(double)ChartPixels.MAX_H/ch));int w=(int)(cw*scale),h=(int)(ch*scale);
        if(w<96||h<80){info.setText("Região pequena demais. Aumente o recorte.");return;}
        // Bounded processing on activity thread; only <=640*480 pixels enter the recognizer.
        int[] p=new int[w*h],row=new int[cw];
        try{
            for(int y=0;y<h;y++){
                image.getPixels(row,0,cw,x0,y0+y*ch/h,cw,1);
                for(int x=0;x<w;x++)p[y*w+x]=row[x*cw/w];
            }
            ChartPixels.Result result=ChartPixels.analyze(p,w,h);
            JSONObject j=new JSONObject();j.put("app","DT 0.8.1 - Laboratório visual");j.put("origem","IMAGEM_LOCAL_SELECIONADA_NAO_VERIFICADA");
            j.put("nota","Reconhecimento geométrico experimental. O ativo, o horário, a conta e a escala não foram verificados. Componentes podem ser indicadores ou controles. Não são preços OHLC. Não executa backtest ou ordens.");
            j.put("precos_confirmados",false);j.put("ohlc_confirmados",false);j.put("conta_demo_confirmada",false);j.put("ordens_enviadas",0);j.put("imagens_exportadas",0);
            j.put("largura_imagem_decodificada",width);j.put("altura_imagem_decodificada",height);j.put("regiao_percentual_ltrb",new JSONArray(new int[]{l,t,r,b}));
            j.put("largura_amostra_px",result.width);j.put("altura_amostra_px",result.height);j.put("resultado",result.reason);j.put("padrao_geometrico_candidato",result.pattern);
            j.put("componentes_coloridos",result.components);j.put("corpos_verdes_candidatos",result.green);j.put("corpos_vermelhos_candidatos",result.red);
            JSONArray forms=new JSONArray();
            if(result.pattern)for(ChartPixels.Body body:result.bodies){
                JSONObject q=new JSONObject();q.put("cor",body.color==2?"VERDE":"VERMELHO");
                q.put("x_relativo_0_1000",LiveVision.norm((body.left+body.right)/2,w));
                q.put("extremo_superior_y",LiveVision.norm(body.top,h));q.put("extremo_inferior_y",LiveVision.norm(body.bottom,h));
                q.put("corpo_superior_y",LiveVision.norm(body.bodyTop,h));q.put("corpo_inferior_y",LiveVision.norm(body.bodyBottom,h));forms.put(q);
            }
            j.put("formas_normalizadas_candidatas",forms);report=j.toString(2);geometry.set(result);
            info.setText(result.reason+"\nFormas candidatas: "+result.green+" verdes, "+result.red+" vermelhas.\n"+(result.pattern?"Padrão geométrico encontrado. Confira visualmente a reconstrução.":"Padrão não aceito. Ajuste a região ou escolha um gráfico de velas.")+"\nNão são candles OHLC confirmados.");
        }catch(RuntimeException|JSONException|OutOfMemoryError e){report="";geometry.set(null);info.setText("Não foi possível analisar esta região.");}
        finally{Arrays.fill(p,0);Arrays.fill(row,0);}
    }
    private void share(){
        if(loading||report.isEmpty()){info.setText("Gere o resultado antes de compartilhar.");return;}
        final String json=report;
        new AlertDialog.Builder(this).setTitle("Compartilhar geometria").setMessage("O relatório contém somente formas geométricas candidatas, sem a imagem, sem preços ou dados de conta. Escolha o destinatário.")
            .setNegativeButton("Cancelar",null).setPositiveButton("Compartilhar",(d,z)->{
                try{Uri u=ReportProvider.create(this,json);Intent i=new Intent(Intent.ACTION_SEND).setType("application/json");i.putExtra(Intent.EXTRA_STREAM,u);i.setClipData(ClipData.newRawUri("DT_IQ_DIAGNOSTICO.json",u));i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);Intent c=Intent.createChooser(i,"Compartilhar resultado visual");c.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);startActivity(c);}
                catch(Exception e){info.setText("Não foi possível compartilhar.");}
            }).show();
    }
    private void clear(){report="";if(original!=null)original.setImageDrawable(null);if(image!=null){image.recycle();image=null;}if(geometry!=null)geometry.set(null);}
    @Override protected void onDestroy(){clear();super.onDestroy();}
    private static final class GeometryView extends View{
        private ChartPixels.Result data;private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        GeometryView(Context c){super(c);setContentDescription("Reconstrução geométrica das formas de candles candidatas, sem escala de preço.");}
        void set(ChartPixels.Result result){data=result;invalidate();}
        @Override protected void onDraw(Canvas canvas){
            super.onDraw(canvas);canvas.drawColor(Color.rgb(23,35,46));
            if(data==null||!data.pattern)return;
            float margin=8*getResources().getDisplayMetrics().density,w=getWidth()-2*margin,h=getHeight()-2*margin;
            if(w<=0||h<=0)return;
            // Preserve the aspect ratio and spacing of the accepted sample.
            float scale=Math.min(w/data.width,h/data.height),x0=(getWidth()-scale*data.width)/2f,y0=(getHeight()-scale*data.height)/2f;
            for(ChartPixels.Body b:data.bodies){
                p.setColor(b.color==2?Color.rgb(44,186,119):Color.rgb(219,85,70));
                p.setStrokeWidth(Math.max(1,scale));float x=x0+(float)b.center()*scale;
                canvas.drawLine(x,y0+b.top*scale,x,y0+b.bottom*scale,p);
                canvas.drawRect(x0+b.left*scale,y0+b.bodyTop*scale,x0+(b.right+1)*scale,y0+(b.bodyBottom+1)*scale,p);
            }
        }
    }
}
