package br.dt.iqdemo;
import java.util.*;

public final class SessionBootstrapTest {
    static int n;
    static void ok(boolean b){if(!b)throw new AssertionError("bootstrap "+(n+1));n++;}
    static void rejects(Runnable r){try{r.run();throw new AssertionError("accepted");}catch(IllegalArgumentException|IllegalStateException expected){n++;}}
    public static void main(String[] args){
        // Simulates the 0.12.0 storage schema, including a committed but unsettled last target.
        // Synthetic fixture only: no private report or data copied into the repository.
        long time=1796200000000L;time-=time%60000;
        LearningMemory m=new LearningMemory();m.origin="MIGRACAO_LOCAL_0.11.1";m.sessions=4;
        for(int a=0;a<ProspectiveScan.N;a++){
            m.baseline[a]=ProspectiveScan.stats();m.baselineEnd[a]=time;m.baselineDigest[a]="0".repeat(64);
            m.baseline[a][0].wins=60;m.baseline[a][0].losses=45;
        }
        for(int i=0;i<53;i++){
            time+=120000;m.commit(time);m.resolve(time);
            for(int a=0;a<ProspectiveScan.N;a++)m.histories[a][i%8].add(time,i%3==0?1:i%7==0?0:-1,a==0&&i<30);
        }
        m.commit(time+120000);
        String raw=m.encode();List<String> stages=new ArrayList<>();
        SessionBootstrap.Ready ready=SessionBootstrap.open(raw,true,"",false,null,stages::add);
        ok(ready.legacy.observations()==318&&ready.legacy.selected()==30&&ready.legacy.sessions==4);
        ok(ready.legacy.encode().equals(raw)&&ready.context.since==m.lastResolved&&ready.context.observations()==0);
        ok(ready.legacy.lastCommitted>ready.legacy.lastResolved&&stages.equals(Arrays.asList("LER_MEMORIA_LEGADA","LER_MEMORIA_CONTEXTUAL","VERIFICAR_CHECKPOINT")));
        ProspectiveScan engine=new ProspectiveScan(ready.legacy,ready.context);
        ok(engine.lastTarget==m.lastCommitted&&engine.challenger.balance==ProspectiveScan.INITIAL);
        String ctx=ready.context.encode(raw);
        SessionBootstrap.Ready resumed=SessionBootstrap.open(raw,true,ctx,true,null,x->{});
        ok(resumed.legacy.encode().equals(raw)&&resumed.context.encode(raw).equals(ctx));
        rejects(()->SessionBootstrap.open("",true,"",false,null,x->{}));
        rejects(()->SessionBootstrap.open(raw,true,"",true,null,x->{}));
        rejects(()->SessionBootstrap.open(raw+"x",true,ctx,true,null,x->{}));
        rejects(()->SessionBootstrap.open(raw,true,ctx+"x",true,null,x->{}));
        ok(SessionBootstrap.open("",false,"",false,null,x->{}).legacy.observations()==0);
        // A valid initial upgrade checkpoint can be decoded after incrementing the session count.
        ready.legacy.sessions++;String next=ready.legacy.encode();
        ok(SessionBootstrap.open(next,true,ready.context.encode(next),true,null,x->{}).legacy.observations()==318);
        System.out.println(n+" startup compatibility checks passed");
    }
}
