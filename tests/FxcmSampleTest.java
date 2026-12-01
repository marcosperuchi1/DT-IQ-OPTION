package br.dt.iqdemo;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.zip.*;
public final class FxcmSampleTest {
    static int n;
    static void ok(boolean condition){n++;if(!condition)throw new AssertionError("FXCM check "+n);}
    static ByteArrayInputStream in(String s){return new ByteArrayInputStream(s.getBytes(StandardCharsets.UTF_8));}
    interface Checked { void run() throws Exception; }
    static void bad(Checked c)throws Exception{n++;try{c.run();throw new AssertionError("Expected rejection "+n);}catch(IOException|IllegalArgumentException expected){}}
    static byte[] zip(String name,String content)throws IOException{
        ByteArrayOutputStream b=new ByteArrayOutputStream();try(ZipOutputStream z=new ZipOutputStream(b)){z.putNextEntry(new ZipEntry(name));z.write(content.getBytes(StandardCharsets.UTF_8));z.closeEntry();}return b.toByteArray();
    }
    public static void main(String[] args)throws Exception{
        ok(FxcmSample.COUNT==1388);ok(FxcmSample.END.getEpochSecond()-FxcmSample.START.getEpochSecond()==1387*60L);
        ok(FxcmSample.providerTime("01/07/2020 22:33:00.000").equals(FxcmSample.START));
        ok(FxcmSample.providerTime("07/01/2020 22:33:00").equals(FxcmSample.START));
        ok(FxcmSample.providerTime("2020-01-07T22:33:00Z").equals(FxcmSample.START));
        bad(()->FxcmSample.providerTime("2020-02-31 00:00:00"));
        bad(()->FxcmSample.providerTime("2020-01-07T22:33:00+03:00"));
        bad(()->FxcmSample.providerTime("2019-01-07 00:00:00"));
        String h="\"\",BidOpen,BidHigh,BidLow,BidClose,AskOpen\n";
        String r1="01/07/2020 22:33:00.000,1.2000,1.2100,1.1900,1.2050,1.2002\n";
        String r2="2020-01-07 22:34:00,1.2050,1.2200,1.2000,1.2100,1.2052\n";
        byte[] normalized=FxcmSample.providerCsv(in(h+r2+r1));
        String expect="timestamp,open,high,low,close\n2020-01-07T22:33:00Z,1.2,1.21,1.19,1.205\n2020-01-07T22:34:00Z,1.205,1.22,1.2,1.21\n";
        ok(new String(normalized,StandardCharsets.UTF_8).equals(expect));
        ok(CandleCsv.parse(new ByteArrayInputStream(normalized),60).rows.size()==2);
        bad(()->FxcmSample.providerCsv(in(h+r1+r1)));
        bad(()->FxcmSample.providerCsv(in(h+r1.replace("1.2100","1.1800"))));
        bad(()->FxcmSample.providerCsv(in(h.replace("BidOpen","AskOpen")+r1)));
        bad(()->FxcmSample.verify(new ByteArrayInputStream(normalized),0));
        bad(()->FxcmSample.readZip(new ByteArrayInputStream(zip("../EURUSD_FXCM_M1.csv",expect))));
        bad(()->FxcmSample.readZip(new ByteArrayInputStream(zip(FxcmSample.file(0),expect))));
        bad(()->FxcmSample.readZip(in("not a zip")));
        ok(FxcmSample.sha("abc".getBytes(StandardCharsets.UTF_8)).equals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"));
        for(int i=0;i<3;i++){ok(FxcmSample.HASHES[i].matches("[a-f0-9]{64}"));ok(FxcmSample.url(i).startsWith("https://candledata.fxcorporate.com/m1/"));}
        System.out.println(n+" FXCM sample checks passed");
    }
}
