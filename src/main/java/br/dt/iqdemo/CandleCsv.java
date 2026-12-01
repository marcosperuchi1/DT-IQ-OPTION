package br.dt.iqdemo;
import java.io.*;
import java.math.BigDecimal;
import java.nio.ByteBuffer;
import java.nio.charset.*;
import java.time.Instant;
import java.util.*;

final class CandleCsv {
    static final int MAX_BYTES=1024*1024, MAX_ROWS=5000;
    static final String HEADER="timestamp,open,high,low,close";
    static final String EXAMPLE=HEADER+"\n2025-01-02T12:00:00Z,1.1000,1.1005,1.0998,1.1002\n2025-01-02T12:01:00Z,1.1002,1.1006,1.1000,1.1004\n2025-01-02T12:02:00Z,1.1004,1.1007,1.1001,1.1001\n2025-01-02T12:03:00Z,1.1001,1.1004,1.0999,1.1003\n";
    private CandleCsv(){}
    static byte[] bytes(InputStream in,int max) throws IOException {
        if(in==null)throw new IOException("Arquivo indisponível");
        ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] buf=new byte[8192];int n;
        while((n=in.read(buf))!=-1){if(n==0)continue;if(out.size()>max-n)throw new IOException("Arquivo excede o limite");out.write(buf,0,n);}
        return out.toByteArray();
    }
    static Instant timestamp(String x){
        if(!x.matches("20[0-9]{2}-[0-9]{2}-[0-9]{2}T[0-9]{2}:[0-9]{2}:[0-9]{2}Z"))throw new IllegalArgumentException("Horário UTC inválido");
        try{Instant t=Instant.parse(x);if(!t.toString().equals(x))throw new IllegalArgumentException("Horário UTC inválido");return t;}
        catch(java.time.DateTimeException e){throw new IllegalArgumentException("Horário UTC inválido");}
    }
    static BigDecimal price(String x){
        if(!x.matches("[0-9]{1,8}(?:\\.[0-9]{1,10})?"))throw new IllegalArgumentException("Preço fora do formato");
        BigDecimal d=new BigDecimal(x);
        if(d.signum()<=0)throw new IllegalArgumentException("Preço deve ser positivo");
        return d;
    }
    static final class Candle {
        final Instant time;final BigDecimal o,h,l,c;
        Candle(String[] x){
            time=timestamp(x[0]);o=price(x[1]);h=price(x[2]);l=price(x[3]);c=price(x[4]);
            if(h.compareTo(o)<0||h.compareTo(c)<0||l.compareTo(o)>0||l.compareTo(c)>0||l.compareTo(h)>0)throw new IllegalArgumentException("OHLC inconsistente");
        }
    }
    static final class Series {
        final List<Candle> rows;final long missing;final int gapCount;final int seconds;
        Series(List<Candle> rows,long missing,int gaps,int seconds){this.rows=Collections.unmodifiableList(rows);this.missing=missing;gapCount=gaps;this.seconds=seconds;}
    }
    static Series parse(InputStream in,int seconds) throws IOException{
        if(seconds<1||seconds>86400)throw new IllegalArgumentException("Intervalo inválido");
        String s;
        try{s=StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(bytes(in,MAX_BYTES))).toString();}
        catch(CharacterCodingException e){throw new IOException("CSV deve usar UTF-8");}
        if(s.startsWith("\uFEFF"))s=s.substring(1);
        try(BufferedReader reader=new BufferedReader(new StringReader(s))){
            if(!HEADER.equals(reader.readLine()))throw new IOException("Cabeçalho esperado: "+HEADER);
            ArrayList<Candle> rows=new ArrayList<>();String line;int lineNo=1,gaps=0;long missing=0;Instant previous=null;
            while((line=reader.readLine())!=null){
                lineNo++;
                if(line.isEmpty())continue;
                if(rows.size()>=MAX_ROWS)throw new IOException("Limite de 5000 candles");
                if(line.length()>200)throw new IOException("Linha "+lineNo+": muito longa");
                String[] x=line.split(",",-1);
                if(x.length!=5)throw new IOException("Linha "+lineNo+": cinco campos obrigatórios");
                try{
                    Candle c=new Candle(x);
                    if(previous!=null){
                        long dt=c.time.getEpochSecond()-previous.getEpochSecond();
                        if(dt<=0)throw new IllegalArgumentException("Horário duplicado ou fora de ordem");
                        if(dt%seconds!=0)throw new IllegalArgumentException("Intervalo incompatível");
                        if(dt>seconds){gaps++;missing+=dt/seconds-1;}
                    }
                    rows.add(c);previous=c.time;
                }catch(IllegalArgumentException e){throw new IOException("Linha "+lineNo+": "+e.getMessage());}
            }
            if(rows.size()<2)throw new IOException("São necessários pelo menos dois candles");
            return new Series(rows,missing,gaps,seconds);
        }
    }
}
