package br.dt.iqdemo;

import android.app.*;
import android.content.*;
import android.os.*;
import android.provider.Settings;
import android.view.View;
import android.widget.*;

/** User-initiated, bounded read-only compatibility diagnostic; no trading actions. */
public final class IqVisualActivity extends Activity {
    private TextView status;
    private Button start,controls,visual,export,permission,access,chartCommand,periodCommand;
    private final Handler h=new Handler(Looper.getMainLooper());
    private final Runnable poll=new Runnable(){public void run(){refresh();h.postDelayed(this,1000);}};
    private int dp(int n){return (int)(n*getResources().getDisplayMetrics().density+.5f);}
    private TextView text(LinearLayout p,String s,int size){
        TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setPadding(0,dp(7),0,dp(7));p.addView(t);return t;
    }
    private Button button(LinearLayout p,String label,View.OnClickListener action){
        Button b=new Button(this);b.setAllCaps(false);b.setText(label);b.setMinHeight(dp(48));b.setOnClickListener(action);p.addView(b);return b;
    }
    @Override public void onCreate(Bundle b){
        super.onCreate(b);
        ScrollView sc=new ScrollView(this);LinearLayout p=new LinearLayout(this);p.setOrientation(LinearLayout.VERTICAL);p.setPadding(dp(20),dp(45),dp(20),dp(28));sc.addView(p);
        text(p,"DT "+AppVersion.display()+" • IQ Option",25);
        text(p,"IQ Option • compartilhamento e início automático",18);
        text(p,"Abra a conta de prática, gráfico horizontal, uma aba, velas e expiração de 1 minuto. Feche menus e tendências. Não abra depósitos ou conta real durante o teste. Os diagnósticos não clicam, não enviam ordens e não armazenam imagens.",15);
        text(p,"O serviço de leitura reconhece somente rótulos de contexto durante a sessão. Os diagnósticos são somente leitura. O comando visual abaixo, separado e autorizado a cada uso, pode alterar apenas o tipo ou período visual do gráfico. A leitura estrutural não precisa de compartilhamento de tela. A captura visual experimental é uma opção separada.",14);
        access=button(p,"1. Configurar serviço de diagnóstico e gráfico",v->{
            new AlertDialog.Builder(this).setTitle("Acessibilidade opcional para o diagnóstico")
                .setMessage("Se desejar participar, habilite voluntariamente somente o serviço DT — Diagnóstico e gráfico. Não desative proteções do Android. Volte ao DT após configurar. Você pode revogar a autorização a qualquer momento.")
                .setNegativeButton("Cancelar",null).setPositiveButton("Abrir configurações",(d,w)->{
                    try{startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));}catch(Exception e){status.setText("Configurações indisponíveis.");}
                }).show();
        });
        permission=button(p,"2. Permitir notificações do diagnóstico",v->{
            if(Build.VERSION.SDK_INT>=33&&checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=android.content.pm.PackageManager.PERMISSION_GRANTED){
                requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},842);
            }else try{startActivity(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE,getPackageName()));}catch(Exception e){status.setText("Configuração de notificações indisponível.");}
        });
        visual=button(p,"3. Compartilhar IQ Option e iniciar automaticamente",v->startActivity(new Intent(this,ProjectionActivity.class)));
        text(p,"Escolha IQ Option no diálogo do Android. O diagnóstico começa após a autorização. Permaneça na corretora; não há segundo botão de início.",15);
        status=text(p,"Verificando requisitos...",15);
        export=button(p,"4. Exportar último diagnóstico JSON",v->share());
        text(p,"Comando visual autorizado • não financeiro",18);
        chartCommand=button(p,"Testar comando visual — Linha / Velas",v->chooseChartCommand());
        text(p,"Teste até 45 segundos. O DT tenta abrir o menu, selecionar somente Linha ou Velas, reler a seleção e tentar fechar pelo fundo identificado do próprio painel. Não altera expiração, valor, conta ou envia ordens. Voltar ao DT cancela o teste. Nenhum gesto ou coordenada de clique.",14);
        periodCommand=button(p,"Preparar gráfico de velas — M1 / M5 / M10",v->choosePeriodCommand());
        text(p,"Seleciona Velas e o período escolhido; até quatro rolagens nativas. Se a busca por períodos menores não avançar, tenta fechar o menu e pedir um ajuste manual da escala para 1H ou 2H. Pode retomar uma vez após detectar um período menor estável. Não toca a escala diretamente. Sem ordens. Até 45 s.",14);
        text(p,"Prioridade • IQ Option multiativo M1/1H",18);
        button(p,"Mapear ativos visíveis da IQ Option — 90 s",v->confirmMarketInventory());
        text(p,"Abra manualmente a lista de ativos da IQ Option e percorra as categorias e a lista. O DT reúne rótulos conhecidos em um inventário único, sem cliques automáticos. Rótulo visível não confirma disponibilidade, e categorias e ativos não serão associados por suposição. Exporte o JSON antes de iniciar outra sessão.",14);
        button(p,"Ler candles da IQ Option — M1/1H (180 s)",v->{
            if(State.active()||!State.connected||!notices())return;
            startActivity(new Intent(this,ProjectionActivity.class).putExtra("iqM1Study",true));
        });
        text(p,"Escolha o ativo e a modalidade, prepare M1/1H primeiro e deixe o gráfico aberto. A leitura verifica o período nativo e a escala visual, acompanha formas dos candles e registra continuidade. Sem dados externos, sem cliques de operação. Exporte o JSON após encerrar.",14);
        text(p,"Experimento visual separado • escala",18);
        button(p,"Reconhecer escala ao vivo — somente leitura (45 s)",v->{
            if(State.active()||!State.connected||!notices())return;
            startActivity(new Intent(this,ProjectionActivity.class).putExtra("scaleOnly",true));
        });
        text(p,"Modo separado: autorização exclusiva de janela e recorte inferior fixo entre os controles nativos de referência. Sem cliques ou alteração de escala. Não modifique a interface durante a leitura.",14);
        button(p,"Testar seleção automática da escala 1H (um toque)",v->{
            if(State.active()||!State.connected||!notices())return;
            startActivity(new Intent(this,ProjectionActivity.class).putExtra("scaleOnly",true).putExtra("scaleTap",true));
        });
        text(p,"Novo teste isolado: autorização própria da janela e de um único toque visual em 1H, somente após duas leituras estáveis e contexto validado. Sem ordens; não prepara M1 neste mesmo teste. Se a capacidade de gestos não estiver ativa, reconfigure voluntariamente o serviço DT.",14);
        button(p,"Preparar gráfico automaticamente — M1 / M5 / M10 (escala adaptável)",v->{
            if(State.active()||!State.connected||!notices())return;
            startActivity(new Intent(this,ProjectionActivity.class).putExtra("scaleOnly",true).putExtra("scaleTap",true).putExtra("prepareChart",true));
        });
        text(p,"Teste integrado: 1H preferencial para M1, 2H para M5, 3H ou escala horária superior reconhecida para M10. Prepara velas sem captura durante o menu e reconfere escala e período. Pode manter alternativa estável ou corrigir a escala uma vez no final. Até 90 s. Não abra notificações nem toque na tela. Nenhuma ordem.",14);
        button(p,"Reconhecer faixa de escalas em print recortado",v->{
            if(State.active())return;
            startActivity(new Intent(this,ScaleImageActivity.class));
        });
        text(p,"Selecione apenas o recorte da faixa das escalas, sem gráfico nem saldo. Diagnóstico de rótulos por imagem, sem captura ao vivo ou ação na corretora.",14);
        button(p,"Voltar à tela principal",v->finish());
        text(p,"Leitura estrutural alternativa (sem compartilhamento de tela)",18);
        start=button(p,"Leitura estrutural IQ Option — 45 segundos",v->startStructural(false));
        controls=button(p,"Reconhecer parâmetros e menus — 90 segundos",v->startStructural(true));
        text(p,"Teste curto: conta de prática, um ativo. Abra manualmente o menu de gráfico e mantenha-o visível por pelo menos 6 segundos; feche, abra o menu de expiração e mantenha-o visível por pelo menos 6 segundos. Feche e retorne ao DT. Não realize entradas. Opções e seleções candidatas são registradas separadamente.",15);
        text(p,"A geometria dos candles é experimental. O relatório inclui contagens, motivos de bloqueio e formas candidatas, sem imagens, saldo ou credenciais. Não valida preços OHLC nem alimenta estratégias. Os históricos Binance permanecem separados.",14);
        setContentView(sc);
    }
    private void chooseChartCommand(){
        if(State.active()||!State.connected||!notices())return;
        new AlertDialog.Builder(this).setTitle("Escolha somente o tipo visual")
            .setItems(new String[]{"Linha","Velas"},(d,i)->{
                String desired=i==0?"LINHA":"VELAS";
                new AlertDialog.Builder(this).setTitle("Autorizar comando de gráfico")
                    .setMessage("Abra previamente a IQ Option principal, EUR/USD Blitz, conta de prática, horizontal, uma aba e menus fechados. O DT tentará somente mudar o tipo visual para "+desired+" e conferir a seleção. Não toque na interface durante o teste. Não haverá ordens, gestos, mudanças de valor, expiração ou conta. Se o contexto mudar, a ação será interrompida. Após conferir o tipo, tentará fechar o menu pelo fundo do painel de gráfico, somente se a estrutura for reconhecida. Se não conseguir, encerra sem repetir nem tentar outro controle.")
                    .setNegativeButton("Cancelar",null).setPositiveButton("Autorizar somente gráfico",(a,b)->launchChartCommand(desired)).show();
            }).setNegativeButton("Cancelar",null).show();
    }
    private void choosePeriodCommand(){
        if(State.active()||!State.connected||!notices())return;
        new AlertDialog.Builder(this).setTitle("Período visual de cada vela")
            .setItems(new String[]{"M1 — 1 minuto","M5 — 5 minutos","M10 — 10 minutos"},(d,i)->{
                int period=new int[]{60,300,600}[i];
                new AlertDialog.Builder(this).setTitle("Autorizar somente configuração visual")
                    .setMessage("IQ Option principal, EUR/USD Blitz, conta de prática, horizontal, uma aba, menus fechados. O DT tentará selecionar Velas e período de "+(period/60)+" minuto(s), confirmar e fechar o menu. Se não estiver visível, tentará rolar lateralmente apenas a lista de períodos, se o Android oferecer essa ação. Se o intervalo não estiver identificado ou o botão não estiver habilitado, não tentará selecioná-lo. Não toca a escala diretamente. Se a busca não avançar, poderá fechar o menu e pedir que você toque somente na escala 1H ou 2H. Faça esse ajuste apenas quando o DT pedir; depois não toque na tela. Se detectar um período menor estável, poderá retomar a preparação uma única vez. Sem confirmação, encerra e será necessário autorizar novo teste. Fora desse aviso, não tocar na tela durante o teste. Não altera expiração, valor, conta, nem envia ordens.")
                    .setNegativeButton("Cancelar",null).setPositiveButton("Autorizar gráfico",(a,b)->launchChartCommand("VELAS",period)).show();
            }).setNegativeButton("Cancelar",null).show();
    }
    private void launchChartCommand(String desired){launchChartCommand(desired,0);}
    private void launchChartCommand(String desired,int period){
        if(State.active()||!State.connected||!notices())return;
        Intent launch=getPackageManager().getLaunchIntentForPackage(ChartNavigation.PACKAGE);
        if(launch==null){status.setText("IQ Option principal não instalada.");return;}
        try{stopService(new Intent(this,WindowProjectionService.class));State.clear();State.startChartNavigation(desired,period);startActivity(launch);}
        catch(RuntimeException e){State.stopIfActive("FALHA_ABERTURA_IQ_OPTION");State.persistStructuralIfEnded(this);status.setText("Não foi possível abrir IQ Option.");}
    }
    private void confirmMarketInventory(){
        if(State.active()||!State.connected||!notices())return;
        new AlertDialog.Builder(this).setTitle("Inventário local de ativos")
            .setMessage("Confirme a conta de prática da IQ Option principal. Por 90 segundos, abra e role manualmente a lista de ativos; percorra as categorias, mantendo cada grupo visível por pelo menos 3 segundos. Não abra campos de edição, saldo, depósito, conta real ou outras telas privadas. O DT registra somente rótulos de mercado reconhecidos, sem alterar ativos, clicar ou enviar ordens. Não confirma que a lista esteja completa ou o mercado aberto.")
            .setNegativeButton("Cancelar",null).setPositiveButton("Autorizar somente leitura",(d,w)->{
                if(State.active()||!State.connected||!notices())return;
                Intent launch=getPackageManager().getLaunchIntentForPackage(ChartNavigation.PACKAGE);
                if(launch==null){status.setText("IQ Option principal não instalada.");return;}
                try{State.clear();State.startMarketInventory();startActivity(launch);}
                catch(RuntimeException e){State.stopIfActive("FALHA_ABERTURA_IQ_OPTION");State.persistStructuralIfEnded(this);status.setText("Não foi possível iniciar inventário.");}
            }).show();
    }
    private void startStructural(boolean controlTest){
        if(State.active()||!State.connected||!notices())return;
        String[] packages={"com.iqoption","com.iqoption.twa"};
        String[] names={"IQ Option (aplicativo principal)","IQ Option (Trading Online)"};
        new AlertDialog.Builder(this).setTitle(controlTest?"Reconhecimento de controles — 90 s":"Leitura estrutural voluntária — 45 s")
            .setItems(names,(d,index)->new AlertDialog.Builder(this).setTitle("Confirmar conta de prática")
                .setMessage(controlTest?"Deixe a IQ Option na conta de prática, EUR/USD Blitz, uma aba. O DT observará por até 90 segundos. Abra manualmente o menu do gráfico, mantenha aberto por 6 segundos, feche-o. Abra o menu de expiração, mantenha aberto por 6 segundos e feche-o. Não é necessário alterar valores nem executar entradas. Não abra depósito, conta real ou senha. Sem cliques do DT, imagens ou leitura de saldo.":"Deixe a IQ Option na conta de prática, EUR/USD Blitz, uma aba e menus fechados. O DT abrirá a corretora e lerá somente rótulos e estrutura por 45 segundos, sem compartilhar tela, ler pixels, clicar ou enviar ordens. Se houver indício de conta real ou tela de senha, a leitura será encerrada.")
                .setNegativeButton("Cancelar",null).setPositiveButton("Autorizar e abrir IQ Option",(a,b)->launchStructural(packages[index],controlTest)).show())
            .setNegativeButton("Cancelar",null).show();
    }
    private void launchStructural(String pkg,boolean controlTest){
        if(State.active()||!State.connected||!notices())return;
        Intent launch=getPackageManager().getLaunchIntentForPackage(pkg);
        if(launch==null){status.setText("Aplicativo indicado não está instalado.");return;}
        try{State.clear();if(controlTest)State.startControls(pkg,"Blitz");else State.startStructural(pkg,"Blitz");startActivity(launch);}
        catch(RuntimeException e){State.stopIfActive("FALHA_ABERTURA_IQ_OPTION");State.persistStructuralIfEnded(this);status.setText("Não foi possível abrir a IQ Option. Consulte o estado da sessão.");}
    }
    private boolean notices(){
        NotificationManager nm=getSystemService(NotificationManager.class);
        return nm!=null&&nm.areNotificationsEnabled()&&(Build.VERSION.SDK_INT<33||checkSelfPermission("android.permission.POST_NOTIFICATIONS")==android.content.pm.PackageManager.PERMISSION_GRANTED);
    }
    private void refresh(){
        boolean ready=State.connected&&notices();
        boolean busy=State.active();
        start.setEnabled(ready&&!busy);controls.setEnabled(ready&&!busy);chartCommand.setEnabled(ready&&!busy);periodCommand.setEnabled(ready&&!busy);visual.setEnabled(ready&&!busy&&Build.VERSION.SDK_INT>=37);
        String previous=IqVisualStore.read(this);
        export.setEnabled(!previous.isEmpty()&&!State.active());
        status.setText("Android API "+Build.VERSION.SDK_INT+" | "+(State.connected?"Observação conectada":"Observação não conectada")
            +" | "+(notices()?"Notificações permitidas":"Notificações pendentes")
            +"\n"+State.status+"\n"+State.summary()
            +"\n"+IqVisualStore.describe(previous)
            +(!ready?"\nConfigure os requisitos antes de compartilhar.":""));
    }
    @Override protected void onResume(){
        super.onResume();
        // This screen is no longer exposed by finishing ProjectionActivity during startup.
        // An actual return to the diagnostic menu remains a stop request.
        State.stopIfActive("Observação encerrada ao voltar ao DT");
        State.persistStructuralIfEnded(this);
        stopService(new Intent(this,WindowProjectionService.class));
        h.removeCallbacks(poll);h.post(poll);
    }
    @Override protected void onPause(){h.removeCallbacks(poll);super.onPause();}
    @Override public void onRequestPermissionsResult(int r,String[] p,int[] g){super.onRequestPermissionsResult(r,p,g);refresh();}
    private void share(){
        String json=IqVisualStore.read(this);
        if(json.isEmpty()||State.active())return;
        new AlertDialog.Builder(this).setTitle("Compartilhar último diagnóstico")
            .setMessage(IqVisualStore.describe(json)+"\n\nInclui estrutura e, quando disponível, geometria ou valores de parâmetros candidatos. Não inclui imagens, saldo ou credenciais. Escolha o destinatário.")
            .setNegativeButton("Cancelar",null).setPositiveButton("Compartilhar",(d,w)->{
                try{
                    android.net.Uri uri=ReportProvider.create(this,json);
                    Intent i=new Intent(Intent.ACTION_SEND).setType("application/json").putExtra(Intent.EXTRA_STREAM,uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    i.setClipData(ClipData.newRawUri("DT_IQ_VISUAL.json",uri));startActivity(Intent.createChooser(i,"Exportar diagnóstico IQ Option"));
                }catch(Exception e){status.setText("Não foi possível compartilhar.");}
            }).show();
    }
}
