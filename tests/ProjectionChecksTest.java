package br.dt.iqdemo;
import java.nio.ByteBuffer;
import java.util.*;
public final class ProjectionChecksTest{
    static int n;static void ok(boolean b){n++;if(!b)throw new AssertionError("Projection check "+n);}
    static void bad(Runnable r){n++;try{r.run();throw new AssertionError("Expected rejection");}catch(IllegalArgumentException expected){}}
    public static void main(String[] args){
        ok(ProjectionChecks.outputStep(false,false,false,false,false,0)==ProjectionChecks.OutputStep.BLOCKED);
        ok(ProjectionChecks.outputStep(false,true,true,true,true,0)==ProjectionChecks.OutputStep.BLOCKED);
        ok(ProjectionChecks.outputStep(true,false,false,false,false,0)==ProjectionChecks.OutputStep.CONNECT_TECHNICAL);
        ok(ProjectionChecks.outputStep(true,true,false,true,true,3999)==ProjectionChecks.OutputStep.WAIT_TECHNICAL);
        ok(ProjectionChecks.outputStep(true,false,true,false,true,4000)==ProjectionChecks.OutputStep.TIMEOUT);
        ok(ProjectionChecks.outputStep(true,true,true,false,true,200)==ProjectionChecks.OutputStep.SIZE_MISMATCH);
        ok(ProjectionChecks.outputStep(true,true,true,true,true,200)==ProjectionChecks.OutputStep.READY);
        ok(ProjectionChecks.outputStep(true,true,true,true,false,0)==ProjectionChecks.OutputStep.READY);
        ok(ProjectionChecks.outputStep(true,true,true,true,true,4000)==ProjectionChecks.OutputStep.TIMEOUT);
        ok(ProjectionChecks.TECHNICAL_LIMIT_MS==4000L);
        ok(ProjectionChecks.sessionLimitForIndex(0)==15000L);ok(ProjectionChecks.sessionLimitForIndex(1)==45000L);ok(ProjectionChecks.sessionLimitForIndex(2)==180000L);
        ok(ProjectionChecks.validSessionLimit(15000L));ok(ProjectionChecks.validSessionLimit(45000L));ok(ProjectionChecks.validSessionLimit(180000L));
        ok(!ProjectionChecks.validSessionLimit(0L));ok(!ProjectionChecks.validSessionLimit(180001L));ok(!ProjectionChecks.validSessionLimit(ProjectionChecks.sessionLimitForIndex(-1)));
        ok(ProjectionChecks.appOnly(37,8));ok(ProjectionChecks.appOnly(38,8));ok(!ProjectionChecks.appOnly(36,8));ok(!ProjectionChecks.appOnly(37,10));ok(!ProjectionChecks.appOnly(37,24));ok(!ProjectionChecks.appOnly(37,0));
        ok(ProjectionChecks.dimensions(1080,2400));ok(!ProjectionChecks.dimensions(5000,5000));ok(!ProjectionChecks.dimensions(0,240));ok(!ProjectionChecks.dimensions(6000,100));
        ok(ProjectionChecks.match(1080,2200,1080,2200));ok(!ProjectionChecks.match(1080,2200,1080,2400));
        Set<String> a=new HashSet<>(Collections.singletonList("EUR/USD")),m=new HashSet<>(Collections.singletonList("forex"));
        ok(ProjectionChecks.oneMarket(a,m,"EUR/USD","forex"));ok(!ProjectionChecks.oneMarket(a,m,"EUR/JPY","forex"));ok(!ProjectionChecks.oneMarket(a,m,"EUR/USD","digital"));
        a.add("XAU");ok(!ProjectionChecks.oneMarket(a,m,"EUR/USD","forex"));a.remove("XAU");m.add("digital");ok(!ProjectionChecks.oneMarket(a,m,"EUR/USD","forex"));
        Set<String> ethAssets=new HashSet<>(Collections.singletonList("ETH")),blitzModes=new HashSet<>(Collections.singletonList("blitz"));
        ok(ProjectionChecks.oneMarket(ethAssets,blitzModes,"ETH","blitz"));
        ok(!ProjectionChecks.oneMarket(ethAssets,blitzModes,"EUR/USD","blitz"));
        ok(!ProjectionChecks.oneMarket(ethAssets,blitzModes,"ETH OTC","blitz"));
        ethAssets.add("EUR/USD");ok(!ProjectionChecks.oneMarket(ethAssets,blitzModes,"ETH","blitz"));
        ethAssets.remove("EUR/USD");blitzModes.add("forex");ok(!ProjectionChecks.oneMarket(ethAssets,blitzModes,"ETH","blitz"));
        ok(ProjectionChecks.navigationContainer("left_panel_deposit","leftPanelList","android.widget.LinearLayout",1,true));
        ok(!ProjectionChecks.navigationContainer("depositForm","leftPanelList","android.widget.LinearLayout",1,true));
        ok(!ProjectionChecks.navigationContainer("left_panel_deposit","other","android.widget.LinearLayout",1,true));
        ok(!ProjectionChecks.navigationContainer("left_panel_deposit","leftPanelList","android.widget.EditText",1,true));
        ok(!ProjectionChecks.navigationContainer("left_panel_deposit","leftPanelList","android.widget.LinearLayout",2,true));
        ok(!ProjectionChecks.navigationContainer("left_panel_deposit","leftPanelList","android.widget.LinearLayout",1,false));
        int w=240,h=220,stride=w*4+16;
        ByteBuffer p=ByteBuffer.allocate(stride*h+7);p.position(7);
        for(int y=0;y<h;y++)for(int x=0;x<w;x++){
            int k=7+y*stride+x*4;boolean inside=x>=14&&x<192&&y>=55&&y<143;
            p.put(k,(byte)(inside?32:255));p.put(k+1,(byte)(inside?186:0));p.put(k+2,(byte)(inside?125:0));p.put(k+3,(byte)255);
        }
        ProjectionChecks.Sample s=ProjectionChecks.sample(p,w,h,stride,4,6,25,80,65);
        ok(s.width==178&&s.height==88);ok(!s.dark);for(int pixel:s.pixels)if(pixel!=0xff20ba7d)throw new AssertionError("Outside crop");
        ok(p.position()==7);
        bad(()->ProjectionChecks.sample(p,w,h,stride,3,6,25,80,65));
        bad(()->ProjectionChecks.sample(p,w,h,stride,4,0,25,80,65));
        bad(()->ProjectionChecks.sample(ByteBuffer.allocate(20),w,h,stride,4,6,25,80,65));
        bad(()->ProjectionChecks.sample(p,w,h,w*4-1,4,6,25,80,65));
        ByteBuffer dark=ByteBuffer.allocate(stride*h);ProjectionChecks.Sample z=ProjectionChecks.sample(dark,w,h,stride,4,6,25,80,65);ok(z.dark);
        int ww=1280,hh=800,ss=ww*4;
        ByteBuffer fine=ByteBuffer.allocate(ss*hh);
        int xx=64+18,yy=80+18,k=yy*ss+xx*4;
        fine.put(k,(byte)32);fine.put(k+1,(byte)186);fine.put(k+2,(byte)125);fine.put(k+3,(byte)255);
        // Red pixel immediately outside the permitted region must not enter either sample.
        k=yy*ss+63*4;fine.put(k,(byte)220);fine.put(k+3,(byte)255);
        ProjectionChecks.Sample pooled=ProjectionChecks.sample(fine,ww,hh,ss,4,5,10,85,85);
        ok(pooled.width==640&&pooled.height==375&&pooled.pooledColors!=null);
        ok(ChartPixels.color(pooled.pixels[11*640+11])==0);
        ok(pooled.pooledColors[11*640+11]==2);
        for(byte v:pooled.pooledColors)if(v==1||v==3)throw new AssertionError("Pooled outside crop");
        ok(s.pooledColors==null);
        System.out.println(n+" projection checks passed");
    }
}
