package br.dt.iqdemo;
import java.util.*;
import java.time.Instant;
public final class ProspectiveScanTest{
    static int n;static void ok(boolean x){if(!x)throw new AssertionError("prospective "+(n+1));n++;}
    static final long END=Instant.parse("2025-01-01T10:00:00Z").toEpochMilli();
    static ProspectiveScan.Market market(int asset,long end,boolean train,boolean up){
        List<CandleCsv.Candle> bars=new ArrayList<>();boolean[] traded=new boolean[600];Arrays.fill(traded,true);
        for(int i=0;i<600;i++){
            String o=up?"1.0000":"1.0010",c=up?"1.0010":"1.0000";
            bars.add(new CandleCsv.Candle(new String[]{Instant.ofEpochMilli(end-(600-i)*60000L).toString(),o,"1.0011","0.9999",c}));
        }
        ProspectiveScan.Market m=new ProspectiveScan.Market(asset,end,bars,traded,train,"0".repeat(64));
        Arrays.fill(m.directions,0);m.directions[0]=1;
        if(train){for(int k=0;k<8;k++){m.historical[k].wins=0;m.historical[k].losses=0;m.historical[k].ties=0;}m.historical[0].wins=40;m.historical[0].losses=asset==0?10:20;}
        return m;
    }
    static ProspectiveScan.Batch batch(long end,boolean train,boolean up,boolean missing){
        ProspectiveScan.Market[] m=new ProspectiveScan.Market[6];String[] s=new String[6];Arrays.fill(s,"OK");
        for(int i=0;i<6;i++)if(i!=0||!missing)m[i]=market(i,end,train,up);
        return new ProspectiveScan.Batch(end+4000,end+5000,end,m,s);
    }
    public static void main(String[] args){
        ProspectiveScan e=new ProspectiveScan();ProspectiveScan.Batch b=batch(END,true,true,false);
        ok(e.plan(b,END+59000,END+600000)==null);
        ProspectiveScan.Round r=e.plan(b,END+6000,END+600000);
        ok(r!=null&&r.picked.asset==0&&r.candidates.size()==6&&r.target==END+60000&&r.decision<r.target);
        ok(e.pickedStats.n()==0&&e.balance==ProspectiveScan.INITIAL);
        ok(e.plan(b,END+7000,END+600000)==null);
        ok(!e.settle(b,END+8000)&&e.pickedStats.n()==0);
        ok(!e.settle(batch(END+120000,false,true,false),END+126000));
        ok(e.confirmPersisted(r,END+7000));
        ok(!e.confirmPersisted(r,END+8000));
        ok(e.settle(batch(END+120000,false,true,false),END+126000));
        ok(e.balance==ProspectiveScan.INITIAL+ProspectiveScan.WIN&&e.pickedStats.wins==1&&e.shadow[5][0].wins==1);
        ok(!e.settle(batch(END+120000,false,true,false),END+127000));
        LearningMemory restored=LearningMemory.decode(e.memory.encode());
        ProspectiveScan restarted=new ProspectiveScan(restored);
        ok(restored.observations()==6&&restored.selected()==1&&restarted.balance==ProspectiveScan.INITIAL);
        ok(restarted.plan(b,END+6000,END+600000)==null);
        ProspectiveScan.Round next=restarted.plan(batch(END+120000,false,true,false),END+126000,END+600000);
        ok(next!=null&&next.picked.n==51&&next.picked.basis.equals("HISTORICO_E_MEMORIA")&&next.picked.wins==41);
        ok(e.plan(b,END+6000,END+600000)==null);
        r=e.plan(batch(END+120000,false,true,false),END+126000,END+600000);
        ok(r!=null&&r.picked.basis.equals("HISTORICO_E_MEMORIA")&&r.picked.n==51&&r.picked.wins==41);
        ok(e.rounds.get(0).picked.n==50&&e.base[0][0].n()==50&&e.shadow[0][0].n()==1);
        ok(e.confirmPersisted(r,END+127000));
        ok(e.settle(batch(END+240000,false,false,true),END+246000)&&e.uncertain&&e.unresolved==1&&e.pickedStats.n()==1);
        ok(e.plan(batch(END+240000,false,true,false),END+246000,END+600000)==null);
        e=new ProspectiveScan();e.balance=ProspectiveScan.INITIAL-ProspectiveScan.LIMIT+ProspectiveScan.RISK-1;
        r=e.plan(b,END+6000,END+600000);ok(r!=null&&r.picked==null&&r.reason.equals("LIMITE_RISCO"));ok(e.confirmPersisted(r,END+7000));
        ok(e.settle(batch(END+120000,false,true,false),END+126000)&&e.pickedStats.n()==0&&e.shadow[0][0].wins==1);
        e=new ProspectiveScan();ok(e.plan(b,END+6000,END+120000)==null);
        r=e.plan(b,END+6000,END+600000);ok(e.confirmPersisted(r,END+7000));e.stop("PAROU");ok(e.unresolved==1&&e.pickedStats.n()==0);
        e=new ProspectiveScan();r=e.plan(b,END+6000,END+600000);ok(!e.confirmPersisted(r,r.target-4999));e.invalidate("ATRASO");ok(r.picked!=null&&r.persistedAt==0&&e.pending==null&&e.pickedStats.n()==0);
        e=new ProspectiveScan();
        r=e.plan(b,END+6000,END+600000);e.invalidate("TESTE");
        for(int i=0;i<30;i++)e.memory.histories[0][0].add(END+60000L*(i-30),-1,false);
        r=e.plan(batch(END+120000,false,true,false),END+126000,END+600000);
        ok(r!=null&&r.picked!=null&&r.picked.asset!=0);
        ProspectiveScan.Candidate zero=r.candidates.get(0);
        ok(zero.basis.equals("MEMORIA_PROSPECTIVA_RECENTE")&&zero.n==30&&!zero.eligible);
        System.out.println(n+" prospective checks passed");
    }
}
