package br.dt.iqdemo;
import java.util.*;
public final class SmartVisionTest {
    static int n;static void ok(boolean b){n++;if(!b)throw new AssertionError("Smart Vision check "+n);}
    static ChartPixels.Result shapes(int gap,boolean shift){
        List<ChartPixels.Body> bodies=new ArrayList<>();
        Random rnd=new Random(803);
        for(int i=0;i<18;i++){
            int y=24+rnd.nextInt(60),len=3+rnd.nextInt(14),color=rnd.nextBoolean()?1:2;
            if(i==gap)continue;
            int x=10+10*i;int dy=shift?3:0;
            bodies.add(new ChartPixels.Body(color,x-2,x+2,y-4+dy,y+len+4+dy,y+dy,y+len+dy));
        }
        return new ChartPixels.Result(240,140,9,9,18,true,"TEST",bodies);
    }
    public static void main(String[] args){
        ok(VisualContext.navigationId("buttonDeposit"));ok(VisualContext.navigationId("left_panel_deposit"));ok(!VisualContext.navigationId("depositForm"));ok(!VisualContext.navigationId("depositAmount"));ok(!VisualContext.navigationId("depositPayment"));
        ok(VisualContext.icon("android.widget.ImageView"));ok(!VisualContext.icon("android.widget.EditText"));ok(!VisualContext.icon("android.widget.LinearLayout"));
        ok(VisualContext.navigationLabel(null,"Deposit"));ok(VisualContext.navigationLabel("",null));ok(!VisualContext.navigationLabel("100","Deposit"));ok(!VisualContext.navigationLabel("","Deposit 100"));ok(!VisualContext.navigationLabel("","Payment details"));
        ok(VisualContext.smallIcon(1000,600,40,40));ok(!VisualContext.smallIcon(1000,600,500,40));
        ok(VisualContext.outsideCrop(0,0,1000,600,900,30,950,70,6,25,80,65));
        ok(!VisualContext.outsideCrop(0,0,1000,600,780,180,820,220,6,25,80,65));
        ok(!VisualContext.outsideCrop(0,0,1000,600,799,180,820,220,6,25,80,65));
        ok(!VisualContext.outsideCrop(0,0,1000,600,-1,0,10,20,6,25,80,65));
        ok(VisualContext.allowNavigation(true,true,true,true,true,true,false,true,1,1));
        ok(VisualContext.headerNavigation("buttonDeposit","android.widget.Button","+DEPOSITAR",null,1600,738,1365,20,1580,78));
        ok(!VisualContext.headerNavigation("depositPayment","android.widget.Button","+DEPOSITAR",null,1600,738,1365,20,1580,78));
        ok(!VisualContext.headerNavigation("buttonDeposit","android.widget.Button","Deposit 100",null,1600,738,1365,20,1580,78));
        ok(!VisualContext.headerNavigation("buttonDeposit","android.widget.EditText","Deposit",null,1600,738,1365,20,1580,78));
        ok(!VisualContext.headerNavigation("buttonDeposit","android.widget.Button","Deposit",null,1600,738,1365,200,1580,250));
        ok(VisualContext.navigationFailures(true,true,true,true).isEmpty());
        ok(VisualContext.navigationFailures(true,false,true,true).contains("FORMATO_NAVEGACAO_NAO_RECONHECIDO"));
        ok(VisualContext.navigationFailures(false,false,false,false).size()==4);
        ok(VisualContext.navigationFailures(true,true,true,false).contains("FORA_DO_RECORTE_NAO_CONFIRMADO"));
        ok(VisualContext.allowProjectionNavigation(true,true,true,true,true,true,false,true,2,2));
        ok(!VisualContext.allowProjectionNavigation(true,true,true,true,true,true,false,true,2,1));
        ok(!VisualContext.allowProjectionNavigation(true,true,true,true,true,true,true,true,2,2));
        ok(!VisualContext.allowProjectionNavigation(true,false,true,true,true,true,false,true,2,2));
        ok(!VisualContext.allowProjectionNavigation(true,true,true,true,true,true,false,true,3,3));
        for(int i=0;i<8;i++){
            boolean[] f={true,true,true,true,true,true,false,true};f[i]=!f[i];
            ok(!VisualContext.allowNavigation(f[0],f[1],f[2],f[3],f[4],f[5],f[6],f[7],1,1));
        }
        ok(!VisualContext.allowNavigation(true,true,true,true,true,true,false,true,2,1));
        ok(!VisualContext.allowNavigation(true,true,true,true,true,true,false,true,1,0));
        ChartPixels.Result base=shapes(6,false);ok(ChartCalibration.fit(base).missing.length==1);
        ChartPixels.Body tiny=new ChartPixels.Body(2,68,72,35,44,39,39,true);
        ok(SmallCandleRecovery.recover(base,Collections.singletonList(tiny)).size()==1);
        ok(SmallCandleRecovery.recover(base,Arrays.asList(tiny,new ChartPixels.Body(1,68,72,51,60,55,55,true))).isEmpty());
        ok(SmallCandleRecovery.recover(base,Collections.singletonList(new ChartPixels.Body(1,73,77,35,44,39,39,true))).isEmpty());
        ok(SmallCandleRecovery.recover(base,Collections.singletonList(new ChartPixels.Body(1,68,72,35,44,39,40,true))).isEmpty());
        // End-to-end pixel fixture: regular bodies and one visible 1px horizontal body with wick.
        int w=240,h=140;int[] px=new int[w*h];Arrays.fill(px,0xff171f2a);
        for(int i=0;i<18;i++){
            int x=10+10*i,y=30+(i%5)*6,c=i%2==0?0xff20ba7d:0xffd34c4c;
            for(int z=y-3;z<=y+15;z++)px[z*w+x]=c;
            for(int z=y;z<y+(i==6?1:10);z++)for(int dx=-2;dx<=2;dx++)px[z*w+x+dx]=c;
        }
        ChartPixels.Result image=ChartPixels.analyze(px,w,h);
        ok(image.pattern);ok(image.bodies.size()==18);ok(image.bodies.get(6).small);ok(ChartCalibration.fit(image).missing.length==0);
        ChartMotion.Result m=ChartMotion.compare(shapes(-1,false),shapes(-1,true));
        ok(m.state.equals("SEMELHANCA_GEOMETRICA_CANDIDATA"));ok(m.shift==0);ok(m.matches==16);
        ok(ChartMotion.compare(null,base).matches==0);
        System.out.println(n+" smart vision checks passed");
    }
}
