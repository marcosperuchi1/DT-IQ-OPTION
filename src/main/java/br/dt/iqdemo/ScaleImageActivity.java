package br.dt.iqdemo;
import android.app.*;
import android.content.*;
import android.graphics.*;
import android.net.Uri;
import android.os.Bundle;
import android.widget.*;
import org.json.*;
import java.io.*;
import java.util.*;

// Isolated local-image experiment; no service or external app interaction.
public final class ScaleImageActivity extends Activity {
    private TextView result;
    private Button share,choose;
    private String report="";
    private boolean busy=false;
    private static final int PICK=621;
    private int dp(int n){return (int)(n*getResources().getDisplayMetrics().density+.5f);}
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        ScrollView scroll=new ScrollView(this);LinearLayout p=new LinearLayout(this);
        p.setOrientation(LinearLayout.VERTICAL);p.setPadding(dp(20),dp(40),dp(20),dp(24));scroll.addView(p);
        TextView title=new TextView(this);title.setTextSize(23);title.setText("Diagnóstico visual da escala");p.addView(title);
        TextView note=new TextView(this);note.setText("Escolha somente uma imagem recortada da faixa horizontal das escalas (ex.: 1D, 18H, 3H, 1H, 30m). Exclua gráfico, saldo e demais controles. O DT compara formas de rótulos em memória; não usa câmera, captura de janela, gestos ou ordens. Resultados são candidatos, não confirmam seleção. Nenhuma imagem será salva ou enviada.");note.setTextSize(16);p.addView(note);
        choose=new Button(this);choose.setText("Selecionar imagem recortada");p.addView(choose);
        choose.setOnClickListener(v->{
            if(busy)return;
            try{Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.addCategory(Intent.CATEGORY_OPENABLE);i.setType("image/*");startActivityForResult(i,PICK);}
            catch(RuntimeException e){result.setText("Seletor de imagens indisponível.");}
        });
        result=new TextView(this);result.setTextSize(15);result.setText("Nenhuma imagem selecionada.");result.setTextIsSelectable(true);p.addView(result);
        share=new Button(this);share.setText("Compartilhar apenas resultado JSON");share.setEnabled(false);p.addView(share);share.setOnClickListener(v->share());
        Button back=new Button(this);back.setText("Voltar");back.setOnClickListener(v->finish());p.addView(back);setContentView(scroll);
    }
    static List<ScaleStripPixels.Template> templates(){
        ArrayList<ScaleStripPixels.Template> out=new ArrayList<>();
        Bitmap mask=Bitmap.createBitmap(112,48,Bitmap.Config.ARGB_8888);
        try{
            Canvas canvas=new Canvas(mask);Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.SUBPIXEL_TEXT_FLAG);
            paint.setColor(Color.WHITE);
            int[] data=new int[112*48];float[] values=new float[data.length];
            for(String family:new String[]{"sans-serif","sans-serif-medium","sans-serif-condensed"}){
                paint.setTypeface(Typeface.create(family,Typeface.NORMAL));
                for(int size:new int[]{11,12,13,14,16,18,22,28}){
                    paint.setTextSize(size);
                    for(String label:ScaleStripPixels.LABELS){
                        mask.eraseColor(Color.BLACK);canvas.drawText(label,4,34,paint);
                        mask.getPixels(data,0,112,0,0,112,48);
                        for(int i=0;i<data.length;i++)values[i]=data[i]&255;
                        ScaleStripPixels.Shape shape=ScaleStripPixels.shape(values,112,48);
                        if(shape!=null)out.add(new ScaleStripPixels.Template(label,shape));
                    }
                }
            }
            Arrays.fill(data,0);Arrays.fill(values,0);return out;
        }finally{mask.eraseColor(Color.BLACK);mask.recycle();}
    }
    @Override protected void onActivityResult(int request,int code,Intent data){
        super.onActivityResult(request,code,data);
        if(request!=PICK||code!=RESULT_OK||data==null||data.getData()==null||busy)return;
        Uri uri=data.getData();if(!"content".equals(uri.getScheme())){result.setText("Imagem local não reconhecida.");return;}
        busy=true;report="";share.setEnabled(false);choose.setEnabled(false);result.setText("Analisando somente o recorte escolhido...");
        new Thread(()->{
            String output="",message;
            Bitmap b=null;int[] pixels=null;
            try{
                BitmapFactory.Options bounds=new BitmapFactory.Options();bounds.inJustDecodeBounds=true;
                try(InputStream in=getContentResolver().openInputStream(uri)){if(in==null)throw new IOException();BitmapFactory.decodeStream(in,null,bounds);}
                if(!ScaleStripPixels.cropSize(bounds.outWidth,bounds.outHeight))throw new IllegalArgumentException();
                BitmapFactory.Options opts=new BitmapFactory.Options();opts.inPreferredConfig=Bitmap.Config.ARGB_8888;opts.inScaled=false;
                try(InputStream in=getContentResolver().openInputStream(uri)){if(in==null)throw new IOException();b=BitmapFactory.decodeStream(in,null,opts);}
                if(b==null||b.getWidth()!=bounds.outWidth||b.getHeight()!=bounds.outHeight)throw new IllegalArgumentException();
                pixels=new int[b.getWidth()*b.getHeight()];b.getPixels(pixels,0,b.getWidth(),0,0,b.getWidth(),b.getHeight());
                ScaleStripPixels.Result r=ScaleStripPixels.analyze(pixels,b.getWidth(),b.getHeight(),templates());
                JSONArray labels=new JSONArray();StringBuilder summary=new StringBuilder(r.state);
                for(ScaleStripPixels.Candidate c:r.candidates){
                    labels.put(new JSONObject().put("rotulo_candidato",c.label).put("distancia_forma_0_1000",c.score)
                        .put("margem_segundo_rotulo_0_1000",c.margin).put("contraste_pico",c.brightness)
                        .put("metodo_comparacao",c.method()).put("melhor_rotulo_integral",c.wholeBest)
                        .put("segundo_rotulo_integral",c.wholeSecond).put("distancia_integral_0_1000",c.wholeScore)
                        .put("margem_integral_0_1000",c.wholeMargin).put("melhor_rotulo_por_partes",c.partBest)
                        .put("distancia_por_partes_0_1000",c.partScore).put("margem_por_partes_0_1000",c.partMargin)
                        .put("reconhecimento_por_partes_experimental",c.refined));
                    summary.append("\n").append(c.label).append(" | distância ").append(c.score).append(" | margem ").append(c.margin);
                }
                String highlighted=ScaleStripPixels.highlightCandidate(r);
                if(!highlighted.isEmpty())summary.append("\nDestaque visual candidato: ").append(highlighted);
                JSONObject j=new JSONObject().put("app","DT "+AppVersion.name()).put("schema",ScaleStripPixels.VERSION)
                    .put("origem","IMAGEM_LOCAL_ESCALA_RECORTADA").put("resultado",r.state)
                    .put("largura_recorte_px",b.getWidth()).put("altura_recorte_px",b.getHeight())
                    .put("rotulos_da_esquerda_para_direita",labels).put("destaque_visual_candidato",highlighted).put("escala_selecionada_confirmada",false)
                    .put("imagens_exportadas",0).put("ordens_enviadas",0)
                    .put("nota","Comparacao experimental com fontes Android. Para 3H/4H/5H ambiguos, compara tambem algarismo e letra quando separados; as duas classificacoes devem concordar. Registra os candidatos integrais mesmo se indefinidos. Distancias e margens nao sao probabilidades. Nenhuma coordenada de toque, imagem ou selecao confirmada.");
                output=j.toString(2);message=summary.toString();
            }catch(Exception e){message="Imagem incompatível. Recorte somente a faixa horizontal escura das escalas (120–4096 px de largura; 16–240 px de altura).";}
            finally{if(pixels!=null)Arrays.fill(pixels,0);if(b!=null){if(b.isMutable())b.eraseColor(Color.BLACK);b.recycle();}}
            final String json=output,display=message;
            runOnUiThread(()->{if(isFinishing()||isDestroyed())return;busy=false;report=json;result.setText(display);choose.setEnabled(true);share.setEnabled(!json.isEmpty());});
        },"dt-scale-local").start();
    }
    private void share(){
        if(busy||report.isEmpty())return;
        try{Uri uri=ReportProvider.create(this,report);Intent i=new Intent(Intent.ACTION_SEND);i.setType("application/json");
            i.putExtra(Intent.EXTRA_STREAM,uri);i.setClipData(ClipData.newRawUri("DT_ESCALA.json",uri));i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(i,"Compartilhar diagnóstico da faixa"));
        }catch(Exception e){result.setText("Não foi possível compartilhar o resultado.");}
    }
}
