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
    private Button start,export,permission,access;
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
        text(p,"Diagnóstico IQ Option • início automático • 15, 45 ou 180 segundos",18);
        text(p,"Abra a conta de prática, gráfico horizontal, uma aba, velas e expiração de 1 minuto. Feche menus e tendências. Não abra depósitos ou conta real durante o teste. O DT não clica, não envia ordens e não armazena imagens.",15);
        text(p,"O serviço de leitura reconhece somente rótulos de contexto durante a sessão. Nenhuma ação de acessibilidade está habilitada pelo DT. O compartilhamento visual requer uma segunda autorização do Android para cada teste, sem captura de tela inteira.",14);
        access=button(p,"1. Configurar observação somente leitura",v->{
            new AlertDialog.Builder(this).setTitle("Acessibilidade opcional para o diagnóstico")
                .setMessage("Se desejar participar, habilite voluntariamente somente o serviço DT — Observação somente leitura. Não desative proteções do Android. Volte ao DT após configurar. Você pode revogar a autorização a qualquer momento.")
                .setNegativeButton("Cancelar",null).setPositiveButton("Abrir configurações",(d,w)->{
                    try{startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));}catch(Exception e){status.setText("Configurações indisponíveis.");}
                }).show();
        });
        permission=button(p,"2. Permitir notificações do diagnóstico",v->{
            if(Build.VERSION.SDK_INT>=33&&checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=android.content.pm.PackageManager.PERMISSION_GRANTED){
                requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},842);
            }else try{startActivity(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE,getPackageName()));}catch(Exception e){status.setText("Configuração de notificações indisponível.");}
        });
        start=button(p,"3. Iniciar diagnóstico IQ Option automaticamente",v->startActivity(new Intent(this,ProjectionActivity.class)));
        text(p,"Após autorizar a janela IQ Option no Android, permaneça na corretora até o aviso de encerramento. Não volte ao DT para iniciar o cronômetro.",15);
        status=text(p,"Verificando requisitos...",15);
        export=button(p,"4. Exportar diagnóstico visual JSON",v->share());
        button(p,"Voltar à tela principal",v->finish());
        text(p,"A geometria dos candles é experimental. O relatório inclui contagens, motivos de bloqueio e formas candidatas, sem imagens, saldo ou credenciais. Não valida preços OHLC nem alimenta estratégias. Os históricos Binance permanecem separados.",14);
        text(p,"Ferramentas técnicas (não necessárias para o diagnóstico acima)",14);
        button(p,"Autoteste técnico — somente tela do próprio DT",v->{if(!State.active())startActivity(new Intent(this,ProjectionProbeActivity.class));});
        setContentView(sc);
    }
    private boolean notices(){
        NotificationManager nm=getSystemService(NotificationManager.class);
        return nm!=null&&nm.areNotificationsEnabled()&&(Build.VERSION.SDK_INT<33||checkSelfPermission("android.permission.POST_NOTIFICATIONS")==android.content.pm.PackageManager.PERMISSION_GRANTED);
    }
    private void refresh(){
        boolean ready=Build.VERSION.SDK_INT>=37&&State.connected&&notices();
        start.setEnabled(ready&&!State.active());
        String previous=IqVisualStore.read(this);
        export.setEnabled(!previous.isEmpty()&&!State.active());
        status.setText("Android API "+Build.VERSION.SDK_INT+" | "+(State.connected?"Observação conectada":"Observação não conectada")
            +" | "+(notices()?"Notificações permitidas":"Notificações pendentes")
            +"\n"+State.status+"\n"+State.summary()
            +"\n"+(previous.isEmpty()?"Sem diagnóstico persistido.":"Último diagnóstico persistido disponível.")
            +(!ready?"\nConfigure os requisitos antes de compartilhar.":""));
    }
    @Override protected void onResume(){
        super.onResume();
        // Returning to this diagnostic screen ends any active shared-window session.
        State.stopIfActive("Observação encerrada ao voltar ao DT");
        stopService(new Intent(this,WindowProjectionService.class));
        h.removeCallbacks(poll);h.post(poll);
    }
    @Override protected void onPause(){h.removeCallbacks(poll);super.onPause();}
    @Override public void onRequestPermissionsResult(int r,String[] p,int[] g){super.onRequestPermissionsResult(r,p,g);refresh();}
    private void share(){
        String json=IqVisualStore.read(this);
        if(json.isEmpty()||State.active())return;
        new AlertDialog.Builder(this).setTitle("Compartilhar último diagnóstico visual")
            .setMessage("Inclui somente a estrutura e geometria candidatas e motivos de bloqueio da última sessão salva. Não inclui imagens nem dados de conta. Escolha o destinatário.")
            .setNegativeButton("Cancelar",null).setPositiveButton("Compartilhar",(d,w)->{
                try{
                    android.net.Uri uri=ReportProvider.create(this,json);
                    Intent i=new Intent(Intent.ACTION_SEND).setType("application/json").putExtra(Intent.EXTRA_STREAM,uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    i.setClipData(ClipData.newRawUri("DT_IQ_VISUAL.json",uri));startActivity(Intent.createChooser(i,"Exportar diagnóstico IQ Option"));
                }catch(Exception e){status.setText("Não foi possível compartilhar.");}
            }).show();
    }
}
