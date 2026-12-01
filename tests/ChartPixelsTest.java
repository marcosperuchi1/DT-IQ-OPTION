package br.dt.iqdemo;
import java.util.*;
public final class ChartPixelsTest {
    static int n;
    static void ok(boolean b){n++;if(!b)throw new AssertionError("Visual test "+n);}
    static int[] chart(int w,int h,int count){
        int[] p=new int[w*h];Arrays.fill(p,0xff171f2a);
        for(int i=0;i<count;i++){
            int x=12+14*i,y=30+(i%4)*4,color=i%3==0?0xffd34c4c:0xff20ba7d;
            for(int z=y-5;z<=y+20;z++)p[z*w+x+2]=color;
            for(int z=y;z<y+14;z++)for(int dx=0;dx<5;dx++)p[z*w+x+dx]=color;
        }return p;
    }
    public static void main(String[] args){
        ok(ChartPixels.validCrop(6,25,80,65));ok(!ChartPixels.validCrop(0,25,80,65));
        ok(!ChartPixels.validCrop(6,0,80,65));ok(!ChartPixels.validCrop(6,25,99,65));ok(!ChartPixels.validCrop(6,25,80,90));
        ok(!ChartPixels.validCrop(60,25,80,65));ok(!ChartPixels.validCrop(6,50,80,60));
        ok(ChartPixels.color(0xff20ba7d)==2);ok(ChartPixels.color(0xffd34c4c)==1);ok(ChartPixels.color(0xffaaaaaa)==0);ok(ChartPixels.color(0x0020ba7d)==0);
        int w=240,h=140;ChartPixels.Result r=ChartPixels.analyze(chart(w,h,12),w,h);
        ok(r.pattern);ok(r.green==8);ok(r.red==4);ok(r.bodies.size()==12);
        for(ChartPixels.Body b:r.bodies){ok(b.top<b.bodyTop);ok(b.bottom>b.bodyBottom);ok(b.bodyBottom-b.bodyTop==13);}
        ok(!ChartPixels.analyze(chart(w,h,4),w,h).pattern);
        int[] dark=new int[w*h];Arrays.fill(dark,0xff000000);ok(!ChartPixels.analyze(dark,w,h).pattern);
        Arrays.fill(dark,0xff20ba7d);ok(!ChartPixels.analyze(dark,w,h).pattern);
        int[] lines=new int[w*h];Arrays.fill(lines,0xff101010);
        for(int j=20;j<120;j+=10)for(int i=5;i<w-5;i++)lines[j*w+i]=0xffd34c4c;
        ok(!ChartPixels.analyze(lines,w,h).pattern);
        int[] dots=new int[w*h];Arrays.fill(dots,0xff101010);for(int i=0;i<100;i++)dots[(i*271)%dots.length]=0xff20ba7d;
        ok(!ChartPixels.analyze(dots,w,h).pattern);
        ok(ChartPixels.allow(true,true,false,false,false,false));
        ok(!ChartPixels.allow(false,true,false,false,false,false));ok(!ChartPixels.allow(true,false,false,false,false,false));
        ok(!ChartPixels.allow(true,true,true,false,false,false));ok(!ChartPixels.allow(true,true,false,true,false,false));
        ok(!ChartPixels.allow(true,true,false,false,true,false));ok(!ChartPixels.allow(true,true,false,false,false,true));
        ok(ChartPixels.validImportedCrop(3,25,63,85));ok(ChartPixels.validImportedCrop(0,0,100,100));
        ok(!ChartPixels.validImportedCrop(-1,0,100,100));ok(!ChartPixels.validImportedCrop(0,0,101,100));
        ok(!ChartPixels.validImportedCrop(20,20,25,100));ok(!ChartPixels.validImportedCrop(20,50,90,55));
        ok(ChartPixels.sensitiveBlock(false,true,false,false).equals("EDITAVEL_VISIVEL"));
        ok(ChartPixels.sensitiveBlock(false,false,true,false).equals("RECURSO_SENSIVEL_VISIVEL"));
        ok(ChartPixels.sensitiveBlock(false,true,true,false).equals("EDITAVEL_E_RECURSO_SENSIVEL"));
        ok(ChartPixels.sensitiveBlock(true,false,false,false).equals("CAMPO_SENHA"));
        ok(ChartPixels.sensitiveBlock(false,false,false,true).equals("INDICIO_REAL"));
        ok(ChartPixels.sensitiveBlock(false,false,false,false).isEmpty());
        ok(ChartPixels.sensitiveResourceCategories("buttonDeposit",true).contains("DEPOSITO_CLICAVEL"));
        ok(ChartPixels.sensitiveResourceCategories("profileEmail",false).size()==2);
        ok(ChartPixels.sensitiveResourceCategories("assetTitle",false).isEmpty());
        ok(ChartPixels.sensitiveResourceCategories("buttonOTP",true).contains("CODIGO_OTP_CLICAVEL"));
        ok(ChartPixels.sensitiveResourceCategories("token",false).contains("CREDENCIAL_NAO_CLICAVEL"));
        System.out.println(n+" visual geometry checks passed");
    }
}
