package br.dt.iqdemo;
import java.util.*;
import java.time.Instant;
public final class FrameStudyTest{
    static int n;static void ok(boolean b){if(!b)throw new AssertionError("frame "+(n+1));n++;}
    static void rejects(Runnable r){try{r.run();throw new AssertionError("accepted invalid");}catch(IllegalArgumentException expected){n++;}}
    static final long E=ProspectiveScanTest.END,M=60000L;
    static FrameStudy.Sample sample(int f,int a,long end){
        List<CandleCsv.Candle> rows=new ArrayList<>();boolean[] traded=new boolean[600];Arrays.fill(traded,true);
        for(int i=0;i<600;i++)rows.add(new CandleCsv.Candle(new String[]{Instant.ofEpochMilli(end-(600-i)*FrameStudy.FRAMES[f]*M).toString(),"1.000","1.002","0.999","1.001"}));
        FrameStudy.Sample s=new FrameStudy.Sample(f,a,end,rows,traded,"0".repeat(64));Arrays.fill(s.signals,0);s.signals[0]=1;s.signals[1]=-1;return s;
    }
    public static void main(String[] args){
        FrameStudy.Memory m=new FrameStudy.Memory();FrameStudy s=new FrameStudy(m);
        FrameStudy.Sample[] rows=new FrameStudy.Sample[6];rows[0]=sample(0,0,E);
        ok(s.plan(0,E,E+55000,E+240*M,rows)==null);
        ok(s.plan(0,E+M,E+M+6000,E+240*M,rows)==null);
        FrameStudy.Trial t=s.plan(0,E,E+6000,E+240*M,rows);ok(t!=null&&t.target==E+M&&t.expiry==E+6*M&&m.issued[0]==2);
        ok(s.plan(0,E,E+7000,E+240*M,rows)==null);
        s.settle(ProspectiveScanTest.batch(E+6*M,false,true,false),E+6*M+6000);ok(m.resolved[0]==0);
        ok(s.confirm(t,E+8000));s.settle(ProspectiveScanTest.batch(E+5*M,false,true,false),E+5*M+6000);ok(m.resolved[0]==0);
        s.settle(ProspectiveScanTest.batch(E+6*M,false,true,false),E+6*M+6000);
        ok(m.resolved[0]==2&&m.pending(0)==0&&t.code[0]==1&&t.entries[0].time.toEpochMilli()==t.target&&t.exits[0].time.toEpochMilli()==t.expiry-M);
        ok(m.records.get(FrameStudy.key(0,0,0,rows[0].regime)).stats.wins==1&&m.records.get(FrameStudy.key(0,0,1,rows[0].regime)).stats.losses==1);
        s.settle(ProspectiveScanTest.batch(E+7*M,false,true,false),E+7*M+6000);ok(m.resolved[0]==2);
        FrameStudy.Sample[] r15=new FrameStudy.Sample[6];r15[0]=sample(1,0,E+15*M);
        FrameStudy.Trial q=s.plan(1,E+15*M,E+15*M+6000,E+240*M,r15);ok(q!=null&&q.expiry==E+31*M&&s.confirm(q,E+15*M+7000));
        s.settle(ProspectiveScanTest.batch(q.expiry,false,true,true),q.expiry+6000);ok(m.missing[1]==2&&m.resolved[1]==0);
        FrameStudy.Sample[] r30=new FrameStudy.Sample[6];r30[0]=sample(2,0,E+30*M);
        FrameStudy.Trial x=s.plan(2,E+30*M,E+30*M+6000,E+240*M,r30);ok(x!=null&&x.expiry==E+61*M&&s.confirm(x,E+30*M+7000));
        String raw=m.encode();FrameStudy.Memory restored=FrameStudy.Memory.decode(CheckpointStorage.unpack(CheckpointStorage.pack(raw)));ok(restored.encode().equals(raw));restored.abandon();ok(restored.censored[2]==2&&restored.pending(2)==0);
        s.stop(E+32*M);ok(m.censored[2]==2&&m.pending(2)==0);s.settle(ProspectiveScanTest.batch(E+61*M,false,true,false),E+61*M+6000);ok(m.resolved[2]==0);
        rejects(()->FrameStudy.Memory.decode(raw+"x"));ok(FrameStudy.Memory.decode(m.encode()).encode().equals(m.encode()));
        System.out.println(n+" native chart, exact expiry, shadow and checkpoint checks passed");
    }
}
