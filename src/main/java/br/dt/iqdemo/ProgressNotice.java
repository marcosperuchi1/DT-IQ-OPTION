package br.dt.iqdemo;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

final class ProgressNotice {
    private static final int RUN=301,DONE=302;
    private static final String QUIET="dt_observation_progress_v04",FINISH="dt_observation_complete";
    private final Context context;
    private final NotificationManager nm;
    private long observed=0;
    private int lastSecond=-1,lastPhase=-1;
    ProgressNotice(Context c){
        context=c;nm=(NotificationManager)c.getSystemService(Context.NOTIFICATION_SERVICE);
        if(nm!=null){
            NotificationChannel progress=new NotificationChannel(QUIET,"DT - Progresso 0.4",NotificationManager.IMPORTANCE_DEFAULT);
            progress.setDescription("Tempo restante do diagnóstico no painel de notificações");progress.setSound(null,null);progress.enableVibration(false);nm.createNotificationChannel(progress);
            NotificationChannel finish=new NotificationChannel(FINISH,"DT - Conclusão do diagnóstico",NotificationManager.IMPORTANCE_DEFAULT);
            finish.enableVibration(true);nm.createNotificationChannel(finish);
        }
    }
    private boolean permitted(){
        return nm!=null&&nm.areNotificationsEnabled()&&(Build.VERSION.SDK_INT<33||context.checkSelfPermission("android.permission.POST_NOTIFICATIONS")==android.content.pm.PackageManager.PERMISSION_GRANTED);
    }
    private Notification.Builder base(String channel){
        Intent i=new Intent(context,IqVisualActivity.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent p=PendingIntent.getActivity(context,0,i,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
        return new Notification.Builder(context,channel).setSmallIcon(android.R.drawable.ic_menu_info_details)
            .setContentIntent(p).setVisibility(Notification.VISIBILITY_PRIVATE);
    }
    void tick(){
        long remaining=State.remainingMs();
        if(remaining>0){
            if(observed!=State.began){observed=State.began;lastSecond=-1;if(nm!=null)nm.cancel(DONE);}
            int seconds=(int)((remaining+999)/1000);
            int total=(int)(State.sessionLimitMs/1000L);
            int phase=State.chartProbe==null?0:State.chartProbe.readyAt<0?1:2;
            if(!permitted()||seconds==lastSecond&&phase==lastPhase)return;
            lastSecond=seconds;lastPhase=phase;
            try{
                nm.notify(RUN,base(QUIET).setCategory(Notification.CATEGORY_PROGRESS).setContentTitle("DT - Restam "+seconds+" segundos")
                    .setContentText((State.chartNavigation!=null?"Comando visual de gráfico":State.structuralOnly?"Leitura estrutural IQ Option":State.chartProbe==null?"Somente leitura":"Diagnóstico de controles")+" • "+State.snapshots+" leituras")
                    .setSubText(State.chartProbe==null?"Diagnóstico de "+total+" s":State.chartProbe.readyAt<0?"Carregamento • até 30 s":"Estrutura • até 15 s")
                    .setWhen(System.currentTimeMillis()+remaining).setShowWhen(true).setUsesChronometer(true).setChronometerCountDown(true)
                    .setProgress(State.chartProbe==null?total:State.chartProbe.readyAt<0?30:15,Math.max(0,(State.chartProbe==null?total:State.chartProbe.readyAt<0?30:15)-seconds),false).setOngoing(true).setOnlyAlertOnce(true).build());
            }catch(RuntimeException ignored){}
        }else if(observed!=0){
            observed=0;lastSecond=-1;if(nm!=null)nm.cancel(RUN);
            if(permitted())try{
                nm.notify(DONE,base(FINISH).setContentTitle("DT - Observação encerrada")
                    .setContentText(State.status+" • "+State.snapshots+" capturas").setAutoCancel(true).build());
            }catch(RuntimeException ignored){}
        }
    }
}
