package br.dt.iqdemo;
import java.io.*;
import java.nio.charset.StandardCharsets;
public final class CandleCsvTest{
    static int n;
    static void ok(boolean b){n++;if(!b)throw new AssertionError("CandleCsv test "+n);}
    static CandleCsv.Series parse(String s,int sec)throws Exception{return CandleCsv.parse(new ByteArrayInputStream(s.getBytes(StandardCharsets.UTF_8)),sec);}
    static void bad(String s,int sec)throws Exception{n++;try{parse(s,sec);throw new AssertionError("Invalid series accepted "+n);}catch(IOException|IllegalArgumentException expected){}}
    public static void main(String[] args)throws Exception{
        String e=CandleCsv.EXAMPLE;
        CandleCsv.Series a=parse(e,60);
        ok(a.rows.size()==4);ok(a.missing==0);ok(a.gapCount==0);ok(a.seconds==60);ok(a.rows.get(0).o.toPlainString().equals("1.1000"));
        ok(parse("\uFEFF"+e,60).rows.size()==4);ok(parse(e.replace("\n","\r\n"),60).rows.size()==4);
        String gap=e.replace("2025-01-02T12:03:00Z","2025-01-02T12:05:00Z");
        ok(parse(gap,60).gapCount==1);ok(parse(gap,60).missing==2);
        bad(e.replace("timestamp","time"),60);
        bad(e.replace("2025-01-02T12:03:00Z","2025-01-02T12:02:00Z"),60);
        bad(e.replace("2025-01-02T12:03:00Z","2025-01-02T12:00:00Z"),60);
        bad(e.replace("2025-01-02T12:03:00Z","2025-01-02T12:03:01Z"),60);
        bad(e.replace("2025-01-02","2025-02-30"),60);
        bad(e.replace("12:03:00Z","12:03:00"),60);
        bad(e.replace("1.1005","1.0990"),60);
        bad(e.replace("1.0998","1.2000"),60);
        bad(e.replace("1.1005","NaN"),60);
        bad(e.replace("1.1005","1e3"),60);
        bad(e.replace("1.1005","-1"),60);
        bad(e.replace("1.1005","0"),60);
        bad(e.replace("1.1005","1,1005"),60);
        bad(e.replace("1.1005","1.100500000000000"),60);
        bad(CandleCsv.HEADER+"\n",60);
        bad(e,0);bad(e,86401);bad(e,120);
        n++;try{CandleCsv.bytes(new ByteArrayInputStream(new byte[11]),10);throw new AssertionError("Size limit");}catch(IOException expected){}
        System.out.println(n+" candle CSV tests passed");
    }
}
