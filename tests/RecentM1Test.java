package br.dt.iqdemo;
import java.util.*;
public final class RecentM1Test{
    static int n;static void ok(boolean b){n++;if(!b)throw new AssertionError("Recent M1 check "+n);}
    static void bad(Runnable r){n++;try{r.run();throw new AssertionError("Rejection expected");}catch(IllegalArgumentException e){}}
    static final long NOW=1767225600123L;
    static ArrayList<String[]> rows(){
        ArrayList<String[]> a=new ArrayList<>();long t=RecentM1.endExclusive(NOW)-RecentM1.ROWS*60000L;
        for(CandleCsv.Candle b:ShortDemo.artificial().rows){
            a.add(new String[]{Long.toString(t),b.o.toPlainString(),b.h.toPlainString(),b.l.toPlainString(),b.c.toPlainString(),Long.toString(t+59999)});
            t+=60000;
        }return a;
    }
    public static void main(String[] args){
        ok(RecentM1.allowed("BTCUSDT"));ok(!RecentM1.allowed("BTCUSDT&x=1"));bad(()->RecentM1.url("BTCUSDT&x=1",NOW));bad(()->RecentM1.epoch("1767225600123000"));
        long end=RecentM1.endExclusive(NOW);ok(end==1767225540000L);ok(RecentM1.url("BTCUSDT",NOW).endsWith("&endTime="+(end-1)+"&limit=600"));
        RecentM1.Snapshot a=new RecentM1.Snapshot("BTCUSDT",NOW,rows());
        ok(a.series.rows.size()==600);ok(a.series.rows.get(599).time.toEpochMilli()==end-60000);ok(a.series.rows.get(0).time.toEpochMilli()==end-36000000L);
        ok(a.digest.matches("[0-9a-f]{64}"));ok(a.digest.equals(new RecentM1.Snapshot("BTCUSDT",NOW,rows()).digest));
        ArrayList<String[]> x=rows();x.remove(10);bad(()->new RecentM1.Snapshot("BTCUSDT",NOW,x));
        ArrayList<String[]> y=rows();y.get(200)[0]=y.get(199)[0];bad(()->new RecentM1.Snapshot("BTCUSDT",NOW,y));
        ArrayList<String[]> z=rows();z.get(599)[5]=Long.toString(NOW+1);bad(()->new RecentM1.Snapshot("BTCUSDT",NOW,z));
        ArrayList<String[]> q=rows();q.get(20)[2]="0";bad(()->new RecentM1.Snapshot("BTCUSDT",NOW,q));
        bad(()->new RecentM1.Result(a,4));
        for(int minutes:new int[]{5,10,15}){
            RecentM1.Result r=new RecentM1.Result(a,minutes);
            ok(r.windows.size()==240/minutes);ok(r.windows.get(0).start==360);
            for(RecentM1.Window w:r.windows){
                ShortDemo.Replay replay=new ShortDemo.Replay(a.series,w.start,minutes,7);
                while(!replay.finished()){int d=replay.prepare();replay.enter(d);replay.finishBar();}
                for(int s=0;s<8;s++){
                    ok(w.signals[s]+w.abstain[s]==minutes);
                    RecentM1.Trial g0=w.trials[s][0];ShortDemo.Book b=replay.books[s];
                    ok(g0.book.balance==b.balance&&g0.book.drawdown==b.drawdown&&g0.costs==b.fees&&g0.book.processed==b.trades.size());
                    for(int g=0;g<3;g++){
                        RecentM1.Trial t=w.trials[s][g];
                        ok(t.book.balance>=980000&&t.book.drawdown<=20000);
                        ok(t.book.processed+t.book.blocked==w.signals[s]);ok(t.book.processed==t.book.win+t.book.loss+t.book.tie);
                    }
                }
            }
            for(int s=0;s<8;s++)for(int g=0;g<3;g++){
                RecentM1.Total t=r.totals[s][g];ok(t.signals+t.abstain==240);ok(t.n+t.blocked==t.signals);ok(t.firstNet+t.lastNet==t.net&&t.firstN+t.lastN==t.n);ok(t.windows==r.windows.size());ok(t.positiveWindows+t.negativeWindows+t.zeroWindows==t.windows);
            }
            for(int i=0;i<240;i++)ok(Arrays.equals(r.directions[i],ShortDemo.signals(a.series.rows.subList(0,360+i),360+i)));
        }
        System.out.println(n+" recent M1 checks passed");
    }
}
