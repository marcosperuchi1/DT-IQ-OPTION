package br.dt.iqdemo;
import java.util.*;
final class IqM1ReadbackTest {
    static int n;
    static void ok(boolean b){if(!b)throw new AssertionError("IQ M1 "+(n+1));n++;}
    static ScaleStripPixels.Result frame(String selected){
        List<ScaleStripPixels.Candidate> c=new ArrayList<>();
        for(String x:new String[]{"1M","1D","3H","1H","30m","15m","5m"})
            c.add(new ScaleStripPixels.Candidate(x,100,90,x.equals(selected)?220:115));
        return new ScaleStripPixels.Result("ROTULOS_VISUAIS_CANDIDATOS",c);
    }
    public static void main(String[] args){
        int[] crop={8,16,68,85};
        ok(IqM1Readback.authorized("com.iqoption","ETH","Blitz",60,180000L,crop));
        for(String symbol:new String[]{"ETH OTC","EUR/USD","BTC","SOL","XAU","GBP/JPY OTC"})
            ok(IqM1Readback.authorized("com.iqoption",symbol,"Blitz",60,180000L,crop));
        for(String mode:IqM1Readback.MODES)
            ok(IqM1Readback.authorized("com.iqoption","ETH",mode,60,180000L,crop));
        for(String symbol:new String[]{"","Ethereum","UNKNOWN","ETH/ETH",null})
            ok(!IqM1Readback.authorized("com.iqoption",symbol,"Blitz",60,180000L,crop));
        ok(!IqM1Readback.authorized("com.iqoption.twa","ETH","Blitz",60,180000L,crop));
        ok(!IqM1Readback.authorized("com.iqoption","ETH","Não informada",60,180000L,crop));
        ok(!IqM1Readback.authorized("com.iqoption","ETH","Blitz",300,180000L,crop));
        ok(!IqM1Readback.authorized("com.iqoption","ETH","Blitz",60,45000L,crop));
        ok(!IqM1Readback.authorized("com.iqoption","ETH","Blitz",60,180000L,new int[]{8,16,80,85}));
        IqM1Readback s=new IqM1Readback();
        ok(s.sameWindow(4,2400,1080)&&s.sameWindow(4,2400,1080)&&!s.sameWindow(5,2400,1080));
        ok(!s.observeScale(frame("1H"),1000)&&s.acceptedScales==1);
        ok(!s.observeScale(frame("1H"),2000));
        ok(s.observeScale(frame("1H"),6000));
        ok(!s.observeScale(frame("3H"),11000));
        ok(!s.observeScale(frame("1H"),16000));
        ok(!s.observeScale(frame("1H"),40000));
        ok(s.observeScale(frame("1H"),45000));
        ok(!s.observeScale(null,50000));
        List<ChartPixels.Body> bodies=new ArrayList<>();
        for(int i=0;i<10;i++)bodies.add(new ChartPixels.Body(i%2+1,10+i*20,15+i*20,10,30,15,25));
        ChartPixels.Result r=new ChartPixels.Result(300,100,5,5,10,true,"TESTE",bodies);
        int[] ids={0,1,2,3,4,5,6,7,8,9};
        ChartSequence.Snapshot q=new ChartSequence.Snapshot("TESTE",1,10,3,0,ids,new int[0],20000,0,60,true);
        ok(s.observeGeometry(r,q,false,55000)==0);
        ok(s.observeGeometry(r,q,true,60000)==0);
        ok(s.observeGeometry(r,q,true,65000)==0);
        ok(s.observeGeometry(r,q,true,70000)==7&&s.stablePositions==7);
        ok(s.observeGeometry(r,q,true,75000)==7&&s.stablePositions==7);
        ok(s.observeGeometry(r,q,false,80000)==0);
        System.out.println(n+" IQ M1 readback checks passed");
    }
}
