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
    private Spinner mode,variant,duration;
    private CheckBox consent;
    private TextView status;
    private Intent request;
    private boolean pending,launchDispatched,leftAfterLaunch;
    private Intent launchAfterConsent;
    private long approvedAt;
    private String approvedPackage="";
    private long approvedLimit;
    private final ProjectionHandoff handoff=new ProjectionHandoff();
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
        text(p,"IQ Option • diagnóstico visual "+AppVersion.display(),24);
        text(p,"Experimento Android 17 (API 37) ou superior. Deixe a IQ Option na conta de prática, EUR/USD Blitz, velas de 1 minuto, expiração de 1 minuto, orientação horizontal, apenas uma aba aberta e menus fechados. Não use conta real, formulários de depósito, credenciais ou outras telas privadas.",16);
        text(p,"O teste começa automaticamente após a autorização, sem segundo toque. Permaneça na IQ Option até a notificação de encerramento. Voltar ao DT encerra a sessão.",16);
        duration=spinner(p,"Duração do diagnóstico visual experimental",new String[]{"15 segundos (verificação curta)","45 segundos","180 segundos (sessão completa)"});duration.setSelection(0);
        text(p,"Na caixa do Android escolha exclusivamente a janela da IQ Option indicada abaixo. Se aparecer captura da tela inteira, cancele. Não será solicitado áudio. A janela escolhida pode passar temporariamente pela memória do Android. Após todas as validações estruturais, o DT pode conectar uma superfície técnica por até 4 segundos sem consumir pixels, para receber os eventos de dimensões e visibilidade. Só após essas confirmações lê pixels do recorte em quadros aceitos. Nenhuma gravação de imagem ou envio automático.",15);
        variant=spinner(p,"Aplicativo que será compartilhado",new String[]{"IQ Option (aplicativo principal)","IQ Option (Trading Online)"});
        asset=field(p,"Único ativo aberto (declarado)","EUR/USD",false);
        mode=spinner(p,"Modalidade declarada",new String[]{"Blitz"});mode.setEnabled(false);asset.setEnabled(false);
        period=field(p,"Intervalo declarado do candle (segundos)","60",true);period.setEnabled(false);
        text(p,"Recorte percentual da janela inteira. Padrão horizontal experimental conforme a imagem de referência. Inclui apenas a região de formas de candles; não inclui o cabeçalho, o saldo, o painel de ordens ou os controles laterais.",14);
        left=field(p,"Esquerda (%)","8",true);top=field(p,"Superior (%)","16",true);right=field(p,"Direita (%)","68",true);bottom=field(p,"Inferior (%)","85",true);
        button(p,"Restaurar recorte horizontal (8 / 16 / 68 / 85)",v->{left.setText("8");top.setText("16");right.setText("68");bottom.setText("85");});
        text(p,"Este primeiro teste é de compatibilidade e geometria, não confirma preços OHLC e não gera sinais operacionais. Não altere ativo, conta, zoom ou período enquanto o compartilhamento estiver ativo.",14);
        consent=new CheckBox(this);consent.setText("Confirmo que escolhi a conta de prática e autorizo uma sessão local pela duração escolhida (15, 45 ou 180 segundos), até 10 quadros (intervalo mínimo de 20 s), somente da janela escolhida. Se o DT não identificar contexto compatível, deverá parar ou não ler pixels. Os botões estáticos de depósito e seleção de conta, se reconhecidos e fora do recorte, são ignorados sem interação. Não autorizo ordens.");p.addView(consent);
        button(p,"Autorizar IQ Option e iniciar automaticamente",v->choose());
        status=new TextView(this);status.setTextSize(15);p.addView(status);
        button(p,"Cancelar / voltar",v->{pending=false;request=null;launchAfterConsent=null;handoff.cancel();if(launchDispatched){State.stopIfActive("ENCERRADO_PELO_USUARIO");stopService(new Intent(this,WindowProjectionService.class));}finish();});setContentView(scroll);
        if(state!=null)status.setText("Sessão anterior não restaurada. É necessária nova autorização.");
    }
    private void choose(){
        if(pending||launchAfterConsent!=null||launchDispatched||State.active())return;
        if(Build.VERSION.SDK_INT<37){status.setText("Este modo exige API 37 para limitar a escolha a um aplicativo. Sem captura alternativa.");return;}
        if(!State.connected){status.setText("O serviço DT deve estar conectado para validar a janela e a indicação de prática.");return;}
        NotificationManager nm=getSystemService(NotificationManager.class);
        if(checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=PackageManager.PERMISSION_GRANTED||nm==null||!nm.areNotificationsEnabled()){status.setText("Permita notificações pelo botão do DT antes de compartilhar.");return;}
        if(!consent.isChecked()){status.setText("Marque a autorização temporária.");return;}
        String symbol=Vision.value("ATIVO",asset.getText().toString()),m=String.valueOf(mode.getSelectedItem());
        String pkg=variant.getSelectedItemPosition()==0?"com.iqoption":"com.iqoption.twa";
        try{
            int s=Integer.parseInt(period.getText().toString().trim()),l=Integer.parseInt(left.getText().toString().trim()),t=Integer.parseInt(top.getText().toString().trim()),r=Integer.parseInt(right.getText().toString().trim()),b=Integer.parseInt(bottom.getText().toString().trim());
            if(symbol.isEmpty()||s<1||s>3600||!ChartPixels.validCrop(l,t,r,b)||l<8||t<14||r>80||b>85)throw new IllegalArgumentException();
            if(getPackageManager().getLaunchIntentForPackage(pkg)==null){status.setText("Aplicativo indicado não está instalado.");return;}
            long limit=ProjectionChecks.sessionLimitForIndex(duration.getSelectedItemPosition());
            if(!ProjectionChecks.validSessionLimit(limit))throw new IllegalArgumentException();
            request=new Intent(this,WindowProjectionService.class).putExtra("durationMs",limit).putExtra("pkg",pkg).putExtra("asset",symbol).putExtra("mode",m).putExtra("period",s).putExtra("crop",new int[]{l,t,r,b});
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
        if(!State.connected||launch==null||State.active()){status.setText("Janela ou serviço indisponível, ou outra sessão ativa.");return;}
        approvedPackage=pkg;approvedLimit=start.getLongExtra("durationMs",0L);approvedAt=SystemClock.elapsedRealtime();
        try{
            State.clear(); // Reset only the in-memory report, not the previous saved file.
            start.putExtra("resultCode",code).putExtra("permission",data);
            // Start the authorized service immediately; it remains bounded even if the system opens IQ Option itself.
            startForegroundService(start);
            handoff.approve(approvedAt);
            launchAfterConsent=launch;
            status.setText("Autorização recebida. Iniciando diagnóstico automaticamente…");
            // Do not finish here: the parent activity stops the service when resumed.
            // onPostResume completes the single foreground launch, without another tap.
        }catch(RuntimeException e){launchFailed("FALHA_INICIO_SERVICO",e);}
    }
    @Override protected void onPostResume(){
        super.onPostResume();
        if(launchAfterConsent!=null){
            Intent launch=launchAfterConsent;launchAfterConsent=null;
            if(!handoff.consume(SystemClock.elapsedRealtime())){
                // An old result must not reopen the broker after the user returns later.
                State.stopIfActive("RETORNO_AO_DT");stopService(new Intent(this,WindowProjectionService.class));finish();return;
            }
            try{
                launchDispatched=true;
                startActivity(launch);
                status.setText("Diagnóstico solicitado. Aguarde na IQ Option; voltar ao DT encerra a sessão.");
            }catch(RuntimeException e){launchFailed("FALHA_ABERTURA_IQ_OPTION",e);}
        }else if(launchDispatched&&leftAfterLaunch){
            State.stopIfActive("RETORNO_AO_DT");
            stopService(new Intent(this,WindowProjectionService.class));finish();
        }
    }
    @Override protected void onPause(){
        if(launchDispatched)leftAfterLaunch=true;
        super.onPause();
    }
    private void launchFailed(String reason,RuntimeException e){
        launchAfterConsent=null;handoff.cancel();launchDispatched=false;
        State.stopIfActive(reason);stopService(new Intent(this,WindowProjectionService.class));
        if(LiveVision.current==null)try{IqVisualStore.saveLaunchFailure(this,approvedPackage,approvedLimit,reason,ProbeTiming.errorCategory(e));}catch(Exception ignored){}
        status.setText("Não foi possível iniciar: "+reason+". Volte ao menu e exporte o diagnóstico.");
    }
    @Override protected void onDestroy(){
        boolean abandoned=launchAfterConsent!=null;
        launchAfterConsent=null;handoff.cancel();request=null;pending=false;
        if(abandoned){State.stopIfActive("TRANSICAO_INTERROMPIDA");stopService(new Intent(this,WindowProjectionService.class));}
        // No automatic restart or token retention on destruction.
        if(launchDispatched&&!isChangingConfigurations()&&isFinishing()){
            State.stopIfActive("RETORNO_AO_DT");stopService(new Intent(this,WindowProjectionService.class));
        }
        super.onDestroy();
    }
}
