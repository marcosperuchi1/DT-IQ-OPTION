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
        box.addView(text("Versão 0.9.5 • pesquisa M1 recente e diagnóstico • nenhuma ordem na corretora",14,muted,false));
        button(box,"Pesquisa M1 recente - 8 estratégias e G0/G1/G2",true,v->{State.stopIfActive("Pesquisa M1");startActivity(new Intent(this,RecentM1Activity.class));});
        button(box,"Testar 1 clique na IQ Option (seletor de gráfico)",true,v->startChartProbe());
        button(box,"Diário DEMO IQ Option - saldo e estudo de Gale",true,v->{State.stopIfActive("Diário DEMO");startActivity(new Intent(this,DemoJournalActivity.class));});
        button(box,"Auto Trader DEMO LOCAL - M1 (5, 10 ou 15 min)",true,v->{State.stopIfActive("Laboratório de execução local");startActivity(new Intent(this,ShortDemoActivity.class));});
        button(box,"Compartilhar janela IQ Option - 45 s",true,v->{State.stopIfActive("Nova autorização de janela");startActivity(new Intent(this,ProjectionActivity.class));});
        button(box,"Leitura visual IQ Option - 45 s (método anterior)",false,v->startVisual());
        button(box,"Analisar print do gráfico - laboratório visual",false,v->{State.stopIfActive("Observação encerrada antes da análise de imagem");startActivity(new Intent(this,ChartImageActivity.class));});
        button(box,"Compartilhar relatório visual",false,v->share());
        button(box,"Resumo das sessões visuais",false,v->visualSummary());
        button(box,"Histórico FXCM - 3 ativos e teste",true,v->{State.stopIfActive("Observação encerrada antes do scanner");Intent i=new Intent(this,ScannerActivity.class);i.putExtra("load_fxcm",true);startActivity(i);});
        button(box,"Central de oportunidades - Scanner",true,v->{State.stopIfActive("Observação encerrada antes do scanner");startActivity(new Intent(this,ScannerActivity.class));});
        button(box,"Abrir laboratório de dados",false,v->{State.stopIfActive("Observação encerrada antes do laboratório");startActivity(new Intent(this,LabActivity.class));});
        button(box,"Baixar versão mais recente (navegador)",false,v->openRelease(true));
        button(box,"Consultar versões disponíveis",false,v->openRelease(false));
        box.addView(text("O histórico FXCM só utiliza internet após sua confirmação, para obter a amostra pública. O scanner funciona offline após o carregamento. Nenhuma comunicação com a conta da corretora.",14,muted,false));
        box.addView(text("Diagnóstico temporário da interface IQ Option. Registra IDs e categorias de controles e, somente diante de um rótulo candidato de prática, valores de mercado reconhecidos. Não confirma a conta e não realiza operações. O modo estrutural não captura imagens; a leitura visual opcional processa uma região da janela em memória, sem salvar ou enviar imagens. O relatório fica no aparelho até você decidir compartilhá-lo.",16,ink,false));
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
        box.addView(text("Quando terminar, desabilite o serviço DT Demo nas configurações de acessibilidade. A confirmação da conta e a autorização da corretora são pré-requisitos para qualquer integração de ordens.",13,muted,false));
        setContentView(scroll);refresh();
    }
    private EditText visualField(LinearLayout panel,String label,String value,int type){
        panel.addView(text(label,14,ink,true));EditText f=new EditText(this);f.setSingleLine(true);f.setText(value);f.setInputType(type);panel.addView(f);return f;
    }
    private void visualSummary(){
        State.stopIfActive("Observação encerrada para consultar sessões");
        StringBuilder b=new StringBuilder();
        for(LiveVision.Session s:LiveVision.sessions)b.append(s.mode).append(" | ").append(s.asset).append(" | ").append(s.interval).append(" s declarados\n")
            .append("Solicitações: ").append(s.attempts).append(" | analisadas: ").append(s.received).append(" | padrões: ").append(s.accepted)
            .append(" | bloqueios: ").append(s.blocked).append("\n").append(s.last).append("\n").append(s.projection?"Projeção: "+s.projectionEnd+"\n":"").append(s.blockReasons).append("\nCategorias: ").append(s.resourceCategories).append("\nContexto: ").append(s.contextChecks).append("\nSolicitações contextuais: ").append(s.contextRequests).append("\n\n");
        if(b.length()==0)b.append("Nenhuma sessão visual nesta execução do DT.");
        new AlertDialog.Builder(this).setTitle("Sessões visuais (não verificadas)").setMessage(b.toString())
            .setPositiveButton("Fechar",null).setNeutralButton("Apagar sessões",(d,w)->new AlertDialog.Builder(this).setTitle("Apagar sessões visuais?").setMessage("Os relatórios compartilhados anteriormente não serão apagados.").setNegativeButton("Cancelar",null).setPositiveButton("Apagar",(a,z)->{LiveVision.clear();refresh();}).show()).show();
    }
    private void startVisual(){
        if(Build.VERSION.SDK_INT<34){toast("Leitura visual exige Android 14 ou superior.");return;}
        if(!State.connected){toast("Habilite voluntariamente o serviço DT nas configurações de acessibilidade. Não desative proteções.");return;}
        if(!LiveVision.room()){toast("Limite de oito sessões. Compartilhe e apague as sessões antes de iniciar outra.");return;}
        ScrollView scroll=new ScrollView(this);LinearLayout panel=new LinearLayout(this);panel.setOrientation(LinearLayout.VERTICAL);panel.setPadding(dp(18),dp(6),dp(18),dp(6));scroll.addView(panel);
        panel.addView(text("Abra previamente a IQ Option, escolha conta de prática, ativo e gráfico de velas. Feche listas e menus. Não altere ativo, modalidade ou escala durante os 45 s. O DT não toca em nenhum controle da corretora.",14,ink,false));
        EditText asset=visualField(panel,"Ativo declarado (ex.: EUR/USD)","EUR/USD",android.text.InputType.TYPE_CLASS_TEXT);
        panel.addView(text("Modalidade declarada",14,ink,true));
        Spinner modes=new Spinner(this);ArrayAdapter<String> adapter=new ArrayAdapter<>(this,android.R.layout.simple_spinner_item,new String[]{"Forex","Digital","Blitz","Binária","Commodities","Perpétuo","CFD"});adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);modes.setAdapter(adapter);panel.addView(modes);
        int number=android.text.InputType.TYPE_CLASS_NUMBER;
        EditText seconds=visualField(panel,"Intervalo do candle em segundos (declarado)","60",number);
        panel.addView(text("Região do gráfico: porcentagens da janela. Ajuste para excluir cabeçalho, saldo, botões, eixo de preços e rodapé. Padrão experimental para tela vertical, não calibrado no seu aparelho. Para tela horizontal, ajuste o recorte conforme o gráfico (ex.: 3 / 25 / 63 / 85, somente se excluir todos os controles).",14,muted,false));
        EditText left=visualField(panel,"Esquerda (%)","6",number),top=visualField(panel,"Superior (%)","25",number),right=visualField(panel,"Direita (%)","80",number),bottom=visualField(panel,"Inferior (%)","65",number);
        CheckBox allow=new CheckBox(this);allow.setText("Confirmo que escolhi a conta de prática e autorizo até 8 capturas da janela da IQ Option em 45 segundos. A imagem inteira passa temporariamente pela memória para recortar a região; nenhuma imagem será salva, enviada ou compartilhada. Não autorizo ordens.");panel.addView(allow);
        CheckBox context=new CheckBox(this);context.setText("Teste contextual opcional: autorizo a captura nativa somente se o único recurso de depósito for reconhecido como um ícone de navegação fora do recorte, em tela de gráfico de prática, sem formulários ou outros bloqueios. Não será clicado. Se houver dúvida, o DT não captura.");panel.addView(context);
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Teste visual voluntário").setView(scroll).setNegativeButton("Cancelar",null).setPositiveButton("Continuar",null).create();
        dialog.setOnShowListener(d->dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            final String symbol;final int period,l,t,r,b;
            try{
                String raw=asset.getText().toString().trim().toUpperCase(java.util.Locale.ROOT);
                String recognized=Vision.value("ATIVO",raw);
                symbol=recognized.isEmpty()?raw:recognized;
                if(!symbol.matches("[A-Z][A-Z0-9]{0,11}(?:[/.-][A-Z0-9]{1,12})?(?: OTC)?"))throw new IllegalArgumentException();
                period=Integer.parseInt(seconds.getText().toString());l=Integer.parseInt(left.getText().toString());t=Integer.parseInt(top.getText().toString());r=Integer.parseInt(right.getText().toString());b=Integer.parseInt(bottom.getText().toString());
                if(period<1||period>3600||!ChartPixels.validCrop(l,t,r,b))throw new IllegalArgumentException();
            }catch(Exception e){toast("Confira ativo, intervalo (1 a 3600 s) e região interna do gráfico.");return;}
            if(!allow.isChecked()){toast("Confirme a autorização temporária.");return;}
            String mode=String.valueOf(modes.getSelectedItem());dialog.dismiss();
            final String[] pkgs={"com.iqoption","com.iqoption.twa"};
            new AlertDialog.Builder(this).setTitle("Abrir janela de prática").setItems(new String[]{"IQ Option (aplicativo principal)","IQ Option (Trading Online)"},(x,which)->{
                Intent launch=getPackageManager().getLaunchIntentForPackage(pkgs[which]);
                if(launch==null){toast("Aplicativo não encontrado.");return;}
                try{State.stopIfActive("Nova sessão autorizada");State.start(pkgs[which],mode);LiveVision.begin(symbol,mode,period,l,t,r,b,context.isChecked());refresh();startActivity(launch);}
                catch(Exception e){State.stop("Não foi possível iniciar leitura visual");refresh();toast("Falha ao iniciar teste.");}
            }).setNegativeButton("Cancelar",null).show();
        }));
        dialog.show();
    }
    private void startChartProbe(){
        if(!State.connected){toast("Habilite o serviço DT voluntariamente nas configurações de acessibilidade.");return;}
        new AlertDialog.Builder(this).setTitle("Autorizar um clique de navegação")
            .setMessage("Abra antes a IQ Option principal, escolha a conta de prática, gráfico visível e feche menus. O DT abrirá o aplicativo, aguardará o carregamento por até 30 segundos e, após reconhecer o contexto de gráfico de prática, terá até 15 segundos para tentar uma única vez acionar o seletor de tipo de gráfico identificado. Limite total: 45 segundos; não há clique durante carregamento. Nenhuma ordem, mudança de saldo, depósito, clique em compra/venda, imagem ou gesto. Não toque durante o teste. Se o contexto não for reconhecido, não haverá clique. Volte ao DT para compartilhar o relatório.")
            .setNegativeButton("Cancelar",null).setPositiveButton("Autorizar 1 clique",(d,w)->{
                Intent i=getPackageManager().getLaunchIntentForPackage(ChartClickProbe.PKG);
                if(i==null){toast("Aplicativo principal com.iqoption não encontrado.");return;}
                try{
                    State.stopIfActive("Novo teste de navegação");stopService(new Intent(this,WindowProjectionService.class));
                    State.start(ChartClickProbe.PKG,"Não informada");State.chartProbe=new ChartClickProbe(State.began);
                    State.until=State.chartProbe.deadline();refresh();startActivity(i);
                }catch(Exception e){State.stop("Não foi possível abrir IQ Option");refresh();}
            }).show();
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
    private void refresh(){long ms=State.elapsedMs();int limit=45;elapsed.setText(String.format(java.util.Locale.ROOT,"00:%02d decorridos / 00:%02d",Math.min(limit,ms/1000),limit));progress.setMax(limit);progress.setProgress((int)Math.min(limit,ms/1000));status.setText((State.connected?"Serviço conectado":"Serviço desativado")+" • "+State.status);report.setText(State.summary()+"\n\n"+State.report());}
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
        if(State.snapshots==0&&LiveVision.sessions.isEmpty()&&State.chartProbe==null){toast("Realize o diagnóstico antes de compartilhar.");return;}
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
