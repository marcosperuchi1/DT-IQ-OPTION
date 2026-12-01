package br.dt.iqdemo;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.*;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Build;
import android.provider.Settings;
import android.view.View;
import android.widget.*;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

public final class MainActivity extends Activity {
    private TextView report, status;
    private CheckBox consent;
    private Spinner modality;
    private ProgressBar progress;
    private TextView elapsed;
    private String pendingReport="";
    private final int ink=Color.rgb(23,37,55), muted=Color.rgb(88,103,120), teal=Color.rgb(13,108,102);
    private int dp(int n){return (int)(n*getResources().getDisplayMetrics().density+.5f);}
    @Override public void onCreate(Bundle b){super.onCreate(b); build();}
    private TextView text(String s,int size,int color,boolean bold){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);if(bold)t.setTypeface(null,Typeface.BOLD);t.setPadding(0,dp(5),0,dp(5));return t;}
    private void button(LinearLayout box,String name,boolean primary,View.OnClickListener l){Button b=new Button(this);b.setText(name);b.setAllCaps(false);b.setTextSize(15);b.setMinHeight(dp(48));b.setTextColor(primary?Color.WHITE:ink);b.setBackgroundTintList(ColorStateList.valueOf(primary?teal:Color.rgb(224,233,237)));b.setOnClickListener(l);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.topMargin=dp(7);box.addView(b,lp);}
    private void build(){
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);
        LinearLayout box=new LinearLayout(this);box.setOrientation(LinearLayout.VERTICAL);box.setPadding(dp(22),dp(52),dp(22),dp(34));box.setBackgroundColor(Color.rgb(245,248,249));scroll.addView(box);
        box.addView(text("DT DEMO / ANDROID",12,teal,true));
        box.addView(text("Market Vision",27,ink,true));
        box.addView(text("Versão 0.5 • somente leitura • nenhuma ordem",14,muted,false));
        box.addView(text("Diagnóstico temporário da interface IQ Option. Registra IDs e categorias de controles e, somente diante de um rótulo candidato de prática, valores de mercado reconhecidos. Não confirma a conta, não lê saldo, senhas ou dados pessoais, não captura imagens e não realiza operações. O relatório fica no aparelho até você decidir compartilhá-lo.",16,ink,false));
        box.addView(text("1. Permissão voluntária",18,ink,true));
        box.addView(text("Nas configurações de acessibilidade, habilite apenas DT Demo se você concordar com a leitura temporária. Se o Android impedir, pare: não desative proteções do aparelho.",14,muted,false));
        button(box,"Abrir configurações de acessibilidade",false,v->{try{startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));}catch(Exception e){toast("Configuração indisponível");}});
        box.addView(text("2. Observar a tela demo",18,ink,true));
        box.addView(text("Durante os 45 segundos, deslize de cima para baixo para ver o contador na notificação DT - Progresso 0.4. O aviso final permanece. O Android decide a apresentação da notificação: não há contador sobreposto ao gráfico.",14,muted,false));
        button(box,"Permitir notificações / configurar aviso",false,v->permitNotifications());
        button(box,"Testar contador na tela do DT (sem leitura)",false,v->testTimer());
        elapsed=text("00:00",26,teal,true);box.addView(elapsed);
        progress=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);progress.setMax(45);box.addView(progress);
        box.addView(text("Abra antes o gráfico de negociação na conta de prática. Feche a lista de ativos antes de iniciar. Durante o diagnóstico, mantenha o gráfico aberto. Não alterne para a conta real.",14,muted,false));
        box.addView(text("Modalidade que você selecionou na IQ Option",14,ink,true));
        modality=new Spinner(this);
        ArrayAdapter<String> modes=new ArrayAdapter<>(this,android.R.layout.simple_spinner_item,new String[]{"Não informada","Digital","Blitz","Forex","Commodities","Perpétuo"});
        modes.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        modality.setAdapter(modes);box.addView(modality);
        consent=new CheckBox(this);consent.setText("Autorizo até 45 segundos de diagnóstico e leitura dos campos de mercado reconhecidos, sem cliques. Selecionei manualmente a conta de prática.");consent.setTextColor(ink);box.addView(consent);
        button(box,"Iniciar diagnóstico e abrir IQ Option",true,v->start());
        button(box,"Encerrar observação",false,v->{State.stop("Encerrado pelo usuário");refresh();});
        box.addView(text("3. Relatório local",18,ink,true));
        status=text("",14,teal,true);box.addView(status);
        button(box,"Compartilhar relatório JSON",true,v->share());
        report=text("",12,ink,false);report.setTypeface(Typeface.MONOSPACE);report.setTextIsSelectable(true);report.setMaxLines(12);box.addView(report);
        box.addView(text("O relatório completo continua disponível em Compartilhar, Salvar ou Copiar.",12,muted,false));
        button(box,"Salvar relatório JSON",false,v->save());
        button(box,"Copiar relatório",false,v->{if(State.active())State.stop("Observação encerrada para copiar");refresh();((ClipboardManager)getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("DT relatório",State.report()));toast("Relatório copiado");});
        button(box,"Apagar relatório",false,v->{State.clear();ReportProvider.clearFiles(this);refresh();});
        box.addView(text("4. Laboratório offline",18,ink,true));
        box.addView(text("Importe candles, visualize o gráfico e compare seis estratégias em simulação offline. Teste dados fictícios ou transcreva uma cotação de uma imagem escolhida. O laboratório não precisa de acessibilidade e não envia ordens. Dados externos e manuais não são validados como cotações da IQ Option.",14,muted,false));
        button(box,"Abrir laboratório de dados",true,v->{State.stopIfActive("Observação encerrada antes do laboratório");startActivity(new Intent(this,LabActivity.class));});
        box.addView(text("5. Atualizações",18,ink,true));
        box.addView(text("As versões assinadas ficam em Releases. Abra a página para verificar a versão mais recente ou baixar o APK direto pelo navegador. A instalação é confirmada pelo Android. O DT permanece sem internet.",14,muted,false));
        button(box,"Consultar versões disponíveis",false,v->openRelease(false));
        button(box,"Baixar versão mais recente (navegador)",false,v->openRelease(true));
        box.addView(text("Quando terminar, desabilite o serviço DT Demo nas configurações de acessibilidade. A confirmação da conta e a autorização da corretora são pré-requisitos para qualquer integração de ordens.",13,muted,false));
        setContentView(scroll);refresh();
    }
    private void start(){
        if(modality.getSelectedItemPosition()==0){toast("Selecione a modalidade que está aberta na IQ Option.");return;}
        if(!consent.isChecked()){toast("Confirme a autorização de leitura.");return;}
        if(!State.connected){toast("Serviço ainda não conectado. Verifique as configurações.");return;}
        final String[] pkgs={"com.iqoption","com.iqoption.twa"};
        final String[] names={"IQ Option (aplicativo principal)","IQ Option (Trading Online)"};
        new AlertDialog.Builder(this).setTitle("Qual aplicativo abrir?").setItems(names,(d,which)->{
            Intent launch=getPackageManager().getLaunchIntentForPackage(pkgs[which]);
            if(launch==null){toast("Aplicativo não encontrado nesta variante");return;}
            try{State.start(pkgs[which],String.valueOf(modality.getSelectedItem())); consent.setChecked(false); refresh(); startActivity(launch);}catch(Exception e){State.stop("Não foi possível abrir a IQ Option");refresh();toast("Falha ao abrir o aplicativo");}
        }).setNegativeButton("Cancelar",null).show();
    }
    @Override protected void onResume(){super.onResume(); if(State.active())State.stop("Observação encerrada ao voltar ao DT"); if(report!=null)refresh();}
    private void refresh(){long ms=State.elapsedMs();elapsed.setText(String.format(java.util.Locale.ROOT,"00:%02d decorridos / 00:45",Math.min(45,ms/1000)));progress.setProgress((int)Math.min(45,ms/1000));status.setText((State.connected?"Serviço conectado":"Serviço desativado")+" • "+State.status);report.setText(State.summary()+"\n\n"+State.report());}
    private android.os.CountDownTimer demoTimer;
    private void testTimer(){
        if(State.active())return;
        if(demoTimer!=null)demoTimer.cancel();
        LinearLayout panel=new LinearLayout(this);panel.setOrientation(LinearLayout.VERTICAL);panel.setPadding(dp(24),dp(12),dp(24),dp(12));
        TextView count=text("00:45",32,teal,true);panel.addView(count);
        ProgressBar bar=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);bar.setMax(45);panel.addView(bar);
        AlertDialog dlg=new AlertDialog.Builder(this).setTitle("Teste de contador - sem leitura").setView(panel).setNegativeButton("Fechar",null).create();
        dlg.setOnDismissListener(d->{if(demoTimer!=null){demoTimer.cancel();demoTimer=null;}});
        dlg.show();
        demoTimer=new android.os.CountDownTimer(45000,200){
            public void onTick(long ms){int sec=(int)((ms+999)/1000);count.setText(String.format(java.util.Locale.ROOT,"00:%02d",sec));bar.setProgress(45-sec);}
            public void onFinish(){count.setText("00:00 - Concluído");bar.setProgress(45);}
        }.start();
    }
    @Override protected void onDestroy(){if(demoTimer!=null)demoTimer.cancel();super.onDestroy();}
    private void permitNotifications(){
        if(Build.VERSION.SDK_INT>=33 && checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=android.content.pm.PackageManager.PERMISSION_GRANTED){
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},83);return;
        }
        try{Intent i=new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS);i.putExtra(Settings.EXTRA_APP_PACKAGE,getPackageName());startActivity(i);}
        catch(Exception e){toast("Configurações de notificação indisponíveis");}
    }
    private void openRelease(boolean download){
        if(State.active())State.stop("Observação encerrada antes de consultar atualização");
        String base="https://github.com/marcosperuchi1/DT-IQ-OPTION/releases/latest";
        try{startActivity(new Intent(Intent.ACTION_VIEW,android.net.Uri.parse(download?base+"/download/DT_IQ_OPTION.apk":base)));}
        catch(Exception e){toast("Navegador indisponível");}
    }
    private void toast(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
    private void share(){
        if(State.active())State.stop("Observação encerrada para compartilhar");refresh();
        if(State.snapshots==0){toast("Realize o diagnóstico antes de compartilhar.");return;}
        try{
            android.net.Uri uri=ReportProvider.create(this,State.report());
            Intent send=new Intent(Intent.ACTION_SEND);
            send.setType("application/json");
            send.putExtra(Intent.EXTRA_STREAM,uri);
            send.setClipData(ClipData.newRawUri("DT_IQ_DIAGNOSTICO.json",uri));
            send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            Intent chooser=Intent.createChooser(send,"Compartilhar relatório DT");
            chooser.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(chooser);
        }catch(Exception e){toast("Não foi possível compartilhar. Use Salvar relatório JSON.");}
    }
    private void save(){if(State.active())State.stop("Observação encerrada para exportar");refresh(); pendingReport=State.report(); Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT);i.addCategory(Intent.CATEGORY_OPENABLE);i.setType("application/json");i.putExtra(Intent.EXTRA_TITLE,"DT_IQ_DIAGNOSTICO.json");try{startActivityForResult(i,42);}catch(Exception e){toast("Salvamento indisponível; use copiar");}}
    @Override protected void onActivityResult(int req,int result,Intent data){super.onActivityResult(req,result,data);if(req==42&&result==RESULT_OK&&data!=null&&data.getData()!=null){try(OutputStream out=getContentResolver().openOutputStream(data.getData())){if(out==null)throw new java.io.IOException();out.write(pendingReport.getBytes(StandardCharsets.UTF_8));toast("Relatório salvo");}catch(Exception e){toast("Falha ao salvar relatório");}}pendingReport="";}
}
