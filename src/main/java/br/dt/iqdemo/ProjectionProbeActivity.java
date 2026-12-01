package br.dt.iqdemo;

import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.media.projection.MediaProjectionManager;
import android.os.*;
import android.view.View;
import android.widget.*;

/** Consent is staged in memory. Start only by a second tap on the resumed neutral screen. */
public final class ProjectionProbeActivity extends Activity {
    private static final int PICK=853;
    private static ProjectionProbeActivity current;
    private boolean resumed,pending,launchRequested;
    private Intent grantedToken;
    private long grantedAt,requestedAt;
    private TextView status;
    private ProgressBar progress;
    private Button authorize,start,share;
    private final Handler h=new Handler(Looper.getMainLooper());
    static boolean foreground(){return current!=null&&current.resumed&&current.hasWindowFocus()&&!current.isFinishing();}
    static boolean armed(){return foreground()&&current.launchRequested;}
    static void completed(){if(current!=null)current.launchRequested=false;}
    private boolean tokenReady(){return grantedToken!=null&&ProbeTiming.consentFresh(SystemClock.elapsedRealtime(),grantedAt);}
    private void clearToken(){grantedToken=null;grantedAt=0;}
    private final Runnable refresh=new Runnable(){public void run(){
        if(grantedToken!=null&&!tokenReady())clearToken();
        String saved=getSharedPreferences("projection_probe_v1",MODE_PRIVATE).getString("report","");
        boolean running=ProjectionProbeService.running;
        if(launchRequested&&!running&&SystemClock.elapsedRealtime()-requestedAt>=5000L){
            launchRequested=false;stopService(new Intent(ProjectionProbeActivity.this,ProjectionProbeService.class));
        }
        if(running||launchRequested){
            long remain=ProjectionProbeService.remainingMs();
            if(!ProjectionProbeService.projectionReady()){status.setText("Iniciando projeção do Android…");progress.setProgress(0);}
            else{int sec=ProbeTiming.seconds(remain);status.setText("Autoteste em andamento • restam "+sec+" segundos. Permaneça nesta tela.");progress.setProgress(15-sec);}
        }else if(tokenReady()){status.setText("Autorização recebida. Toque Iniciar 15 segundos nesta tela.");progress.setProgress(0);}
        else if(pending){status.setText("Aguardando autorização do Android.");progress.setProgress(0);}
        else if(!saved.isEmpty()){
            try{org.json.JSONObject j=new org.json.JSONObject(saved);long ms=j.optLong("duracao_projecao_ms",0);status.setText("Autoteste encerrado • "+j.optString("fim")+"\nDuração da projeção: "+String.format(java.util.Locale.ROOT,"%.2f",ms/1000.0)+" s\nCallbacks: dimensões "+j.optInt("callbacks_dimensoes")+" • visibilidade "+j.optInt("callbacks_visibilidade")+" • avisos de buffer "+j.optInt("avisos_buffer_disponivel")+"\nExporte o JSON.");progress.setProgress(ms>=15000L?15:15-ProbeTiming.seconds(Math.max(0,15000L-ms)));}
            catch(Exception e){status.setText("Relatório salvo. Exporte o JSON.");progress.setProgress(0);}
        }else{status.setText("Autorize a tela neutra do DT para começar.");progress.setProgress(0);}
        boolean busy=running||launchRequested||pending;
        authorize.setEnabled(!busy&&!tokenReady());start.setEnabled(!busy&&tokenReady()&&foreground());share.setEnabled(!busy&&!saved.isEmpty());
        h.postDelayed(this,200);
    }};
    @Override public void onCreate(Bundle b){
        super.onCreate(b);current=this;
        ScrollView scroll=new ScrollView(this);LinearLayout p=new LinearLayout(this);p.setOrientation(LinearLayout.VERTICAL);
        int pad=(int)(24*getResources().getDisplayMetrics().density);p.setPadding(pad,pad,pad,pad);scroll.addView(p);
        TextView title=new TextView(this);title.setText("DT • Autoteste Android "+AppVersion.display());title.setTextSize(23);p.addView(title);
        TextView intro=new TextView(this);intro.setText("1. Autorize SOMENTE o próprio DT na seleção de aplicativo do Android. Se não estiver disponível, cancele. 2. De volta a esta tela neutra, toque Iniciar 15 segundos. Não abra a IQ Option, não troque de aplicativo e não abra o painel de notificações durante o teste. Sem leitura de pixels, áudio, imagens salvas ou ordens.");intro.setTextSize(16);p.addView(intro);
        View patch=new View(this);patch.setBackgroundColor(0xff347b8a);p.addView(patch,new LinearLayout.LayoutParams(-1,pad*2));
        authorize=new Button(this);authorize.setText("1. Autorizar tela do DT");p.addView(authorize);authorize.setOnClickListener(v->choose());
        start=new Button(this);start.setText("2. Iniciar 15 segundos");start.setEnabled(false);p.addView(start);start.setOnClickListener(v->startProbe());
        progress=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);progress.setMax(15);p.addView(progress);
        status=new TextView(this);status.setTextSize(17);p.addView(status);
        share=new Button(this);share.setText("3. Exportar resultado do autoteste JSON");p.addView(share);share.setOnClickListener(v->share());
        Button cancel=new Button(this);cancel.setText("Encerrar / voltar");p.addView(cancel);cancel.setOnClickListener(v->{clearToken();abort("ENCERRADO_USUARIO");finish();});
        setContentView(scroll);
    }
    private void choose(){
        if(pending||launchRequested||ProjectionProbeService.running||State.active())return;
        if(Build.VERSION.SDK_INT<37){alert("Autoteste exige Android API 37 ou superior.");return;}
        NotificationManager nm=getSystemService(NotificationManager.class);
        if(checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=PackageManager.PERMISSION_GRANTED||nm==null||!nm.areNotificationsEnabled()){alert("Autorize notificações no módulo IQ Option antes do autoteste.");return;}
        clearToken();
        try{pending=true;startActivityForResult(AppOnlyProjection.intent(getSystemService(MediaProjectionManager.class)),PICK);}
        catch(Exception|LinkageError e){pending=false;alert("Seleção de aplicativo indisponível. Nenhuma projeção iniciada.");}
    }
    @Override protected void onActivityResult(int req,int code,Intent data){
        super.onActivityResult(req,code,data);
        if(req!=PICK)return;
        boolean ok=pending;pending=false;
        if(!ok||code!=RESULT_OK||data==null||State.active()){clearToken();return;}
        grantedToken=data;grantedAt=SystemClock.elapsedRealtime();
        // Do NOT launch the service in onActivityResult: the permission dialog may still pause us.
    }
    private void startProbe(){
        if(!tokenReady()||!foreground()||pending||launchRequested||ProjectionProbeService.running||State.active())return;
        Intent token=grantedToken;clearToken();requestedAt=SystemClock.elapsedRealtime();launchRequested=true;
        try{
            getSharedPreferences("projection_probe_v1",MODE_PRIVATE).edit().remove("report").apply();
            startForegroundService(new Intent(this,ProjectionProbeService.class).putExtra("resultCode",RESULT_OK).putExtra("permission",token));
        }catch(RuntimeException e){launchRequested=false;stopService(new Intent(this,ProjectionProbeService.class));alert("Não foi possível iniciar. Autorize novamente.");}
    }
    private void abort(String why){
        if(!launchRequested&&!ProjectionProbeService.running)return;
        launchRequested=false;ProjectionProbeService.cancel(why);
        // If service startup is still queued, its armed() check refuses to create a projection.
    }
    private void alert(String msg){new AlertDialog.Builder(this).setMessage(msg).setPositiveButton("OK",null).show();}
    private void share(){
        String json=getSharedPreferences("projection_probe_v1",MODE_PRIVATE).getString("report","");
        if(json.isEmpty()||ProjectionProbeService.running||launchRequested)return;
        try{
            android.net.Uri uri=ReportProvider.create(this,json);
            Intent i=new Intent(Intent.ACTION_SEND).setType("application/json").putExtra(Intent.EXTRA_STREAM,uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            i.setClipData(ClipData.newRawUri("DT_AUTOTESTE_ANDROID.json",uri));startActivity(Intent.createChooser(i,"Exportar autoteste Android"));
        }catch(Exception e){alert("Não foi possível exportar.");}
    }
    @Override public void onResume(){super.onResume();resumed=true;current=this;h.removeCallbacks(refresh);h.post(refresh);}
    @Override public void onWindowFocusChanged(boolean focus){super.onWindowFocusChanged(focus);if(!focus&&launchRequested)abort("FOCO_TELA_DT_PERDIDO");}
    @Override protected void onPause(){resumed=false;h.removeCallbacks(refresh);abort("TELA_DT_PAUSADA");super.onPause();}
    @Override protected void onDestroy(){clearToken();abort("TELA_DT_DESTRUIDA");if(current==this)current=null;super.onDestroy();}
}
