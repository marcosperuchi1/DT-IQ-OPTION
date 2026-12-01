package br.dt.iqdemo;
import java.util.*;
public final class ShortDemoTest{
    static int n;static void ok(boolean b){n++;if(!b)throw new AssertionError("Short DEMO check "+n);}
    static void bad(Runnable r){n++;try{r.run();throw new AssertionError("Expected failure");}catch(IllegalArgumentException|IllegalStateException expected){}}
    static CandleCsv.Candle bar(String o,String c){return new CandleCsv.Candle(new String[]{"2025-01-01T00:00:00Z",o,"2","0.5",c});}
    public static void main(String[] args){
        ok(ShortDemo.WIN==1955);ok(ShortDemo.LOSS==-2500);ok(ShortDemo.TIE==-25);
        ok(ShortDemo.outcome(bar("1","1.1"),1)==1955);ok(ShortDemo.outcome(bar("1","1.1"),-1)==-2500);ok(ShortDemo.outcome(bar("1","1"),1)==-25);
        ShortDemo.Book b=new ShortDemo.Book();
        for(int i=0;i<8;i++){ok(b.can());b.add(bar("1","1.1"),-1);}
        ok(!b.can());ok(b.balance==980000);ok(b.drawdown==20000);ok(b.losses==8);ok(b.fees==200);bad(()->b.add(bar("1","1.1"),-1));
        ShortDemo.Book c=new ShortDemo.Book();c.add(bar("1","1.1"),1);c.add(bar("1","1.1"),-1);c.add(bar("1","1"),1);ok(c.net()==-570);ok(c.net()==c.grossProfit-c.grossLoss-c.fees);ok(c.drawdown==2525);
        ok(ShortDemo.clickAllowed(true,true,true,true,true,true,1,1));
        for(int i=0;i<6;i++){boolean[] x={true,true,true,true,true,true};x[i]=false;ok(!ShortDemo.clickAllowed(x[0],x[1],x[2],x[3],x[4],x[5],1,1));}
        ok(!ShortDemo.clickAllowed(true,true,true,true,true,true,-1,1));ok(!ShortDemo.clickAllowed(true,true,true,true,true,true,0,0));
        CandleCsv.Series s=ShortDemo.artificial();ok(s.rows.size()==600);
        for(int end=100;end<300;end++){
            int[] a=ShortDemo.signals(s.rows,end),z=ShortDemo.signals(s.rows.subList(0,end),end);ok(Arrays.equals(a,z));for(int v:a)ok(v>=-1&&v<=1);
        }
        bad(()->ShortDemo.signals(s.rows,99));bad(()->new ShortDemo.Replay(s,100,4,0));bad(()->new ShortDemo.Replay(s,599,5,0));
        for(int minutes:new int[]{5,10,15})for(int k=0;k<8;k++){
            ShortDemo.Replay replay=new ShortDemo.Replay(s,100,minutes,k);ok(replay.visible().size()==38);
            for(int i=0;i<minutes;i++){
                int d=replay.prepare();bad(()->replay.enter(d==0?1:0));replay.enter(d);bad(()->replay.enter(d));replay.finishBar();ok(replay.done==i+1);
            }
            ok(replay.finished());bad(()->replay.prepare());
            for(ShortDemo.Book book:replay.books){ok(book.trades.size()<=minutes);ok(book.net()==book.grossProfit-book.grossLoss-book.fees);ok(book.drawdown<=ShortDemo.LIMIT);ok(book.balance>=ShortDemo.INITIAL-ShortDemo.LIMIT);ok(book.trades.size()+book.skips+book.riskBlocks==minutes);}
        }
        ShortDemo.Replay interrupted=new ShortDemo.Replay(s,100,5,7);int d=interrupted.prepare();interrupted.enter(d);interrupted.stop();ok(interrupted.done==0);ok(interrupted.finished());
        for(ShortDemo.Book book:interrupted.books){ok(book.balance==ShortDemo.INITIAL);ok(book.trades.isEmpty());}
        System.out.println(n+" short DEMO checks passed");
    }
}
