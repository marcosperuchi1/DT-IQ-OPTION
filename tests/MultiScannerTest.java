package br.dt.iqdemo;
import java.util.*;
import java.io.*;
public final class MultiScannerTest{
    static int n;
    static void ok(boolean b){n++;if(!b)throw new AssertionError("Scanner test "+n);}
    static void reject(Runnable r){n++;try{r.run();throw new AssertionError("Expected rejection "+n);}catch(IllegalArgumentException expected){}}
    public static void main(String[] args)throws Exception{
        List<MultiScanner.Market> m=MultiScanner.synthetic();ok(m.size()==6);MultiScanner.check(m);
        ok(!MultiScanner.supported("Digital"));ok(!MultiScanner.supported("Perpétuos"));ok(MultiScanner.supported("Forex"));ok(MultiScanner.fixed("Blitz"));
        reject(()->MultiScanner.check(Collections.singletonList(m.get(0))));
        reject(()->MultiScanner.check(Arrays.asList(m.get(0),m.get(0))));
        MultiScanner.Market a=m.get(0);
        MultiScanner.Market foreign=new MultiScanner.Market("OTHER","Forex",a.series,a.cfg,false);
        reject(()->MultiScanner.check(Arrays.asList(a,foreign)));
        MultiScanner.Market mis=new MultiScanner.Market("OTHER","Forex",new CandleCsv.Series(new ArrayList<>(a.series.rows.subList(1,a.series.rows.size())),0,0,30),a.cfg,true);
        reject(()->MultiScanner.check(Arrays.asList(a,mis)));
        reject(()->MultiScanner.evaluate(m,241));reject(()->MultiScanner.evaluate(m,0));
        MultiScanner.Study s=MultiScanner.evaluate(m,240);ok(s.split==1680);ok(s.end==2160);ok(s.scores.size()==36);
        ok(s.entries.size()+s.skipped+s.stoppedSteps==480);ok(s.entries.size()==s.wins+s.losses+s.ties);ok(s.dd<=MultiScanner.DD+1e-8);ok(s.equity>=900-1e-8);
        double equity=MultiScanner.INITIAL;String last="";
        for(MultiScanner.Entry e:s.entries){ok(e.entryTime.compareTo(last)>0);last=e.entryTime;ok(e.exitTime.compareTo(e.entryTime)>0);ok(e.signalTime.equals(e.entryTime));equity=StrategyEngine.money(equity+e.net);ok(Math.abs(equity-e.balance)<1e-7);}
        ok(Math.abs(equity-s.equity)<1e-7);
        MultiScanner.Study small=MultiScanner.evaluate(m,60);ok(small.end==1800);ok(small.entries.size()<=s.entries.size());
        for(int i=0;i<small.entries.size();i++){ok(small.entries.get(i).entryTime.equals(s.entries.get(i).entryTime));ok(small.entries.get(i).market.equals(s.entries.get(i).market));}
        MultiScanner.Score score=new MultiScanner.Score(a,0);for(int i=0;i<60;i++)score.add(1,i<30);score.finish();ok(score.eligible);ok(score.score==1);
        MultiScanner.Score bad=new MultiScanner.Score(a,0);for(int i=0;i<60;i++)bad.add(i<30?1:-.1,i<30);bad.finish();ok(!bad.eligible);
        MultiScanner.Score low=new MultiScanner.Score(a,1);for(int i=0;i<59;i++)low.add(1,i<29);low.finish();ok(!low.eligible);
        ok(MultiScanner.choose(Collections.emptyList(),60)==null);
        // Conflicting eligible directions exclude an entire market at a given instant.
        MultiScanner.Score other=new MultiScanner.Score(a,1);for(int i=0;i<60;i++)other.add(1,i<30);other.finish();
        a.indicators.directions[0][60]=1;a.indicators.directions[1][60]=-1;
        ok(MultiScanner.choose(Arrays.asList(score,other),60)==null);
        ok(MultiScanner.choose(Collections.singletonList(score),60).direction==1);
        m.set(0,new MultiScanner.Market(a.asset,a.mode,a.series,a.cfg,true));
        // Calibration scores do not depend on changes in evaluation candles.
        List<MultiScanner.Market> altered=new ArrayList<>();
        for(MultiScanner.Market old:m){
            ArrayList<CandleCsv.Candle> rows=new ArrayList<>(old.series.rows);
            for(int i=1680;i<rows.size();i++){CandleCsv.Candle c=rows.get(i);rows.set(i,new CandleCsv.Candle(new String[]{c.time.toString(),"100","102","98","99"}));}
            altered.add(new MultiScanner.Market(old.asset,old.mode,new CandleCsv.Series(rows,0,0,30),old.cfg,true));
        }
        MultiScanner.Study changed=MultiScanner.evaluate(altered,240);
        for(int i=0;i<s.scores.size();i++){ok(s.scores.get(i).score==changed.scores.get(i).score);ok(s.scores.get(i).eligible==changed.scores.get(i).eligible);}
        System.out.println(n+" multi scanner checks passed");
    }
}
