package br.dt.iqdemo;

import javax.net.ssl.HttpsURLConnection;
import java.net.URL;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.json.*;

final class RecentM1Public {
    private RecentM1Public(){}
    static final class HttpStatusException extends IOException{
        final int status;
        HttpStatusException(int status){super("Fonte pública indisponível (HTTP "+status+"). Nenhuma tentativa alternativa.");this.status=status;}
        boolean stopAutomatic(){return status==418||status==429||status==401||status==403||status==451;}
    }
    private static String get(String url,int max)throws IOException{
        if(Thread.currentThread().isInterrupted())throw new InterruptedIOException("Cancelado");
        HttpsURLConnection c=(HttpsURLConnection)new URL(url).openConnection();
        c.setInstanceFollowRedirects(false);c.setUseCaches(false);c.setConnectTimeout(10000);c.setReadTimeout(10000);c.setRequestMethod("GET");
        c.setRequestProperty("Accept","application/json");c.setRequestProperty("Accept-Encoding","identity");
        try{
            int status=c.getResponseCode();
            if(status!=200)throw new HttpStatusException(status);
            try(InputStream in=c.getInputStream()){return new String(CandleCsv.bytes(in,max),StandardCharsets.UTF_8);}
        }finally{c.disconnect();}
    }
    private static long timestamp(Object v){
        if(!(v instanceof Integer)&&!(v instanceof Long))throw new IllegalArgumentException("Timestamp não inteiro");
        return RecentM1.epoch(v.toString());
    }
    static RecentM1.Snapshot fetch(String symbol)throws IOException,JSONException{
        if(!RecentM1.allowed(symbol))throw new IllegalArgumentException("Ativo inválido");
        long t=timestamp(new JSONObject(get(RecentM1.BASE+"time",4096)).get("serverTime"));
        if(Math.abs(System.currentTimeMillis()-t)>120000L)throw new IOException("Horário do aparelho e da fonte divergem mais de 2 minutos. Confira data e hora automáticas.");
        JSONArray array=new JSONArray(get(RecentM1.url(symbol,t),CandleCsv.MAX_BYTES));
        if(array.length()!=RecentM1.ROWS)throw new IOException("Quantidade de candles divergente");
        ArrayList<String[]> rows=new ArrayList<>();
        for(int i=0;i<array.length();i++){
            JSONArray row=array.getJSONArray(i);
            if(row.length()!=12)throw new IOException("Formato público inesperado");
            String[] r=new String[6];r[0]=Long.toString(timestamp(row.get(0)));r[5]=Long.toString(timestamp(row.get(6)));
            for(int k=1;k<=4;k++){Object price=row.get(k);if(!(price instanceof String))throw new IOException("Preço fora do formato");r[k]=(String)price;}
            rows.add(r);
        }
        if(Thread.currentThread().isInterrupted())throw new InterruptedIOException("Cancelado");
        if(Math.abs(System.currentTimeMillis()-t)>120000L)throw new IOException("Amostra recebida fora do limite de atualização");
        return new RecentM1.Snapshot(symbol,t,rows);
    }
}
