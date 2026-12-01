package br.dt.iqdemo;
public final class ChartClickProbeTest {
    static int n;
    static void ok(boolean b){n++;if(!b)throw new AssertionError("Chart click probe check "+n);}
    static int ready(ChartClickProbe p,long t){return p.step(t,7,true,true,false,true,true,false,false);}
    static ChartClickProbe armed(){ChartClickProbe p=new ChartClickProbe(0);ok(ready(p,100)==0);ok(ready(p,850)==0);ok(ready(p,1600)==1);return p;}
    public static void main(String[] a){
        ok(ChartClickProbe.exactControl("com.iqoption",ChartClickProbe.BUTTON,7,7,true,true,true,false,false,false,false,true));
        ok(!ChartClickProbe.exactControl("com.iqoption.twa",ChartClickProbe.BUTTON,7,7,true,true,true,false,false,false,false,true));
        ok(!ChartClickProbe.exactControl("com.iqoption","com.iqoption:id/buttonBuy",7,7,true,true,true,false,false,false,false,true));
        ok(!ChartClickProbe.exactControl("com.iqoption",ChartClickProbe.BUTTON,7,8,true,true,true,false,false,false,false,true));
        for(int i=0;i<8;i++){boolean[] x={true,true,true,false,false,false,false,true};x[i]=!x[i];ok(!ChartClickProbe.exactControl("com.iqoption",ChartClickProbe.BUTTON,7,7,x[0],x[1],x[2],x[3],x[4],x[5],x[6],x[7]));}
        ChartClickProbe p=armed();p.actionResult(true);ok(ready(p,2300)==0);ok(p.step(3000,7,true,true,false,true,true,true,true)==2);ok(p.done&&p.menuSeen&&p.requests==1&&p.accepted);ok(ready(p,4000)==2);
        p=armed();p.actionResult(false);ok(p.done&&!p.accepted&&!p.menuSeen&&p.requests==1);ok(ready(p,2000)==2);
        p=armed();p.actionResult(true);ok(ready(p,6800)==2);ok(p.done&&!p.menuSeen&&p.accepted);
        p=new ChartClickProbe(0);ok(p.step(100,7,true,true,false,true,true,true,true)==2);ok(p.requests==0);
        p=new ChartClickProbe(0);ok(p.step(100,7,true,false,false,true,true,false,false)==0);ok(p.requests==0);ok(ready(p,15000)==2);
        p=new ChartClickProbe(0);ok(ready(p,100)==0);ok(p.step(900,7,true,true,true,true,true,false,false)==2);ok(p.requests==0);
        p=new ChartClickProbe(0);ok(ready(p,100)==0);ok(p.step(900,8,true,true,false,true,true,false,false)==2);ok(p.requests==0);
        p=new ChartClickProbe(0);ok(ready(p,100)==0);ok(p.step(900,7,false,false,false,false,false,false,false)==2);ok(p.requests==0);
        p=new ChartClickProbe(0);for(int i=0;i<10;i++)ok(p.step(i*750,7,true,true,false,true,false,false,false)==0);ok(p.requests==0);
        System.out.println(n+" chart click probe checks passed");
    }
}
