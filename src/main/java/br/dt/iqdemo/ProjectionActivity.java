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
    private boolean pending,launchDispatched,leftAfterLaunch,scaleOnly,scaleTap,prepareChart,iqM1Study;
    private Spinner preparationChoice,preparationAsset;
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
        super.onCreate(state);iqM1Study=getIntent().getBooleanExtra("iqM1Study",false);scaleOnly=!iqM1Study&&getIntent().getBooleanExtra("scaleOnly",false);scaleTap=scaleOnly&&getIntent().getBooleanExtra("scaleTap",false);prepareChart=scaleTap&&getIntent().getBooleanExtra("prepareChart",false);State.stopIfActive("Observação encerrada antes de compartilhar janela");
        ScrollView scroll=new ScrollView(this);LinearLayout p=new LinearLayout(this);p.setOrientation(LinearLayout.VERTICAL);p.setPadding(dp(22),dp(48),dp(22),dp(30));scroll.addView(p);
        text(p,(iqM1Study?"IQ Option • leitura M1/1H ":prepareChart?"IQ Option • preparação adaptável M1/M5/M10 ":scaleTap?"IQ Option • teste de toque 1H ":scaleOnly?"IQ Option • escala ao vivo ":"IQ Option • diagnóstico visual ")+AppVersion.display(),24);
        text(p,iqM1Study?"Abra o ativo desejado na conta de prática da IQ Option principal. Informe exatamente o ativo e a modalidade abaixo. O DT não troca de mercado durante a sessão. Deixe o gráfico horizontal em velas M1, escala 1H, uma aba e menus fechados. O DT observará somente a IQ Option, sem outra fonte de preços. Não altere a tela durante a leitura.":prepareChart?"Preparação visual em três etapas. Deixe IQ Option principal na conta de prática, com o ativo Blitz escolhido abaixo aberto, horizontal, uma aba e menus fechados. O DT verifica uma escala adequada ao perfil (1H para M1, 2H para M5, 3H ou escala horária superior reconhecida para M10), desconecta a superfície de captura durante a seleção das velas e relê escala e período após o fechamento. Não toque na tela nem abra a central de notificações. Sem ordens ou parâmetros financeiros.":scaleTap?"Teste isolado da escala 1H. Abra previamente IQ Option principal, conta de prática, EUR/USD Blitz, horizontal, velas, uma aba e menus fechados. Deixe uma escala superior a 1H e não toque durante o teste. O DT poderá enviar um único gesto de toque em 1H. Não altera diretamente o período das velas, não opera nem muda a conta.":scaleOnly?"Experimento somente leitura da escala visual. Deixe a IQ Option principal na conta de prática, EUR/USD Blitz, gráfico horizontal, velas, apenas uma aba e menus fechados. Use a escala atual, sem tocar durante a sessão. Não use conta real ou telas privadas.":"Experimento Android 17 (API 37) ou superior. Deixe a IQ Option na conta de prática, EUR/USD Blitz, velas de 1 minuto, expiração de 1 minuto, orientação horizontal, apenas uma aba aberta e menus fechados. Não use conta real, formulários de depósito, credenciais ou outras telas privadas.",16);
        text(p,"O teste começa automaticamente após a autorização, sem segundo toque. Permaneça na IQ Option até a notificação de encerramento. Voltar ao DT encerra a sessão.",16);
        duration=spinner(p,prepareChart?"Limites internos de captura; preparação total até 90 s":"Duração do diagnóstico visual experimental",new String[]{"15 segundos (verificação curta)","45 segundos","180 segundos (sessão completa)"});duration.setSelection(iqM1Study?2:scaleOnly?1:0);duration.setEnabled(!scaleOnly&&!iqM1Study);
        if(prepareChart)preparationChoice=spinner(p,"Período das velas e escala preferencial",new String[]{"M1 — 1H preferencial","M5 — 2H preferencial","M10 — 3H ou superior reconhecida"});
        text(p,"Na caixa do Android escolha exclusivamente a janela da IQ Option indicada abaixo. Se aparecer captura da tela inteira, cancele. Não será solicitado áudio. A janela escolhida pode passar temporariamente pela memória do Android. Após todas as validações estruturais, o DT pode conectar uma superfície técnica por até 4 segundos sem consumir pixels, para receber os eventos de dimensões e visibilidade. Só após essas confirmações lê pixels do recorte em quadros aceitos. Nenhuma gravação de imagem ou envio automático.",15);
        variant=spinner(p,"Aplicativo que será compartilhado",new String[]{"IQ Option (aplicativo principal)","IQ Option (Trading Online)"});variant.setEnabled(!scaleOnly&&!iqM1Study);
        if(prepareChart){
            preparationAsset=spinner(p,"Único ativo aberto (escolha o mesmo da IQ Option)",new String[]{"EUR/USD","Ethereum (ETH)"});
            text(p,"Selecione previamente o ativo na IQ Option. O DT não troca de ativo. Ethereum e Ethereum OTC são distintos; esta opção autoriza apenas Ethereum (ETH), sem OTC.",14);
        }else{
            asset=field(p,"Único ativo aberto (declarado)",iqM1Study?"Ethereum":"EUR/USD",false);asset.setEnabled(iqM1Study);
            if(iqM1Study)text(p,"Informe o nome como aparece no gráfico. ETH e ETH OTC são mercados diferentes. Somente símbolos reconhecidos; se um rótulo ainda não for aceito, registre-o no inventário.",14);
        }
        mode=spinner(p,"Modalidade declarada",iqM1Study?IqM1Readback.MODES:new String[]{"Blitz"});mode.setEnabled(iqM1Study);
        if(iqM1Study)text(p,"Cada sessão pertence a um único par ativo/modalidade. Modalidades diferentes não são tratadas como equivalentes; a leitura pode ser bloqueada se a interface não cumprir as verificações M1/1H.",14);
        if(scaleOnly){
            text(p,"Recorte fixo da faixa inferior da janela: 31–83% da largura, 93–100% da altura. Só lê pixels se o seletor de velas estiver à esquerda e o relógio à direita, ambos reconhecidos e fora do recorte, e todas as verificações existentes de privacidade e janela passarem. A fonte pode não expor toda a faixa; ausência de rótulo não prova ausência de controle."+(prepareChart?" Cada gesto limitado exige rótulo permitido no perfil, faixa, janela e indicação de prática novamente validados.":scaleTap?" Cada gesto limitado só pode ocorrer se a faixa, o rótulo 1H, a janela ativa e a indicação de prática forem novamente validados.":" Nenhuma ação na corretora."),15);
        }else{
            period=field(p,"Intervalo declarado do candle (segundos)","60",true);period.setEnabled(false);
            text(p,"Recorte percentual da janela inteira. Padrão horizontal experimental conforme a imagem de referência. Inclui apenas a região de formas de candles; não inclui o cabeçalho, o saldo, o painel de ordens ou os controles laterais.",14);
            left=field(p,"Esquerda (%)","8",true);top=field(p,"Superior (%)","16",true);right=field(p,"Direita (%)","68",true);bottom=field(p,"Inferior (%)","85",true);
            if(iqM1Study){
                left.setEnabled(false);top.setEnabled(false);right.setEnabled(false);bottom.setEnabled(false);
                text(p,"Recorte adicional da faixa de escala: 31–83% da largura, 93–100% da altura. O período M1 será conferido no seletor nativo e 1H na faixa visual; só então serão analisados os candles. Nenhuma imagem salva.",15);
            }else button(p,"Restaurar recorte horizontal (8 / 16 / 68 / 85)",v->{left.setText("8");top.setText("16");right.setText("68");bottom.setText("85");});
        }
        text(p,iqM1Study?"Sessão de leitura de até 180 segundos, até 36 quadros separados por 5 s. Duas leituras de 1H antes de analisar formas; rastreia posições visuais estáveis, sem afirmar preços ou fechamento. Não simula saldo nem envia ordens.":prepareChart?"M1 prefere 1H; M5 prefere 2H. No perfil M5, se 2H não estiver disponível com confiança ou não se mantiver, pode preservar uma escala horária alternativa reconhecida, com período revalidado no final. M10 não tenta 1H: mantém escala horária reconhecida de 3H a 20H quando já está estável, ou tenta selecionar o rótulo horário elegível se estiver claramente identificado. Após fechar o menu, revalida ambos e pode manter uma escala alternativa reconhecida ou fazer uma única correção. Se o período mudar ou houver ambiguidade, encerra sem repetir. Se M10 começar numa escala menor sem opção elegível confiável, ajuste manualmente para 3H ou superior antes de autorizar novo teste.":scaleTap?"O teste tenta um único toque somente no rótulo 1H reconhecido em dois quadros. Depois procura o destaque de 1H em duas novas leituras. Um retorno positivo do Android não confirma a mudança. Sem repetição automática.":scaleOnly?"Somente candidatos de rótulos e contraste da escala, sem confirmar a seleção. Não altere nada durante o compartilhamento.":"Este primeiro teste é de compatibilidade e geometria, não confirma preços OHLC e não gera sinais operacionais. Não altere ativo, conta, zoom ou período enquanto o compartilhamento estiver ativo.",14);
        consent=new CheckBox(this);consent.setText(iqM1Study?"Confirmo a conta de prática e o ativo/modalidade indicados acima, e autorizo leitura local da janela IQ Option principal por até 180 segundos, até 36 quadros com intervalo mínimo de 5 s, apenas nos dois recortes fixos descritos (gráfico e faixa de escala). Controles privados devem ficar fora de ambos. Sem cliques, ordens, leitura de saldo, imagens armazenadas ou envio automático.":prepareChart?"Confirmo a conta de prática e o ativo Blitz escolhido acima (sem troca automática de ativo) e autorizo exclusivamente esta preparação visual em até 90 s, na janela IQ Option principal: leitura local da faixa de escala antes e depois do menu (até 12 quadros separados por 3 s), no máximo dois toques (um por fase) em rótulo de escala validado: somente 1H para M1, somente 2H para M5; somente rótulo horário elegível de 3H a 20H para M10, e seleção do período escolhido M1/M5/M10 pelos controles nativos (até dez ações e quatro rolagens). A superfície de captura ficará desconectada durante o menu, sem reutilizar o token nem criar outra projeção. A capacidade Android de gestos é ampla; o DT limita-a aos rótulos de escala do perfil escolhido. Não autorizo ordens, valores, expiração ou conta. Não tocarei nem abrirei notificações durante o teste.":scaleTap?"Confirmo a conta de prática e autorizo esta sessão de até 45 s, captura local da janela IQ Option principal limitada à faixa indicada e no máximo um toque no rótulo 1H validado. Sei que a capacidade Android de gestos é ampla, mas este teste se restringe à escala. Não autorizo ordens, valores, expiração ou conta. Não tocarei durante a sessão.":scaleOnly?"Confirmo que escolhi a conta de prática e autorizo somente leitura local da faixa inferior indicada, por até 45 segundos, no máximo 5 quadros, somente da janela IQ Option principal. A janela pode passar temporariamente pela memória do Android; o DT processa apenas o recorte aprovado e não salva imagens. Os controles privados reconhecidos devem ficar fora do recorte. Não autorizo cliques ou ordens.":"Confirmo que escolhi a conta de prática e autorizo uma sessão local pela duração escolhida (15, 45 ou 180 segundos), até 19 quadros (intervalo mínimo de 10 s), somente da janela escolhida. Se o DT não identificar contexto compatível, deverá parar ou não ler pixels. Os botões estáticos de depósito e seleção de conta, se reconhecidos e fora do recorte, são ignorados sem interação. Não autorizo ordens.");p.addView(consent);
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
        if(scaleTap&&!ObserveService.scaleTapAvailable()){status.setText("Capacidade de gestos/consulta de janelas indisponível. Volte e reconfigure voluntariamente o serviço DT.");return;}
        String symbol=prepareChart?new String[]{"EUR/USD","ETH"}[preparationAsset.getSelectedItemPosition()]:
            Vision.value("ATIVO",asset.getText().toString()),m=String.valueOf(mode.getSelectedItem());
        String pkg=variant.getSelectedItemPosition()==0?"com.iqoption":"com.iqoption.twa";
        try{
            int s=scaleOnly?0:Integer.parseInt(period.getText().toString().trim());
            int l=scaleOnly?ScaleStripProjection.L:Integer.parseInt(left.getText().toString().trim());
            int t=scaleOnly?ScaleStripProjection.T:Integer.parseInt(top.getText().toString().trim());
            int r=scaleOnly?ScaleStripProjection.R:Integer.parseInt(right.getText().toString().trim());
            int b=scaleOnly?ScaleStripProjection.B:Integer.parseInt(bottom.getText().toString().trim());
            int[] crop=new int[]{l,t,r,b};
            long limit=ProjectionChecks.sessionLimitForIndex(duration.getSelectedItemPosition());
            if(symbol.isEmpty()||(iqM1Study&&!IqM1Readback.authorized(pkg,symbol,m,s,limit,crop))||(prepareChart&&!ChartNavigation.preparationAssetAllowed(symbol))||(scaleOnly?!ScaleStripProjection.authorized(pkg,limit,crop):s<1||s>3600||!ChartPixels.validCrop(l,t,r,b)||l<8||t<14||r>80||b>85))throw new IllegalArgumentException();
            if(getPackageManager().getLaunchIntentForPackage(pkg)==null){status.setText("Aplicativo indicado não está instalado.");return;}
            if(!ProjectionChecks.validSessionLimit(limit))throw new IllegalArgumentException();
            request=new Intent(this,WindowProjectionService.class).putExtra("durationMs",limit).putExtra("pkg",pkg).putExtra("asset",symbol).putExtra("mode",m).putExtra("period",s).putExtra("crop",crop).putExtra("scaleOnly",scaleOnly).putExtra("scaleTap",scaleTap).putExtra("prepareChart",prepareChart).putExtra("iqM1Study",iqM1Study)
                .putExtra("preparationPeriod",prepareChart?new int[]{60,300,600}[preparationChoice.getSelectedItemPosition()]:60);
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
