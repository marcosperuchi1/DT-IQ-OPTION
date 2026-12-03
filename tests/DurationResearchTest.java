package br.dt.iqdemo;
import java.util.*;
import java.time.Instant;

public final class DurationResearchTest {
    static int n;
    static void ok(boolean x){if(!x)throw new AssertionError("duration "+(n+1));n++;}
    static void rejects(Runnable r){try{r.run();throw new AssertionError("accepted invalid");}catch(IllegalArgumentException expected){n++;}}
    static final long E=ProspectiveScanTest.END,M=60000L,T=E+M;
    static ProspectiveScan.Batch batch(long end,boolean train,boolean missing){
        ProspectiveScan.Batch old=ProspectiveScanTest.batch(end,train,true,missing);
        ProspectiveScan.Market[] markets=old.markets.clone();
        for(int a=0;a<markets.length;a++)if(markets[a]!=null){
            ProspectiveScan.Market m=markets[a];List<CandleCsv.Candle> rows=new ArrayList<>(m.rows);
            for(int i=0;i<rows.size();i++){
                long t=rows.get(i).time.toEpochMilli();
                if(t<T)continue;
                String c=t==T?"1.001":t==T+2*M?"0.999":t==T+4*M?"1.002":"1.000";
                rows.set(i,new CandleCsv.Candle(new String[]{Instant.ofEpochMilli(t).toString(),"1.000","1.003","0.998",c}));
            }
            markets[a]=new ProspectiveScan.Market(a,end,rows,m.traded,train,m.digest);
            Arrays.fill(markets[a].directions,0);markets[a].directions[0]=1;Arrays.fill(markets[a].variants,0);
            if(train){markets[a].historical[0].wins=40;markets[a].historical[0].losses=10;}
        }
        return new ProspectiveScan.Batch(old.serverStart,old.serverEnd,end,markets,old.status);
    }
    public static void main(String[] args){
        LearningMemory legacy=new LearningMemory();ContextMemory cm=new ContextMemory(0);ProspectiveScan e=new ProspectiveScan(legacy,cm);
        DurationResearch.Memory mem=new DurationResearch.Memory(0);DurationResearch d=new DurationResearch(mem,E+1000);
        ProspectiveScan.Round q=e.plan(batch(E,true,false),E+6000,E+240*M);
        ok(q!=null&&q.target==T&&q.candidates.size()==6);
        rejects(()->d.register(q));
        ok(e.confirmPersisted(q,E+7000));d.register(q);ok(d.trials.get(0).signals.size()==6&&mem.issued[0]==6&&mem.pending(7)==6);
        rejects(()->d.register(q));
        d.observe(batch(T,false,false),T+6000);ok(mem.resolved[0]==0);
        ProspectiveScan.Batch b=batch(T+M,false,false);ok(e.settle(b,T+M+6000));d.observe(b,T+M+6000);
        ok(mem.resolved[0]==6&&mem.resolved[1]==0&&e.pickedStats.wins==1);
        ok(d.trials.get(0).codes[0][0]==1);
        d.observe(batch(T+4*M,false,false),T+4*M+6000);
        ok(mem.resolved[1]==6&&d.trials.get(0).codes[1][0]==-1&&mem.resolved[2]==0);
        // M3 uses close at T+2M, not the following available bar; M5 exact endpoint.
        d.observe(batch(T+5*M,false,true),T+5*M+6000);
        ok(mem.missing[2]==1&&mem.resolved[2]==5&&d.trials.get(0).codes[2][1]==1);
        ok(d.archive.get(1).containsKey(T+3*M)&&d.archive.get(1).containsKey(T+4*M));
        d.observe(batch(T+6*M,false,false),T+6*M+6000);ok(mem.missing[2]==1&&mem.resolved[2]==5);
        d.observe(batch(T+120*M,false,false),T+120*M+6000);
        ok(mem.resolved[7]==6&&d.trials.get(0).codes[7][1]==0);
        ok(mem.pending(0)==0&&mem.pending(7)==0);
        int k=DurationResearch.key(1,1,0,d.trials.get(0).signals.get(1).regime);
        ok(mem.records.get(k).result.losses==1&&mem.records.get(k).m1.wins==1);
        for(int h=0;h<8;h++)for(int a=0;a<6;a++)for(int r=0;r<56;r++)for(int c=0;c<7;c++){int id=DurationResearch.key(h,a,r,c);ok(DurationResearch.horizon(id)==h&&DurationResearch.asset(id)==a&&DurationResearch.rule(id)==r&&DurationResearch.regime(id)==c);}
        String raw=legacy.encode(),ctx=cm.encode(raw),encoded=mem.encode(raw,ctx);
        ok(DurationResearch.Memory.decode(CheckpointStorage.unpack(CheckpointStorage.pack(encoded)),raw,ctx,legacy.lastCommitted).encode(raw,ctx).equals(encoded));
        rejects(()->DurationResearch.Memory.decode(encoded,raw,ctx+"x",legacy.lastCommitted));
        rejects(()->DurationResearch.Memory.decode(encoded+"x",raw,ctx,legacy.lastCommitted));
        rejects(()->DurationResearch.Memory.decode(encoded,raw,ctx,0));
        // Terminating before maturity censors rather than scores. Prior M1 is not copied.
        ProspectiveScan.Round q2=e.plan(batch(T+120*M,false,false),T+120*M+6000,T+240*M);
        ok(q2!=null&&e.confirmPersisted(q2,T+120*M+7000));d.register(q2);
        String l2=legacy.encode(),c2=cm.encode(l2);
        DurationResearch.Memory interrupted=DurationResearch.Memory.decode(mem.encode(l2,c2),l2,c2,legacy.lastCommitted);
        interrupted.abandonInterrupted();ok(interrupted.pending(7)==0&&interrupted.censored[7]==6&&interrupted.resolved[7]==6);
        d.stop(q2.target-1000);ok(mem.pending(7)==0&&mem.censored[7]==6&&mem.resolved[7]==6);
        d.observe(batch(q2.target+120*M,false,false),q2.target+120*M+6000);ok(mem.resolved[7]==6);
        System.out.println(n+" multi-expiry causal, exact price, censoring, paired M1 and checkpoint checks passed");
    }
}
