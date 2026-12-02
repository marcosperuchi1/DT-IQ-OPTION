package br.dt.iqdemo;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import java.time.Instant;
import org.json.*;

final class ProspectiveFeed {
    private ProspectiveFeed(){}
    static long clock()throws IOException,JSONException{
        long before=System.currentTimeMillis(),mono=System.nanoTime();
        Object raw=new JSONObject(RecentM1Public.get(RecentM1.BASE+"time",4096)).get("serverTime");
        if(!(raw instanceof Long||raw instanceof Integer))throw new IOException("Relogio invalido");
        long now=System.currentTimeMillis(),t=RecentM1.epoch(raw.toString());
        if(Math.abs(now-t)>5000||System.nanoTime()-mono>5000000000L||Math.abs((now-before)-(System.nanoTime()-mono)/1000000)>1000)throw new IOException("Relogios ou latencia incompativeis");
        return t;
    }
    static final class Item{
        final ProspectiveScan.Market market;final String status;
        Item(ProspectiveScan.Market m,String s){market=m;status=s;}
    }
    static Item market(int i,long end,boolean train)throws Exception{
        String symbol=ProspectiveScan.SYMBOLS[i];
        try{
            JSONArray info=new JSONObject(RecentM1Public.get(RecentM1.BASE+"exchangeInfo?symbol="+symbol,CandleCsv.MAX_BYTES)).getJSONArray("symbols");
            if(info.length()!=1)return new Item(null,"MERCADO_NAO_IDENTIFICADO");
            JSONObject meta=info.getJSONObject(0);
            if(!symbol.equals(meta.getString("symbol"))||!"TRADING".equals(meta.getString("status"))||!meta.optBoolean("isSpotTradingAllowed",false))return new Item(null,"MERCADO_INDISPONIVEL");
            int n=ProspectiveScan.ROWS;long first=end-n*ProspectiveScan.MINUTE;
            String url=RecentM1.BASE+"klines?symbol="+symbol+"&interval=1m&startTime="+first+"&endTime="+(end-1)+"&limit="+n;
            JSONArray a=new JSONArray(RecentM1Public.get(url,CandleCsv.MAX_BYTES));
            if(a.length()!=n)return new Item(null,"AMOSTRA_INCOMPLETA");
            List<CandleCsv.Candle> rows=new ArrayList<>();boolean[] traded=new boolean[n];StringBuilder digest=new StringBuilder();
            for(int k=0;k<n;k++){
                JSONArray row=a.getJSONArray(k);
                if(row.length()!=12)throw new IOException("Formato");
                Object openRaw=row.get(0),closeRaw=row.get(6),tradeRaw=row.get(8);
                if(!(openRaw instanceof Long||openRaw instanceof Integer)||!(closeRaw instanceof Long||closeRaw instanceof Integer)||!(tradeRaw instanceof Long||tradeRaw instanceof Integer))throw new IOException("Formato temporal");
                for(int j=1;j<=4;j++)if(!(row.get(j) instanceof String))throw new IOException("Formato OHLC");
                long t=RecentM1.epoch(openRaw.toString()),close=RecentM1.epoch(closeRaw.toString());
                if(t!=first+k*ProspectiveScan.MINUTE||close!=t+ProspectiveScan.MINUTE-1)throw new IOException("Grade");
                String[] x={Instant.ofEpochMilli(t).toString(),row.getString(1),row.getString(2),row.getString(3),row.getString(4)};
                CandleCsv.Candle c=new CandleCsv.Candle(x);rows.add(c);
                long trades=row.getLong(8);if(trades<0)throw new IOException("Negocios");
                traded[k]=trades>0;
                digest.append(String.join(",",x)).append(',').append(trades).append('\n');
            }
            return new Item(new ProspectiveScan.Market(i,end,rows,traded,train,RecentM1.sha(digest.toString())),traded[n-1]?"DISPONIVEL":"SEM_NEGOCIOS_ULTIMO_CANDLE");
        }catch(RecentM1Public.HttpStatusException e){if(e.stopAutomatic())throw e;return new Item(null,"HTTP_"+e.status);}
        catch(InterruptedIOException e){throw e;}
        catch(Exception e){return new Item(null,"DADOS_INDISPONIVEIS_OU_INVALIDOS");}
    }
    static ProspectiveScan.Batch fetch(boolean[] train)throws Exception{
        long start=clock(),end=(start-3000)/ProspectiveScan.MINUTE*ProspectiveScan.MINUTE;
        ExecutorService pool=Executors.newFixedThreadPool(ProspectiveScan.N);
        ExecutorCompletionService<Item> completion=new ExecutorCompletionService<>(pool);
        List<Future<Item>> jobs=new ArrayList<>();
        ProspectiveScan.Market[] markets=new ProspectiveScan.Market[ProspectiveScan.N];
        String[] status=new String[ProspectiveScan.N];Arrays.fill(status,"TEMPO_LIMITE");
        final Map<Future<Item>,Integer> index=new HashMap<>();
        try{
            for(int i=0;i<ProspectiveScan.N;i++){
                final int k=i;Future<Item> f=completion.submit(()->market(k,end,train[k]));jobs.add(f);index.put(f,k);
            }
            long deadline=System.nanoTime()+30000000000L;
            for(int i=0;i<ProspectiveScan.N;i++){
                long left=deadline-System.nanoTime();if(left<=0)break;
                Future<Item> f=completion.poll(left,TimeUnit.NANOSECONDS);if(f==null)break;
                int k=index.get(f);
                try{Item item=f.get();markets[k]=item.market;status[k]=item.status;}
                catch(ExecutionException e){
                    Throwable cause=e.getCause();
                    if(cause instanceof RecentM1Public.HttpStatusException)throw (RecentM1Public.HttpStatusException)cause;
                    status[k]="CONSULTA_INTERROMPIDA";
                }
            }
        }finally{for(Future<Item> f:jobs)f.cancel(true);pool.shutdownNow();}
        if(Thread.currentThread().isInterrupted())throw new InterruptedIOException("Cancelado");
        long finish=clock();
        return new ProspectiveScan.Batch(start,finish,end,markets,status);
    }
}
