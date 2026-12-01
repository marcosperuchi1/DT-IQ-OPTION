package br.dt.iqdemo;

import java.util.*;

/** Independent virtual portfolios, chronological replay only; never executes orders. */
final class M1Ledger {
    static final int SCHEMA=1;
    final String symbol;
    final RecentM1.Trial[][] books=new RecentM1.Trial[8][3];
    final M1Research research=new M1Research();
    long next, batches, minutes, gaps;
    M1Ledger(String symbol){
        if(!RecentM1.allowed(symbol))throw new IllegalArgumentException("Ativo inválido");
        this.symbol=symbol;
        for(int s=0;s<8;s++)for(int g=0;g<3;g++)books[s][g]=new RecentM1.Trial(g);
    }
    static final class Change {
        final long start,end,gap; final int count,skipped;
        int signals,noSignal;
        // Each row: actual, selected rule (-1 none), eight directions, three ops, three blocks, three net cents.
        final int[][] evidence;
        final int[] ops=new int[3],blocks=new int[3],wins=new int[3],losses=new int[3],ties=new int[3];
        Change(long start,long end,long gap,int count,int skipped){
            this.start=start;this.end=end;this.gap=gap;this.count=count;this.skipped=skipped;
            evidence=new int[count][19];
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
        Change change=new Change(start,r.data.end,gap,RecentM1.EVAL-skip,skip);
        for(int i=skip;i<RecentM1.EVAL;i++){
            CandleCsv.Candle bar=r.data.series.rows.get(RecentM1.WARMUP+i);
            int actual=Integer.signum(bar.c.compareTo(bar.o));
            int[] row=change.evidence[i-skip];
            row[0]=actual;row[1]=research.observe(bar.time.toEpochMilli(),r.directions[i],actual);
            System.arraycopy(r.directions[i],0,row,2,8);
            boolean any=false;
            for(int s=0;s<8;s++){
                int d=r.directions[i][s];
                if(d==0)continue;
                any=true;change.signals++;
                for(int g=0;g<3;g++){
                    RecentM1.Trial t=books[s][g];DemoJournal.Study b=t.book;
                    int before=b.processed, blocked=b.blocked, balance=b.balance;
                    t.accept(actual*d);
                    change.ops[g]+=b.processed-before;change.blocks[g]+=b.blocked-blocked;
                    row[10+g]+=b.processed-before;row[13+g]+=b.blocked-blocked;row[16+g]+=b.balance-balance;
                    if(b.processed>before){
                        if(actual*d>0)change.wins[g]++;else if(actual*d<0)change.losses[g]++;else change.ties[g]++;
                    }
                }
            }
            if(!any)change.noSignal++;
        }
        int count=RecentM1.EVAL-skip;
        minutes+=count;gaps+=gap;batches++;next=r.data.end;
        research.validate(minutes,next);
        return change;
    }
}
