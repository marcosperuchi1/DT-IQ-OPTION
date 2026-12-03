package br.dt.iqdemo;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import java.time.Instant;
import org.json.*;

/** Only public GET endpoints. Native 5m/15m/30m snapshots on newly closed boundaries. */
final class FrameFeed {
    static final class Result{
        final ProspectiveScan.Batch minute;final FrameStudy.Sample[][] samples;final String[][] status;final boolean[] attempted;
        Result(ProspectiveScan.Batch b,FrameStudy.Sample[][] s,String[][] status,boolean[] tried){minute=b;samples=s;this.status=status;attempted=tried;}
    }
    static final class Item{
        final int frame,asset;
        final ProspectiveScan.Market minute;final FrameStudy.Sample sample;final String status;
        Item(int f,int a,ProspectiveScan.Market m,FrameStudy.Sample s,String status){frame=f;asset=a;minute=m;sample=s;this.status=status;}
    }
    static FrameStudy.Sample nativeSample(int f,int a,long end)throws Exception{
        int minutes=FrameStudy.FRAMES[f],n=FrameStudy.N;long step=minutes*FrameStudy.M,first=end-n*step;
        String url=RecentM1.BASE+"klines?symbol="+ProspectiveScan.SYMBOLS[a]+"&interval="+minutes+"m&startTime="+first+"&endTime="+(end-1)+"&limit="+n;
        JSONArray arr=new JSONArray(RecentM1Public.get(url,CandleCsv.MAX_BYTES));
        if(arr.length()!=n)throw new IOException("Amostra temporal incompleta");
        List<CandleCsv.Candle> rows=new ArrayList<>();boolean[] traded=new boolean[n];StringBuilder digest=new StringBuilder();
        for(int i=0;i<n;i++){
            JSONArray row=arr.getJSONArray(i);if(row.length()!=12)throw new IOException("Formato temporal");
            Object t0=row.get(0),t1=row.get(6),tr=row.get(8);
            if(!(t0 instanceof Long||t0 instanceof Integer)||!(t1 instanceof Long||t1 instanceof Integer)||!(tr instanceof Long||tr instanceof Integer))throw new IOException("Formato temporal");
            long t=RecentM1.epoch(t0.toString()),c=RecentM1.epoch(t1.toString()),trades=row.getLong(8);
            if(t!=first+i*step||c!=t+step-1||trades<0)throw new IOException("Grade temporal");
            for(int k=1;k<=4;k++)if(!(row.get(k) instanceof String))throw new IOException("Formato OHLC");
            String[] x={Instant.ofEpochMilli(t).toString(),row.getString(1),row.getString(2),row.getString(3),row.getString(4)};
            rows.add(new CandleCsv.Candle(x));traded[i]=trades>0;digest.append(String.join(",",x)).append(',').append(trades).append('\n');
        }
        return new FrameStudy.Sample(f,a,end,rows,traded,RecentM1.sha(digest.toString()));
    }
    static Item get(int f,int a,long end)throws Exception{
        if(f<0){ProspectiveFeed.Item i=ProspectiveFeed.market(a,end,false);return new Item(f,a,i.market,null,i.status);}
        try{return new Item(f,a,null,nativeSample(f,a,end),"DISPONIVEL");}
        catch(RecentM1Public.HttpStatusException e){if(e.stopAutomatic())throw e;return new Item(f,a,null,null,"HTTP_"+e.status);}
        catch(InterruptedIOException e){throw e;}
        catch(Exception e){return new Item(f,a,null,null,"DADOS_INDISPONIVEIS_OU_INVALIDOS");}
    }
    static Result fetch(long[] last)throws Exception{
        long start=ProspectiveFeed.clock(),end=(start-3000)/FrameStudy.M*FrameStudy.M;
        boolean[] attempted=new boolean[FrameStudy.F];FrameStudy.Sample[][] samples=new FrameStudy.Sample[FrameStudy.F][FrameStudy.A];
        String[][] status=new String[FrameStudy.F][FrameStudy.A];ProspectiveScan.Market[] markets=new ProspectiveScan.Market[FrameStudy.A];String[] ms=new String[FrameStudy.A];Arrays.fill(ms,"TEMPO_LIMITE");
        ExecutorService pool=Executors.newFixedThreadPool(12);ExecutorCompletionService<Item> done=new ExecutorCompletionService<>(pool);List<Future<Item>> jobs=new ArrayList<>();
        try{
            for(int a=0;a<FrameStudy.A;a++){final int i=a;jobs.add(done.submit(()->get(-1,i,end)));}
            for(int f=0;f<FrameStudy.F;f++){
                attempted[f]=end%(FrameStudy.FRAMES[f]*FrameStudy.M)==0&&end>last[f];
                Arrays.fill(status[f],attempted[f]?"TEMPO_LIMITE":"FORA_DA_JANELA");
                if(attempted[f])for(int a=0;a<FrameStudy.A;a++){final int j=f,i=a;jobs.add(done.submit(()->get(j,i,end)));}
            }
            long limit=System.nanoTime()+30000000000L;
            for(int i=0;i<jobs.size();i++){
                long remaining=limit-System.nanoTime();if(remaining<=0)break;
                Future<Item> future=done.poll(remaining,TimeUnit.NANOSECONDS);if(future==null)break;
                try{Item x=future.get();if(x.frame<0){markets[x.asset]=x.minute;ms[x.asset]=x.status;}else{samples[x.frame][x.asset]=x.sample;status[x.frame][x.asset]=x.status;}}
                catch(ExecutionException e){if(e.getCause() instanceof RecentM1Public.HttpStatusException)throw (RecentM1Public.HttpStatusException)e.getCause();}
            }
        }finally{for(Future<Item> f:jobs)f.cancel(true);pool.shutdownNow();}
        if(Thread.currentThread().isInterrupted())throw new InterruptedIOException("Cancelado");
        for(int f=0;f<FrameStudy.F;f++)if(attempted[f])for(int a=0;a<FrameStudy.A;a++)if(markets[a]==null){samples[f][a]=null;status[f][a]="MERCADO_M1_NAO_VALIDADO";}
        return new Result(new ProspectiveScan.Batch(start,ProspectiveFeed.clock(),end,markets,ms),samples,status,attempted);
    }
}
