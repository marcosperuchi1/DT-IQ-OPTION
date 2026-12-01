package br.dt.iqdemo;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.media.projection.MediaProjectionManager;
import android.os.*;
import android.view.View;
import android.widget.*;

public final class ProjectionActivity extends Activity {
    private static final int PICK=841;
    private EditText asset,period,left,top,right,bottom;
    private Spinner mode,variant;
    private CheckBox consent;
    private TextView status;
    private Intent request;
    private boolean pending;
    private int dp(int n){return (int)(n*getResources().getDisplayMetrics().density+.5f);}
    private void text(LinearLayout p,String s,int size){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setPadding(0,dp(7),0,dp(7));p.addView(t);}
    private EditText field(LinearLayout p,String name,String value,boolean number){
        text(p,name,14);EditText e=new EditText(this);e.setSingleLine();e.setSaveEnabled(false);e.setInputType(number?android.text.InputType.TYPE_CLASS_NUMBER:android.text.InputType.TYPE_CLASS_TEXT);e.setText(value);p.addView(e);return e;
    }
    private Spinner spinner(LinearLayout p,String label,String[] choices){text(p,label,14);Spinner s=new Spinner(this);ArrayAdapter<String> a=new ArrayAdapter<>(this,android.R.layout.simple_spinner_item,choices);a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);s.setAdapter(a);p.addView(s);return s;}
    private void button(LinearLayout p,String title,View.OnClickListener listener){Button b=new Button(this);b.setAllCaps(false);b.setText(title);b.setOnClickListener(listener);p.addView(b);}
    @Override public void onCreate(Bundle state){
        super.onCreate(state);State.stopIfActive("Observação encerrada antes de compartilhar janela");
        ScrollView scroll=new ScrollView(this);LinearLayout p=new LinearLayout(this);p.setOrientation(LinearLayout.VERTICAL);p.setPadding(dp(22),dp(48),dp(22),dp(30));scroll.addView(p);
        text(p,"Compartilhar janela • V0.8.4",24);
        text(p,"Experimento Android 17 (API 37) ou superior. Abra antes a IQ Option na conta de prática. Deixe apenas um ativo aberto, em gráfico de velas coloridas, com listas e menus fechados. Não use conta real, formulários de depósito, credenciais ou outras telas privadas.",16);
        text(p,"Na caixa do Android escolha exclusivamente a janela da IQ Option indicada abaixo. Se aparecer captura da tela inteira, cancele. Não será solicitado áudio. A janela escolhida pode passar temporariamente pela memória do Android; o DT só lê pixels do recorte em quadros aceitos. Nenhuma gravação de imagem ou envio automático.",15);
        variant=spinner(p,"Aplicativo que será compartilhado",new String[]{"IQ Option (aplicativo principal)","IQ Option (Trading Online)"});
        asset=field(p,"Único ativo aberto (declarado)","EUR/USD",false);
        mode=spinner(p,"Modalidade declarada",new String[]{"Forex","Digital","Blitz","Binária","Commodities","Perpétuo","CFD"});
        period=field(p,"Intervalo declarado do candle (segundos)","60",true);
        text(p,"Recorte percentual da janela inteira. Padrão vertical experimental; ajuste ao seu gráfico sem saldo, cabeçalho, botões ou outros dados privados.",14);
        left=field(p,"Esquerda (%)","6",true);top=field(p,"Superior (%)","25",true);right=field(p,"Direita (%)","80",true);bottom=field(p,"Inferior (%)","65",true);
        button(p,"Preset horizontal (3 / 25 / 63 / 85)",v->{left.setText("3");top.setText("25");right.setText("63");bottom.setText("85");});
        consent=new CheckBox(this);consent.setText("Confirmo que escolhi a conta de prática e autorizo uma sessão local de até 45 segundos, até 8 quadros, somente da janela escolhida. Se o DT não identificar contexto compatível, deverá parar ou não ler pixels. Não autorizo ordens.");p.addView(consent);
        button(p,"Solicitar compartilhamento ao Android",v->choose());
        status=new TextView(this);status.setTextSize(15);p.addView(status);
        button(p,"Cancelar / voltar",v->{pending=false;request=null;finish();});setContentView(scroll);
        if(state!=null)status.setText("Sessão anterior não restaurada. É necessária nova autorização.");
    }
    private void choose(){
        if(pending)return;
        if(Build.VERSION.SDK_INT<37){status.setText("Este modo exige API 37 para limitar a escolha a um aplicativo. Sem captura alternativa.");return;}
        if(!State.connected){status.setText("O serviço DT deve estar conectado para validar a janela e a indicação de prática.");return;}
        if(!LiveVision.room()){status.setText("Limite de sessões atingido; exporte e apague as anteriores.");return;}
        NotificationManager nm=getSystemService(NotificationManager.class);
        if(checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=PackageManager.PERMISSION_GRANTED||nm==null||!nm.areNotificationsEnabled()){status.setText("Permita notificações pelo botão do DT antes de compartilhar.");return;}
        if(!consent.isChecked()){status.setText("Marque a autorização temporária.");return;}
        String symbol=Vision.value("ATIVO",asset.getText().toString()),m=String.valueOf(mode.getSelectedItem());
        String pkg=variant.getSelectedItemPosition()==0?"com.iqoption":"com.iqoption.twa";
        try{
            int s=Integer.parseInt(period.getText().toString().trim()),l=Integer.parseInt(left.getText().toString().trim()),t=Integer.parseInt(top.getText().toString().trim()),r=Integer.parseInt(right.getText().toString().trim()),b=Integer.parseInt(bottom.getText().toString().trim());
            if(symbol.isEmpty()||s<1||s>3600||!ChartPixels.validCrop(l,t,r,b))throw new IllegalArgumentException();
            if(getPackageManager().getLaunchIntentForPackage(pkg)==null){status.setText("Aplicativo indicado não está instalado.");return;}
            request=new Intent(this,WindowProjectionService.class).putExtra("pkg",pkg).putExtra("asset",symbol).putExtra("mode",m).putExtra("period",s).putExtra("crop",new int[]{l,t,r,b});
        }catch(Exception e){status.setText("Confira ativo reconhecível, intervalo e recorte interno.");return;}
        try{
            Intent i=AppOnlyProjection.intent(getSystemService(MediaProjectionManager.class));
            pending=true;startActivityForResult(i,PICK);
        }catch(Exception|LinkageError e){pending=false;request=null;status.setText("A seleção exclusiva de aplicativo não está disponível neste Android. Nenhuma captura iniciada.");}
    }
    @Override protected void onActivityResult(int req,int code,Intent data){
        super.onActivityResult(req,code,data);
        if(req!=PICK)return;
        Intent start=request;request=null;boolean authorized=pending;pending=false;
        if(!authorized||start==null||code!=RESULT_OK||data==null){status.setText("Compartilhamento cancelado ou não autorizado.");return;}
        String pkg=start.getStringExtra("pkg");Intent launch=getPackageManager().getLaunchIntentForPackage(pkg);
        if(!State.connected||launch==null){status.setText("Janela ou serviço indisponível.");return;}
        try{
            start.putExtra("resultCode",code).putExtra("permission",data);
            startForegroundService(start);
            startActivity(launch);finish();
        }catch(Exception e){stopService(new Intent(this,WindowProjectionService.class));State.stopIfActive("Falha ao iniciar compartilhamento");status.setText("Não foi possível iniciar o compartilhamento.");}
    }
}
