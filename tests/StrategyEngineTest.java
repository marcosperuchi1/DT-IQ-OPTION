package br.dt.iqdemo;
import java.io.*;
import java.util.*;
import java.nio.charset.StandardCharsets;
public class StrategyEngineTest{
    static int n;
    static void ok(boolean b){n++;if(!b)throw new AssertionError("Engine test "+n);}
    static void close(double a,double b){ok(Math.abs(a-b)<1e-5);}
    static CandleCsv.Series parse(String s)throws Exception{return CandleCsv.parse(new ByteArrayInputStream(s.getBytes(StandardCharsets.UTF_8)),60);}
    static CandleCsv.Series small(String moves)throws Exception{
        StringBuilder b=new StringBuilder(CandleCsv.HEADER).append('\n');java.time.Instant t=java.time.Instant.parse("2025-01-02T12:00:00Z");
        for(int i=0;i<moves.length();i++){
            String end=moves.charAt(i)=='W'?"101":moves.charAt(i)=='L'?"99":"100";
            b.append(t.plusSeconds(60L*i)).append(",100,102,98,").append(end).append('\n');
        }return parse(b.toString());
    }
    static StrategyEngine.Run simulate(String moves,int policy,StrategyEngine.Config cfg)throws Exception{
        CandleCsv.Series s=small(moves);int[] d=new int[s.rows.size()];Arrays.fill(d,1);return StrategyEngine.run(s,d,0,policy,cfg,0,s.rows.size(),"TEST");
    }
    public static void main(String[] args)throws Exception{
        StrategyEngine.Config c=new StrategyEngine.Config(80,0,10);
        StrategyEngine.Run fixed=simulate("TLLW",1,c),g=simulate("TLLW",2,c);
        ok(fixed.trades==3);close(fixed.net(),-6);ok(g.trades==3);
        close(g.samples.get(0).stake,5);close(g.samples.get(1).stake,11.25);close(g.samples.get(2).stake,25.32);close(g.net(),4.006);
        ok(g.stageTrades[0]==1&&g.stageTrades[1]==1&&g.stageTrades[2]==1);
        ok(g.cyclesWon==1);ok(fixed.cyclesLost==1);ok(g.afterLoss==2&&g.winAfterLoss==1);ok(g.afterTwoLoss==1&&g.winAfterTwoLoss==1);
        StrategyEngine.Run allLoss=simulate("TLLLL",2,c);ok(allLoss.stageTrades[0]==2);ok(allLoss.cyclesLost==1&&allLoss.cyclesInterrupted==1);ok(allLoss.maxLossStreak==4);
        StrategyEngine.Run tie=simulate("TTW",2,c);ok(tie.ties==1&&tie.wins==1);ok(tie.stageTrades[1]==0);close(tie.net(),4);
        StrategyEngine.Run fees=simulate("TWT",1,new StrategyEngine.Config(80,1,10));close(fees.net(),3.90);close(fees.costs,.1);ok(fees.losses==1);
        StrategyEngine.Run linear=simulate("TWL",0,c);close(linear.net(),-.2);close(linear.costs,.2);
        StrategyEngine.Run cap=simulate("TLLWWW",2,new StrategyEngine.Config(10,0,10));ok(cap.trades==1);ok(cap.stop.equals("LIMITE_EXPOSICAO"));ok(cap.skippedRisk==4);
        StrategyEngine.Run dd=simulate("T"+String.join("",Collections.nCopies(100,"L")),1,c);ok(dd.trades==20);ok(dd.stop.equals("LIMITE_DRAWDOWN_FECHAMENTO"));close(dd.maxDD,.1);
        for(double x:new double[]{Double.NaN,Double.POSITIVE_INFINITY,0,101}){n++;try{new StrategyEngine.Config(x,0,0);throw new AssertionError("invalid config");}catch(IllegalArgumentException expected){}}
        CandleCsv.Series s=parse(StrategyEngine.synthetic());ok(s.rows.size()==1200);ok(s.gapCount==0);
        StrategyEngine.Study study=StrategyEngine.evaluate(s,c);ok(study.runs.size()==36);ok(study.split==840);
        for(StrategyEngine.Run r:study.runs){
            ok(r.trades==r.wins+r.losses+r.ties);ok(r.trades==r.curve.size()-1);ok(Double.isFinite(r.net()));ok(r.maxStake<=(r.policy.equals("LINEAR_FIXO")?100:30));ok(r.samples.size()<=40);
            for(StrategyEngine.Trade t:r.samples){ok(t.index>=Math.max(1,r.from)&&t.index<r.to);ok(StrategyEngine.contiguous(s,t.index-1,t.index));}
        }
        // Prefix invariance: appending future data cannot change past signals or indicators.
        List<CandleCsv.Candle> prefix=new ArrayList<>(s.rows.subList(0,350));CandleCsv.Series part=new CandleCsv.Series(prefix,0,0,60);
        StrategyEngine.Indicators a=new StrategyEngine.Indicators(part),b=study.indicators;
        for(int i=0;i<350;i++){close(a.e9[i],b.e9[i]);close(a.rsi[i],b.rsi[i]);close(a.atr[i],b.atr[i]);for(int k=0;k<6;k++)ok(a.directions[k][i]==b.directions[k][i]);}
        for(int i=0;i<59;i++)for(int k=0;k<6;k++)ok(a.directions[k][i]==0);
        List<CandleCsv.Candle> gapped=new ArrayList<>(s.rows.subList(0,100));gapped.addAll(s.rows.subList(102,200));CandleCsv.Series gap=new CandleCsv.Series(gapped,2,1,60);
        StrategyEngine.Indicators gi=new StrategyEngine.Indicators(gap);ok(gi.age[100]==1);ok(gi.age[158]==59);for(int k=0;k<6;k++)ok(gi.directions[k][158]==0);
        int[] all=new int[gap.rows.size()];Arrays.fill(all,1);StrategyEngine.Run gr=StrategyEngine.run(gap,all,0,1,c,99,103,"TEST");ok(gr.skippedGap==1);ok(gr.trades==3);
        n++;try{StrategyEngine.evaluate(parse(CandleCsv.EXAMPLE),c);throw new AssertionError("short data");}catch(IllegalArgumentException expected){}
        System.out.println(n+" strategy engine tests passed");
    }
}
