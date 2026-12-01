package br.dt.iqdemo;
import java.util.*;
public final class M1LedgerTest{
    static void ok(boolean b){if(!b)throw new AssertionError("M1 ledger check");}
    static RecentM1.Result sample(String s,long now){
        ArrayList<String[]> rows=new ArrayList<>();
        long t=RecentM1.endExclusive(now)-RecentM1.ROWS*60000L;
        for(CandleCsv.Candle b:ShortDemo.artificial().rows){
            rows.add(new String[]{Long.toString(t),b.o.toPlainString(),b.h.toPlainString(),b.l.toPlainString(),b.c.toPlainString(),Long.toString(t+59999)});t+=60000;
        }
        return new RecentM1.Result(new RecentM1.Snapshot(s,now,rows),5);
    }
    public static void main(String[] args){
        long now=1767225600123L;M1Ledger l=new M1Ledger("BTCUSDT");
        RecentM1.Result a=sample("BTCUSDT",now);
        M1Ledger.Change x=l.append(a);
        ok(x.count==240&&x.skipped==0&&x.gap==0&&l.batches==1&&l.minutes==240);
        ok(l.research.candles==240);
        for(int g=0;g<3;g++){
            ok(x.ops[g]+x.blocks[g]==x.signals);
            int opsSum=0,blockSum=0,netSum=0,booksNet=0;
            for(int[] row:x.evidence){opsSum+=row[10+g];blockSum+=row[13+g];netSum+=row[16+g];}
            for(int s=0;s<8;s++)booksNet+=l.books[s][g].book.balance-DemoJournal.INITIAL;
            ok(opsSum==x.ops[g]&&blockSum==x.blocks[g]&&netSum==booksNet);
        }
        ok(x.evidence.length==240);
        int b=l.books[7][0].book.balance,ops=l.books[7][0].book.processed;
        x=l.append(a);ok(x.count==0&&l.batches==1&&l.books[7][0].book.balance==b&&l.books[7][0].book.processed==ops);
        x=l.append(sample("BTCUSDT",now+10*60000L));ok(x.count==10&&x.skipped==230&&x.gap==0&&l.minutes==250&&l.research.candles==250);
        x=l.append(sample("BTCUSDT",now+300*60000L));ok(x.count==240&&x.gap==50&&l.gaps==50&&l.batches==3);
        x=l.append(a);ok(x.count==0&&l.batches==3);
        for(RecentM1.Trial[] row:l.books)for(RecentM1.Trial t:row){
            ok(t.book.balance>=980000&&t.book.drawdown<=20000);
            ok(t.book.processed==t.book.win+t.book.loss+t.book.tie);
        }
        try{l.append(sample("ETHUSDT",now));throw new AssertionError("Ativo diferente");}catch(IllegalArgumentException expected){}
        System.out.println("M1 ledger: dedup, chronological append, gaps and risk checks passed");
    }
}
