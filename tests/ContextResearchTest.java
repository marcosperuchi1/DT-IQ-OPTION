package br.dt.iqdemo;
import java.util.*;
public final class ContextResearchTest {
    static int n;
    static void ok(boolean b){if(!b)throw new AssertionError("context "+(n+1));n++;}
    static void rejects(Runnable r){try{r.run();throw new AssertionError("accepted invalid");}catch(IllegalArgumentException expected){n++;}}
    static ProspectiveScan.Batch batch(long end,boolean train,boolean up){
        ProspectiveScan.Batch b=ProspectiveScanTest.batch(end,train,up,false);
        for(ProspectiveScan.Market m:b.markets)Arrays.fill(m.variants,0);
        return b;
    }
    public static void main(String[] args){
        long end=ProspectiveScanTest.END;
        ProspectiveScan.Batch b=batch(end,true,true);
        ProspectiveScan.Market m=b.markets[0];int regime=m.context.id;
        ok(regime==0&&m.context.efficiency==0&&Math.abs(m.context.relativeVolatility-1)<1e-8);
        boolean[] missing=new boolean[600];ok(MarketContext.classify(m.rows,missing,600).id==MarketContext.UNKNOWN);
        ok(ContextMemory.OLD_RULES==42&&ContextMemory.RULES==56&&MarketContext.variants(m.rows,599).length==20);
        List<CandleCsv.Candle> copyBars=new ArrayList<>(m.rows);
        CandleCsv.Candle tail=m.rows.get(599);
        copyBars.set(599,new CandleCsv.Candle(new String[]{tail.time.toString(),"1.0000","1.5000","0.5000","1.2000"}));
        ok(Arrays.equals(MarketContext.variants(m.rows,599),MarketContext.variants(copyBars,599))&&MarketContext.classify(m.rows,m.traded,599).id==MarketContext.classify(copyBars,m.traded,599).id);
        List<CandleCsv.Candle> rising=new ArrayList<>();
        for(int i=0;i<600;i++){
            String o=String.format(Locale.ROOT,"%.5f",1.0+i*.0001),c=String.format(Locale.ROOT,"%.5f",1.0+(i+1)*.0001);
            double h=1.0+(i+1)*.0001+(i>=580?.0004:.00001),l=1.0+i*.0001-(i>=580?.0004:.00001);
            rising.add(new CandleCsv.Candle(new String[]{m.rows.get(i).time.toString(),o,String.format(Locale.ROOT,"%.5f",h),String.format(Locale.ROOT,"%.5f",l),c}));
        }
        ok(MarketContext.classify(rising,m.traded,600).id==3);
        List<CandleCsv.Candle> falling=new ArrayList<>();
        for(int i=0;i<600;i++){
            String o=String.format(Locale.ROOT,"%.5f",2.0-i*.0001),c=String.format(Locale.ROOT,"%.5f",2.0-(i+1)*.0001);
            falling.add(new CandleCsv.Candle(new String[]{m.rows.get(i).time.toString(),o,String.format(Locale.ROOT,"%.5f",2.0-i*.0001+.00001),String.format(Locale.ROOT,"%.5f",2.0-(i+1)*.0001-.00001),c}));
        }
        ok(MarketContext.classify(falling,m.traded,600).id==4);
        // Existing selector is kept as control; challenger must not use even a profitable frozen history.
        LearningMemory legacy=new LearningMemory();ContextMemory cm=new ContextMemory(0);
        ProspectiveScan e=new ProspectiveScan(legacy,cm);
        ProspectiveScan.Round q=e.plan(b,end+6000,end+600000);
        ok(q!=null&&q.picked!=null&&q.context.picked==null&&q.context.reason.equals("SEM_EVIDENCIA_SUFICIENTE"));
        ok(cm.observations()==0&&cm.rounds==0);
        ok(!e.settle(batch(end+120000,false,true),end+126000));
        ok(e.confirmPersisted(q,end+7000));
        ok(e.settle(batch(end+120000,false,true),end+126000));
        ok(cm.observations()==6&&cm.rounds==1&&cm.primaryAbstain==1&&cm.control.wins==1&&e.challenger.balance==ProspectiveScan.INITIAL);
        ok(!e.settle(batch(end+120000,false,true),end+127000)&&cm.rounds==1);
        String old=legacy.encode(),ctx=cm.encode(old);LearningMemory restored=LearningMemory.decode(old);
        ContextMemory copy=ContextMemory.decode(ctx,old,restored);
        ok(copy.encode(old).equals(ctx)&&restored.observations()==6&&copy.observations()==6);
        rejects(()->ContextMemory.decode(ctx,old+"x",restored));
        rejects(()->ContextMemory.decode((ctx.charAt(0)=='0'?"1":"0")+ctx.substring(1),old,restored));
        // Use actual chronological observations, no context invented for legacy-only samples.
        legacy=new LearningMemory();cm=new ContextMemory(0);long time=end-100*60000;
        legacy.baseline[0]=ProspectiveScan.stats();legacy.baselineEnd[0]=time;legacy.baselineDigest[0]="0".repeat(64);
        for(int i=0;i<40;i++){time+=60000;legacy.commit(time);legacy.resolve(time);legacy.histories[0][0].add(time,1,false);cm.add(0,0,regime,time,1);}
        ContextResearch.Signal good=new ContextResearch.Signal(0,0,1,regime,legacy.histories[0][0],cm.history(0,0,regime),false);
        ok(good.eligible());
        ContextResearch.Signal wrongRegime=new ContextResearch.Signal(0,0,1,1,legacy.histories[0][0],cm.history(0,0,1),false);
        ok(!wrongRegime.eligible()&&wrongRegime.gate.equals("COLETA_CONTEXTO"));
        e=new ProspectiveScan(legacy,cm);q=e.plan(b,end+6000,end+600000);
        ok(q.context.picked!=null&&q.context.picked.asset==0);
        ok(e.confirmPersisted(q,end+7000));ok(e.settle(batch(end+120000,false,true),end+126000));
        ok(e.challenger.stats.wins==1&&e.challenger.balance==ProspectiveScan.INITIAL+ProspectiveScan.WIN&&cm.primary.wins==1&&cm.control.wins==1);
        // Each comparator has its own risk budget.
        e.challenger.balance=ProspectiveScan.INITIAL-ProspectiveScan.LIMIT;
        q=e.plan(batch(end+120000,false,true),end+126000,end+600000);
        ok(q.picked!=null&&q.context.picked==null&&q.context.reason.equals("LIMITE_RISCO"));
        e.invalidate("TESTE");
        time=end+60000;
        for(int i=0;i<10;i++){time+=60000;legacy.commit(time);legacy.resolve(time);legacy.histories[0][0].add(time,-1,false);cm.add(0,0,regime,time,-1);}
        ContextResearch.Signal veto=new ContextResearch.Signal(0,0,1,regime,legacy.histories[0][0],cm.history(0,0,regime),false);
        ok(!veto.eligible()&&veto.gate.equals("VETO_RECENTE"));
        // New parameter variants require 30+50 fresh, non-tie outcomes before eligibility.
        int k=StrategyLab.COUNT;
        for(int i=0;i<79;i++){time+=60000;legacy.commit(time);legacy.resolve(time);cm.add(0,k,regime,time,1);}
        ok(!new ContextResearch.Signal(0,k,1,regime,cm.history(0,k,ContextMemory.GLOBAL),cm.history(0,k,regime),true).eligible());
        time+=60000;legacy.commit(time);legacy.resolve(time);cm.add(0,k,regime,time,1);
        ok(new ContextResearch.Signal(0,k,1,regime,cm.history(0,k,ContextMemory.GLOBAL),cm.history(0,k,regime),true).eligible());
        ok(cm.history(0,k,regime).recent.size()==60&&cm.variantObservations()==80);
        String old2=legacy.encode();ok(ContextMemory.decode(cm.encode(old2),old2,LearningMemory.decode(old2)).variantObservations()==80);
        System.out.println(n+" contextual and comparison checks passed");
    }
}
