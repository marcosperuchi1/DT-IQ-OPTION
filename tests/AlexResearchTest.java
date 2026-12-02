package br.dt.iqdemo;
import java.util.*;
import java.time.Instant;

public final class AlexResearchTest{
    static int n;
    static void ok(boolean b){if(!b)throw new AssertionError("alex "+(n+1));n++;}
    static void rejects(Runnable r){try{r.run();throw new AssertionError("accepted invalid");}catch(IllegalArgumentException expected){n++;}}
    static CandleCsv.Candle bar(int i,double o,double h,double l,double c){
        return new CandleCsv.Candle(new String[]{Instant.ofEpochMilli(ProspectiveScanTest.END-600*60000L+i*60000L).toString(),
            String.format(Locale.ROOT,"%.6f",o),String.format(Locale.ROOT,"%.6f",h),String.format(Locale.ROOT,"%.6f",l),String.format(Locale.ROOT,"%.6f",c)});
    }
    public static void main(String[] args){
        List<CandleCsv.Candle> rows=new ArrayList<>();
        for(int i=0;i<600;i++){double c=100+(i%4==0?-.6:i%4==2?.6:0);rows.add(bar(i,c,c+.1,c-.1,c));}
        rows.set(586,bar(586,100,101.5,99.9,100));
        rows.set(587,bar(587,100,100.1,98.5,100));
        rows.set(598,bar(598,98.7,100,98.55,99.8));
        int[] lateral=AlexResearch.signals(rows,599);ok(lateral[6]==1&&lateral[9]==0);
        rows.set(598,bar(598,98.7,100,98.1,99.9));
        int[] fake=AlexResearch.signals(rows,599);ok(fake[9]==1&&fake[6]==0);
        rows.set(599,bar(599,100,180,80,175));ok(Arrays.equals(fake,AlexResearch.signals(rows,599)));
        rows.set(598,bar(598,101.3,101.8,100,100.1));ok(AlexResearch.signals(rows,599)[9]==-1);
        rows.set(598,bar(598,100,101.8,98.1,100));ok(AlexResearch.signals(rows,599)[9]==0);
        // A pivot is not available before all three right-hand neighbors have closed.
        for(int i=0;i<600;i++)rows.set(i,bar(i,100,101,99,100));
        rows.set(595,bar(595,100,103,99,100));
        AlexResearch.Frame f=new AlexResearch.Frame(rows,599);
        ok(Double.isNaN(AlexResearch.pivots(f,598,true)[0]));
        f=new AlexResearch.Frame(rows,600);ok(AlexResearch.pivots(f,599,true)[0]==103);
        for(int i=0;i<600;i++){double c=100+i*.03;rows.set(i,bar(i,c-.01,c+.02,c-.02,c));}
        ok(AlexResearch.signals(rows,600)[12]==1);
        for(int i=0;i<600;i++){double c=120-i*.03;rows.set(i,bar(i,c+.01,c+.02,c-.02,c));}
        ok(AlexResearch.signals(rows,600)[12]==-1);
        for(int d:AlexResearch.signals(rows,600))ok(Math.abs(d)<=1);
        // Compatibility with exactly the 42-rule v1 key layout, across all six assets.
        for(int a=0;a<ProspectiveScan.N;a++)for(int k=0;k<ContextMemory.RULES;k++)for(int r=0;r<ContextMemory.STRIDE;r++){
            if(r==ContextMemory.GLOBAL&&k<StrategyLab.COUNT)continue;
            int key=ContextMemory.key(a,k,r);ok(ContextMemory.asset(key)==a&&ContextMemory.rule(key)==k&&ContextMemory.regime(key)==r);
            if(k<42)ok(key==(a*42+k)*7+r);else ok(key>=ContextMemory.OLD_MAX_KEYS);
        }
        LearningMemory legacy=new LearningMemory();ContextMemory old=new ContextMemory(0);
        long t=ProspectiveScanTest.END-120000;
        for(int z=0;z<4;z++){
            t+=60000;legacy.commit(t);legacy.resolve(t);
            for(int a=0;a<6;a++){legacy.histories[a][0].add(t,1,false);old.add(a,0,z%2,t,1);old.add(a,StrategyLab.COUNT+5,z%2,t,-1);}
            old.record(false,null,false,null);
        }
        String raw=legacy.encode(),v2=old.encode(raw),v1body=v2.substring(65).replace(ContextMemory.VERSION,ContextMemory.PRE_ALEX_VERSION);
        String v1=RecentM1.sha(v1body)+"\n"+v1body;
        SessionBootstrap.Ready ready=SessionBootstrap.open(CheckpointStorage.pack(raw),true,CheckpointStorage.pack(v1),true,null,x->{});
        ok(ready.legacy.encode().equals(raw)&&ready.context.encode(raw).equals(v2)&&ready.context.observations()==48&&ready.context.variantObservations()==24&&ready.context.alexObservations()==0);
        ok(ready.context.rounds==4&&ready.context.primaryAbstain==4);
        int k=ContextMemory.ALEX_START+11;
        for(int z=0;z<80;z++){t+=60000;legacy.commit(t);legacy.resolve(t);ready.context.add(5,k,0,t,1);}
        ContextResearch.Signal shadow=new ContextResearch.Signal(5,k,1,0,ready.context.history(5,k,ContextMemory.GLOBAL),ready.context.history(5,k,0),true);
        ok(!shadow.eligible()&&shadow.gate.equals("ALEX_SOMBRA")&&StrategyLab.gate(ready.context.history(5,k,ContextMemory.GLOBAL)).eligible());
        String raw2=legacy.encode(),v22=ready.context.encode(raw2);
        ok(ContextMemory.decode(v22,raw2,LearningMemory.decode(raw2)).alexObservations()==80);
        String invalidOld=v22.substring(65).replace(ContextMemory.VERSION,ContextMemory.PRE_ALEX_VERSION);
        rejects(()->ContextMemory.decode(RecentM1.sha(invalidOld)+"\n"+invalidOld,raw2,legacy));
        System.out.println(n+" Alex closed-candle, shadow and migration checks passed");
    }
}
