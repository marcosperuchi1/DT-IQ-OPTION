package br.dt.iqdemo;

import java.io.*;
import java.time.Instant;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;

// Fixed, bounded public Spot snapshot. No account, order endpoint or private data.
final class RecentM1 {
    static final String VERSION="0.9.5-research-v1", BASE="https://data-api.binance.vision/api/v3/";
    static final String[] SYMBOLS={"BTCUSDT","ETHUSDT","SOLUSDT"};
    static final int ROWS=600,WARMUP=360,EVAL=240;
    static final long MINUTE=60000L;
    private RecentM1(){}
    static boolean allowed(String s){return Arrays.asList(SYMBOLS).contains(s);}
    static long epoch(String s){
        if(s==null||!s.matches("[0-9]{13}"))throw new IllegalArgumentException("Timestamp em milissegundos inválido");
        long t=Long.parseLong(s);
        if(t<1577836800000L||t>=4102444800000L)throw new IllegalArgumentException("Horário fora do intervalo");
        return t;
    }
    // Leave a complete minute of lag after the most recent requested candle.
    static long endExclusive(long serverMs){
        epoch(Long.toString(serverMs));
        return serverMs/MINUTE*MINUTE-MINUTE;
    }
    static String url(String symbol,long serverMs){
        if(!allowed(symbol))throw new IllegalArgumentException("Ativo não permitido");
        long end=endExclusive(serverMs);
        return BASE+"klines?symbol="+symbol+"&interval=1m&startTime="+(end-ROWS*MINUTE)+"&endTime="+(end-1)+"&limit="+ROWS;
    }
    static String sha(String s){
        try{byte[] a=MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8));StringBuilder b=new StringBuilder();for(byte v:a)b.append(String.format(Locale.ROOT,"%02x",v&255));return b.toString();}
        catch(Exception e){throw new IllegalStateException("SHA-256 indisponível",e);}
    }
    static final class Snapshot{
        final String symbol,csv,digest;final long serverMs,end;final CandleCsv.Series series;
        Snapshot(String symbol,long serverMs,List<String[]> rows){
            if(!allowed(symbol)||rows==null||rows.size()!=ROWS)throw new IllegalArgumentException("Amostra deve conter exatamente 600 candles");
            this.symbol=symbol;this.serverMs=serverMs;end=endExclusive(serverMs);
            ArrayList<CandleCsv.Candle> bars=new ArrayList<>();StringBuilder b=new StringBuilder(CandleCsv.HEADER).append('\n');
            long first=end-ROWS*MINUTE;
            for(int i=0;i<ROWS;i++){
                String[] r=rows.get(i);
                if(r==null||r.length!=6)throw new IllegalArgumentException("Formato de candle inválido");
                long t=epoch(r[0]),close=epoch(r[5]);
                if(t!=first+i*MINUTE||close!=t+MINUTE-1||close>=serverMs)throw new IllegalArgumentException("Candles fora da janela, incompletos, duplicados ou com lacunas");
                CandleCsv.Candle c=new CandleCsv.Candle(new String[]{Instant.ofEpochMilli(t).toString(),r[1],r[2],r[3],r[4]});
                bars.add(c);
                b.append(c.time).append(',').append(c.o.toPlainString()).append(',').append(c.h.toPlainString()).append(',').append(c.l.toPlainString()).append(',').append(c.c.toPlainString()).append('\n');
            }
            series=new CandleCsv.Series(bars,0,0,60);csv=b.toString();digest=sha(csv);
        }
    }
    // Descriptive replay only. A fresh virtual book for each session and model.
    static final class Trial{
        final DemoJournal.Study book;
        int costs;
        Trial(int level){book=new DemoJournal.Study(level);}
        void accept(int outcome){
            int before=book.processed,factor=1<<book.step;
            book.accept(outcome);
            if(book.processed>before)costs+=ShortDemo.FEE*factor;
        }
    }
    static final class Window{
        final int start,minutes;final Trial[][] trials=new Trial[8][3];final int[] abstain=new int[8],signals=new int[8];
        Window(int start,int minutes){this.start=start;this.minutes=minutes;for(int i=0;i<8;i++)for(int g=0;g<3;g++)trials[i][g]=new Trial(g);}
    }
    static final class Total{
        int n,wins,losses,ties,blocked,signals,abstain,costs,maxDrawdown,bestWindow=Integer.MIN_VALUE,worstWindow=Integer.MAX_VALUE,positiveWindows,negativeWindows,zeroWindows,windows,firstN,lastN;
        long net,firstNet,lastNet;
        void add(Window w,int s,int g,boolean first){
            Trial t=w.trials[s][g];DemoJournal.Study b=t.book;int p=b.balance-ShortDemo.INITIAL;
            windows++;n+=b.processed;wins+=b.win;losses+=b.loss;ties+=b.tie;blocked+=b.blocked;signals+=w.signals[s];abstain+=w.abstain[s];costs+=t.costs;
            maxDrawdown=Math.max(maxDrawdown,b.drawdown);bestWindow=Math.max(bestWindow,p);worstWindow=Math.min(worstWindow,p);net+=p;
            if(p>0)positiveWindows++;else if(p<0)negativeWindows++;else zeroWindows++;
            if(first){firstN+=b.processed;firstNet+=p;}else{lastN+=b.processed;lastNet+=p;}
        }
    }
    static final class Result{
        final Snapshot data;final int minutes;final List<Window> windows=new ArrayList<>();final Total[][] totals=new Total[8][3];final int[][] directions=new int[EVAL][8];
        Result(Snapshot data,int minutes){
            if(data==null||!(minutes==5||minutes==10||minutes==15))throw new IllegalArgumentException("Duração inválida");
            this.data=data;this.minutes=minutes;
            for(int s=0;s<8;s++)for(int g=0;g<3;g++)totals[s][g]=new Total();
            for(int i=WARMUP;i<ROWS;i+=minutes){
                if(Thread.currentThread().isInterrupted())throw new IllegalStateException("Pesquisa cancelada");
                Window w=new Window(i,minutes);
                for(int k=i;k<i+minutes;k++){
                    int[] d=ShortDemo.signals(data.series.rows,k);directions[k-WARMUP]=d.clone();
                    CandleCsv.Candle bar=data.series.rows.get(k);
                    for(int s=0;s<8;s++){
                        if(d[s]==0){w.abstain[s]++;continue;}
                        w.signals[s]++;
                        int sign=Integer.signum(bar.c.compareTo(bar.o))*d[s];
                        for(Trial t:w.trials[s])t.accept(sign);
                    }
                }
                windows.add(w);
                for(int s=0;s<8;s++)for(int g=0;g<3;g++)totals[s][g].add(w,s,g,i<WARMUP+EVAL/2);
            }
        }
    }
}
