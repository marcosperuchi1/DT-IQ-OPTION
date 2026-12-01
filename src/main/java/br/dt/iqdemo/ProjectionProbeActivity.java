package br.dt.iqdemo;

import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.media.projection.MediaProjectionManager;
import android.os.*;
import android.view.View;
import android.widget.*;

/** Dedicated neutral screen: no account, user data, market data or pixel acquisition. */
public final class ProjectionProbeActivity extends Activity {
    private static final int PICK=853;
    private static ProjectionProbeActivity current;
    private boolean resumed,pending,launched;
    private TextView status;
    private Button start,share;
    private final Handler h=new Handler(Looper.getMainLooper());
    static boolean foreground(){return current!=null&&current.resumed&&current.hasWindowFocus()&&!current.isFinishing();}
    private final Runnable refresh=new Runnable(){public void run(){
        String saved=getSharedPreferences("projection_probe_v1",MODE_PRIVATE).getString("report","");
        boolean running=ProjectionProbeService.running;
        status.setText(running?"Autoteste em andamento. Permaneça nesta tela.":saved.isEmpty()?"Nenhum autoteste salvo.":saved);
        start.setEnabled(!running&&!pending);share.setEnabled(!running&&!pending&&!saved.isEmpty());
        h.postDelayed(this,500);
    }};
    @Override public void onCreate(Bundle b){
        super.onCreate(b);
        current=this;
        ScrollView scroll=new ScrollView(this);LinearLayout p=new LinearLayout(this);p.setOrientation(LinearLayout.VERTICAL);
        int pad=(int)(24*getResources().getDisplayMetrics().density);p.setPadding(pad,pad,pad,pad);scroll.addView(p);
        TextView title=new TextView(this);title.setText("DT • Autoteste Android "+AppVersion.display());title.setTextSize(23);p.addView(title);
        TextView intro=new TextView(this);intro.setText("Teste técnico de até 15 segundos. Escolha SOMENTE o próprio DT no diálogo de compartilhamento do Android. Se ele não estiver disponível, cancele. Não escolha IQ Option nem tela inteira. Não são lidos pixels, preços ou dados de conta. O resultado contém apenas contagens técnicas.");intro.setTextSize(16);p.addView(intro);
        View patch=new View(this);patch.setBackgroundColor(0xff347b8a);p.addView(patch,new LinearLayout.LayoutParams(-1,pad*3));
        start=new Button(this);start.setText("Autorizar autoteste do DT");p.addView(start);start.setOnClickListener(v->choose());
        status=new TextView(this);p.addView(status);
        share=new Button(this);share.setText("Exportar resultado do autoteste JSON");p.addView(share);share.setOnClickListener(v->share());
        Button cancel=new Button(this);cancel.setText("Encerrar / voltar");p.addView(cancel);cancel.setOnClickListener(v->finish());
        setContentView(scroll);
    }
    private void choose(){
        if(pending||ProjectionProbeService.running||State.active())return;
        if(Build.VERSION.SDK_INT<37){new AlertDialog.Builder(this).setMessage("Autoteste exige Android API 37 ou superior.").setPositiveButton("OK",null).show();return;}
        NotificationManager nm=getSystemService(NotificationManager.class);
        if(checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=PackageManager.PERMISSION_GRANTED||nm==null||!nm.areNotificationsEnabled()){
            new AlertDialog.Builder(this).setMessage("Autorize notificações no módulo IQ Option antes do autoteste.").setPositiveButton("OK",null).show();return;}
        try{pending=true;startActivityForResult(AppOnlyProjection.intent(getSystemService(MediaProjectionManager.class)),PICK);}
        catch(Exception|LinkageError e){pending=false;new AlertDialog.Builder(this).setMessage("Seleção de aplicativo indisponível. Nenhuma projeção iniciada.").setPositiveButton("OK",null).show();}
    }
    @Override protected void onActivityResult(int req,int code,Intent data){
        super.onActivityResult(req,code,data);
        if(req!=PICK)return;
        boolean ok=pending;pending=false;
        if(!ok||code!=RESULT_OK||data==null||State.active())return;
        try{getSharedPreferences("projection_probe_v1",MODE_PRIVATE).edit().remove("report").apply();launched=true;
            startForegroundService(new Intent(this,ProjectionProbeService.class).putExtra("resultCode",code).putExtra("permission",data));}
        catch(RuntimeException e){launched=false;stopService(new Intent(this,ProjectionProbeService.class));}
    }
    private void share(){
        String json=getSharedPreferences("projection_probe_v1",MODE_PRIVATE).getString("report","");
        if(json.isEmpty()||ProjectionProbeService.running)return;
        try{
            android.net.Uri uri=ReportProvider.create(this,json);
            Intent i=new Intent(Intent.ACTION_SEND).setType("application/json").putExtra(Intent.EXTRA_STREAM,uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            i.setClipData(ClipData.newRawUri("DT_AUTOTESTE_ANDROID.json",uri));startActivity(Intent.createChooser(i,"Exportar autoteste Android"));
        }catch(Exception e){new AlertDialog.Builder(this).setMessage("Não foi possível exportar.").setPositiveButton("OK",null).show();}
    }
    @Override protected void onResume(){super.onResume();resumed=true;current=this;h.removeCallbacks(refresh);h.post(refresh);}
    @Override protected void onPause(){resumed=false;h.removeCallbacks(refresh);if(launched){stopService(new Intent(this,ProjectionProbeService.class));launched=false;}super.onPause();}
    @Override protected void onDestroy(){if(current==this)current=null;if(launched)stopService(new Intent(this,ProjectionProbeService.class));super.onDestroy();}
}
