package br.dt.iqdemo;

import java.util.*;

/** Independent virtual portfolios, chronological replay only; never executes orders. */
final class M1Ledger {
    static final int SCHEMA=1;
    final String symbol;
    final RecentM1.Trial[][] books=new RecentM1.Trial[8][3];
    long next, batches, minutes, gaps;
    M1Ledger(String symbol){
        if(!RecentM1.allowed(symbol))throw new IllegalArgumentException("Ativo inválido");
        this.symbol=symbol;
        for(int s=0;s<8;s++)for(int g=0;g<3;g++)books[s][g]=new RecentM1.Trial(g);
    }
    static final class Change {
        final long start,end,gap; final int count,skipped;
        Change(long start,long end,long gap,int count,int skipped){
            this.start=start;this.end=end;this.gap=gap;this.count=count;this.skipped=skipped;
        }
    }
    Change append(RecentM1.Result r){
        if(!symbol.equals(r.data.symbol))throw new IllegalArgumentException("Ativo incompatível");
        long first=r.data.end-RecentM1.EVAL*RecentM1.MINUTE;
        if(next!=0&&r.data.end<=next)return new Change(next,next,0,0,RecentM1.EVAL);
        long start=next==0?first:Math.max(next,first);
        long gap=next==0?0:Math.max(0,(first-next)/RecentM1.MINUTE);
        if(start%RecentM1.MINUTE!=0)throw new IllegalArgumentException("Horário inválido");
        int skip=(int)((start-first)/RecentM1.MINUTE);
        if(skip<0||skip>=RecentM1.EVAL)throw new IllegalArgumentException("Janela inválida");
        if(gap>0)for(RecentM1.Trial[] row:books)for(RecentM1.Trial t:row)t.book.step=0;
        for(int i=skip;i<RecentM1.EVAL;i++){
            CandleCsv.Candle bar=r.data.series.rows.get(RecentM1.WARMUP+i);
            int actual=Integer.signum(bar.c.compareTo(bar.o));
            for(int s=0;s<8;s++){
                int d=r.directions[i][s];
                if(d!=0)for(RecentM1.Trial t:books[s])t.accept(actual*d);
            }
        }
        int count=RecentM1.EVAL-skip;
        minutes+=count;gaps+=gap;batches++;next=r.data.end;
        return new Change(start,next,gap,count,skip);
    }
}
