package br.dt.iqdemo;
import java.io.*;
import java.math.BigDecimal;
import java.net.URL;
import javax.net.ssl.HttpsURLConnection;
import java.nio.ByteBuffer;
import java.nio.charset.*;
import java.security.MessageDigest;
import java.time.*;
import java.time.format.*;
import java.util.*;
import java.util.zip.*;

// Personal-use data only. Public APK contains hashes and source URLs, never the prices.
final class FxcmSample {
    static final String[] SYMBOLS={"EURUSD","EURJPY","GBPUSD"};
    static final String[] ASSETS={"EUR/USD","EUR/JPY","GBP/USD"};
    static final String[] HASHES={
        "c4a13fac8002bc08cbe7f235dea16cfa64df1cf1a90cb3cb95017baae06fc210",
        "3ad42a493be8295ac2acc302b2ed9ef796b848e5f0104946b9e1a3ee9fe5a59f",
        "00f60cb46a2ef3d642cfbc1b71225176522c17b6eb5e04b30a18a184e4dc29f6"
    };
    static final Instant START=Instant.parse("2020-01-07T22:33:00Z"),END=Instant.parse("2020-01-08T21:40:00Z");
    private static final Instant WEEK_START=Instant.parse("2020-01-05T00:00:00Z"),WEEK_END=Instant.parse("2020-01-13T00:00:00Z");
    static final int COUNT=1388,SECONDS=60,ZIP_MAX=4*1024*1024,GZIP_MAX=8*1024*1024,RAW_MAX=16*1024*1024;
    static final String DOC="https://github.com/fxcm/MarketData",EULA="https://www.fxcm.com/uk/forms/eula/";
    private static final DateTimeFormatter[] FORMATS=formats();
    private FxcmSample(){}
    static String file(int i){return SYMBOLS[i]+"_FXCM_M1.csv";}
    static String url(int i){return "https://candledata.fxcorporate.com/m1/"+SYMBOLS[i]+"/2020/2.csv.gz";}
    static DateTimeFormatter[] formats(){
        String[] patterns={"uuuu-MM-dd HH:mm:ss","uuuu-MM-dd HH:mm:ss.SSS","uuuu-MM-dd'T'HH:mm:ss","uuuu-MM-dd'T'HH:mm:ss.SSS","uuuu-MM-dd'T'HH:mm:ss'Z'","uuuu-MM-dd'T'HH:mm:ss.SSS'Z'","uuuu-MM-dd HH:mm","uuuuMMdd HHmmss","MM/dd/uuuu HH:mm:ss","MM/dd/uuuu HH:mm:ss.SSS","dd/MM/uuuu HH:mm:ss","dd/MM/uuuu HH:mm:ss.SSS","MM.dd.uuuu HH:mm:ss","MM.dd.uuuu HH:mm:ss.SSS","dd.MM.uuuu HH:mm:ss","dd.MM.uuuu HH:mm:ss.SSS"};
        DateTimeFormatter[] f=new DateTimeFormatter[patterns.length];
        for(int i=0;i<f.length;i++)f[i]=DateTimeFormatter.ofPattern(patterns[i],Locale.ROOT).withResolverStyle(ResolverStyle.STRICT);
        return f;
    }
    static Instant providerTime(String value)throws IOException{
        Set<Instant> matches=new HashSet<>();
        for(DateTimeFormatter f:FORMATS)try{
            Instant t=LocalDateTime.parse(value,f).toInstant(ZoneOffset.UTC);
            if(!t.isBefore(WEEK_START)&&t.isBefore(WEEK_END))matches.add(t);
        }catch(DateTimeException ignored){}
        if(matches.size()!=1)throw new IOException("Horário FXCM inválido ou ambíguo.");
        return matches.iterator().next();
    }
    static String[] fields(String line)throws IOException{
        String[] x=line.split(",",-1);
        for(int i=0;i<x.length;i++){
            String v=x[i].trim();
            if(v.length()>=2&&v.startsWith("\"")&&v.endsWith("\""))v=v.substring(1,v.length()-1).trim();
            if(v.indexOf('"')>=0)throw new IOException("Formato CSV FXCM inválido.");x[i]=v;
        }return x;
    }
    static int column(String[] h,String name)throws IOException{
        int found=-1;for(int i=0;i<h.length;i++)if(h[i].equalsIgnoreCase(name)){
            if(found>=0)throw new IOException("Cabeçalho duplicado.");found=i;
        }if(found<0)throw new IOException("Coluna FXCM ausente: "+name);return found;
    }
    static int timeColumn(String[] h)throws IOException{
        int found=-1;for(int i=0;i<h.length;i++){
            if((i==0&&h[i].isEmpty())||Arrays.asList("datetime","date","time","timestamp","date time","h1").contains(h[i].toLowerCase(Locale.ROOT))){
                if(found>=0)throw new IOException("Coluna de horário ambígua.");found=i;
            }
        }if(found<0)throw new IOException("Coluna de horário ausente.");return found;
    }
    static byte[] providerCsv(InputStream in)throws IOException{
        byte[] bytes=CandleCsv.bytes(in,RAW_MAX);String raw;
        try{raw=StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(bytes)).toString();}
        catch(CharacterCodingException e){throw new IOException("Dados FXCM não são UTF-8.");}
        if(raw.startsWith("\uFEFF"))raw=raw.substring(1);
        TreeMap<Instant,CandleCsv.Candle> rows=new TreeMap<>();
        try(BufferedReader reader=new BufferedReader(new StringReader(raw))){
            String header=reader.readLine();if(header==null||header.length()>2048)throw new IOException("Cabeçalho FXCM inválido.");
            String[] h=fields(header);int ti=timeColumn(h),o=column(h,"BidOpen"),hi=column(h,"BidHigh"),lo=column(h,"BidLow"),c=column(h,"BidClose");
            String line;int n=0;
            while((line=reader.readLine())!=null){
                if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();
                if(++n>20000||line.length()>2048)throw new IOException("Arquivo FXCM acima do limite.");
                if(line.trim().isEmpty())continue;String[] x=fields(line);
                if(x.length!=h.length)throw new IOException("Linha FXCM com colunas inconsistentes.");
                Instant t=providerTime(x[ti]);
                if(t.isBefore(START)||t.isAfter(END))continue;
                if(t.getNano()!=0||t.getEpochSecond()%SECONDS!=0)throw new IOException("Candle fora do intervalo M1.");
                CandleCsv.Candle bar;
                try{bar=new CandleCsv.Candle(new String[]{t.toString(),x[o],x[hi],x[lo],x[c]});}
                catch(IllegalArgumentException e){throw new IOException("OHLC FXCM inválido.");}
                if(rows.put(t,bar)!=null)throw new IOException("Horário FXCM duplicado.");
            }
        }return canonical(new ArrayList<>(rows.values()));
    }
    static String decimal(BigDecimal x){return x.stripTrailingZeros().toPlainString();}
    static byte[] canonical(List<CandleCsv.Candle> bars){
        StringBuilder b=new StringBuilder(CandleCsv.HEADER).append('\n');
        for(CandleCsv.Candle c:bars)b.append(c.time).append(',').append(decimal(c.o)).append(',').append(decimal(c.h)).append(',').append(decimal(c.l)).append(',').append(decimal(c.c)).append('\n');
        return b.toString().getBytes(StandardCharsets.UTF_8);
    }
    static String sha(byte[] b)throws IOException{
        try{byte[] d=MessageDigest.getInstance("SHA-256").digest(b);StringBuilder s=new StringBuilder(64);for(byte v:d)s.append(Character.forDigit((v>>>4)&15,16)).append(Character.forDigit(v&15,16));return s.toString();}
        catch(java.security.NoSuchAlgorithmException e){throw new IOException("SHA-256 indisponível.",e);}
    }
    static byte[] verify(InputStream in,int i)throws IOException{
        CandleCsv.Series s=CandleCsv.parse(in,SECONDS);
        if(s.rows.size()!=COUNT||s.gapCount!=0||!s.rows.get(0).time.equals(START)||!s.rows.get(COUNT-1).time.equals(END))throw new IOException("Período ou continuidade não corresponde à amostra.");
        byte[] canonical=canonical(s.rows);
        if(!HASHES[i].equals(sha(canonical)))throw new IOException("SHA-256 diferente dos CSVs enviados.");return canonical;
    }
    static byte[] download(int i)throws IOException{
        HttpsURLConnection con=(HttpsURLConnection)new URL(url(i)).openConnection();
        con.setInstanceFollowRedirects(false);con.setUseCaches(false);con.setConnectTimeout(15000);con.setReadTimeout(20000);
        con.setRequestMethod("GET");con.setRequestProperty("Accept-Encoding","identity");
        try{
            if(con.getResponseCode()!=200)throw new IOException("Fonte FXCM indisponível (HTTP "+con.getResponseCode()+").");
            if(con.getContentLengthLong()>GZIP_MAX)throw new IOException("Arquivo FXCM acima do limite.");
            byte[] gz;try(InputStream in=con.getInputStream()){gz=CandleCsv.bytes(in,GZIP_MAX);}
            byte[] data;try(GZIPInputStream in=new GZIPInputStream(new ByteArrayInputStream(gz))){data=providerCsv(in);}
            return verify(new ByteArrayInputStream(data),i);
        }finally{con.disconnect();}
    }
    static byte[][] downloadAll()throws IOException{
        byte[][] files=new byte[3][];for(int i=0;i<3;i++){if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();files[i]=download(i);}return files;
    }
    static byte[][] readZip(InputStream in)throws IOException{
        byte[] archive=CandleCsv.bytes(in,ZIP_MAX);byte[][] files=new byte[3][];
        try(ZipInputStream z=new ZipInputStream(new ByteArrayInputStream(archive))){
            ZipEntry entry;int n=0;
            while((entry=z.getNextEntry())!=null){
                if(++n>3||entry.isDirectory())throw new IOException("Pacote inesperado.");
                int slot=-1;for(int i=0;i<3;i++)if(file(i).equals(entry.getName()))slot=i;
                if(slot<0||files[slot]!=null)throw new IOException("Arquivo inesperado ou duplicado no ZIP.");
                files[slot]=verify(new ByteArrayInputStream(CandleCsv.bytes(z,CandleCsv.MAX_BYTES)),slot);z.closeEntry();
            }
        }for(byte[] data:files)if(data==null)throw new IOException("Pacote incompleto.");return files;
    }
    static void writeZip(OutputStream out,byte[][] files)throws IOException{
        ByteArrayOutputStream buffer=new ByteArrayOutputStream();
        try(ZipOutputStream zip=new ZipOutputStream(buffer)){
            for(int i=0;i<3;i++){zip.putNextEntry(new ZipEntry(file(i)));zip.write(files[i]);zip.closeEntry();}
        }out.write(buffer.toByteArray());
    }
    static List<MultiScanner.Market> markets(byte[][] files)throws IOException{
        List<MultiScanner.Market> result=new ArrayList<>();
        for(int i=0;i<3;i++){
            byte[] data=verify(new ByteArrayInputStream(files[i]),i);
            CandleCsv.Series s=CandleCsv.parse(new ByteArrayInputStream(data),SECONDS);
            result.add(new MultiScanner.Market(ASSETS[i],"Forex",s,new StrategyEngine.Config(80,0,10),false));
        }MultiScanner.check(result);return result;
    }
}
