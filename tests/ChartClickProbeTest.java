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
        p=new ChartClickProbe(0);ok(p.step(100,7,true,false,false,true,true,false,false)==0);ok(p.requests==0);ok(ready(p,30000)==2);
        p=new ChartClickProbe(0);ok(ready(p,100)==0);ok(p.step(900,7,true,true,true,true,true,false,false)==2);ok(p.requests==0);
        p=new ChartClickProbe(0);ok(ready(p,100)==0);ok(p.step(900,8,true,true,false,true,true,false,false)==2);ok(p.requests==0);
        p=new ChartClickProbe(0);ok(ready(p,100)==0);ok(p.step(900,7,false,false,false,false,false,false,false)==2);ok(p.requests==0);
        p=new ChartClickProbe(0);for(int i=0;i<10;i++)ok(p.step(i*750,7,true,true,false,true,false,false,false)==0);ok(p.requests==0);
        // Startup from the two observed loading markers. No action while loading.
        ok(ChartClickProbe.knownLoading(true,true,5,true,false));
        ok(!ChartClickProbe.knownLoading(false,true,5,true,false));
        ok(!ChartClickProbe.knownLoading(true,false,5,true,false));
        ok(!ChartClickProbe.knownLoading(true,true,13,true,false));
        ok(!ChartClickProbe.knownLoading(true,true,5,false,false));
        ok(!ChartClickProbe.knownLoading(true,true,5,true,true));
        p=new ChartClickProbe(0);
        ok(p.deadline()==30000);
        for(int t=0;t<29000;t+=750){ok(p.waitLoading(t)==0);ok(p.requests==0&&p.readyAt<0);}
        ok(ready(p,29000)==0);ok(p.readyAt==29000&&p.deadline()==44000);
        ok(ready(p,29750)==0);ok(ready(p,30500)==1);p.actionResult(true);
        ok(p.step(31250,7,true,true,false,true,true,true,true)==2);
        ok(p.menuSeen&&p.requests==1&&p.loadingFrames==39);
        p=new ChartClickProbe(0);ok(p.waitLoading(100)==0);ok(p.waitLoading(30000)==2);ok(p.requests==0&&p.result.equals("TEMPO_CARREGAMENTO_SEM_CONTEXTO_PRATICA"));
        p=new ChartClickProbe(0);ok(p.waitLoading(100)==0);ok(p.step(900,7,true,false,true,false,false,false,false)==2);ok(p.requests==0);
        p=new ChartClickProbe(0);ok(ready(p,100)==0);ok(p.waitLoading(900)==2);ok(p.requests==0);
        p=new ChartClickProbe(0);ok(p.step(100,7,true,true,false,true,false,false,false)==0);ok(p.readyAt==100&&p.deadline()==15100);
        ok(p.step(200,8,true,true,false,true,false,false,false)==2);ok(p.requests==0);
        p=new ChartClickProbe(0);ok(p.waitLoading(100)==0);ok(ready(p,1000)==0);ok(p.deadline()==16000);ok(ready(p,16000)==2);ok(p.requests==0);
        p=new ChartClickProbe(0);ok(p.waitLoading(29999)==0);ok(p.step(30000,7,true,true,false,true,true,false,false)==2);ok(p.requests==0);
        ok(ChartClickProbe.accountContainerId("com.iqoption:id/balanceContainer"));
        ok(ChartClickProbe.accountContainerId("com.iqoption:id/account_header"));
        ok(!ChartClickProbe.accountContainerId("com.iqoption:id/balance"));
        ok(!ChartClickProbe.accountContainerId("com.iqoption:id/accountLogin"));
        ok(!ChartClickProbe.accountContainerId("com.iqoption:id/buttonBuy"));
        ok(!ChartClickProbe.accountContainerId("com.iqoption.twa:id/balanceContainer"));
        ok(ChartClickProbe.accountContainerClass("android.widget.LinearLayout"));
        ok(!ChartClickProbe.accountContainerClass("android.widget.EditText"));
        ok(ChartClickProbe.passiveAccountContainer(true,true,true,true,true,1,1,true,true,true));
        for(int i=0;i<8;i++){
            boolean[] x={true,true,true,true,true,true,true,true};x[i]=false;
            ok(!ChartClickProbe.passiveAccountContainer(x[0],x[1],x[2],x[3],x[4],1,1,x[5],x[6],x[7]));
        }
        ok(!ChartClickProbe.passiveAccountContainer(true,true,true,true,true,0,1,true,true,true));
        ok(!ChartClickProbe.passiveAccountContainer(true,true,true,true,true,1,0,true,true,true));
        ok(!ChartClickProbe.passiveAccountContainer(true,true,true,true,true,2,1,true,true,true));
        ok(!ChartClickProbe.passiveAccountContainer(true,true,true,true,true,1,2,true,true,true));
        ok(!ChartClickProbe.navigationBlocked(false,1,1,1));
        ok(ChartClickProbe.navigationBlocked(true,1,1,1));
        ok(ChartClickProbe.navigationBlocked(false,2,1,1));
        ok(ChartClickProbe.navigationBlocked(false,1,2,1));
        ok(ChartClickProbe.labelAction(true,true,true,true,false,false,true,false));
        ok(ChartClickProbe.labelAction(true,true,true,true,false,false,false,true));
        ok(!ChartClickProbe.labelAction(true,true,false,true,false,false,true,false));
        ok(!ChartClickProbe.labelAction(true,true,true,false,false,false,true,false));
        ok(!ChartClickProbe.labelAction(true,true,true,true,false,false,true,true));
        ok(!ChartClickProbe.labelAction(true,true,true,true,false,false,false,false));
        p=new ChartClickProbe(0);
        p.recordStructure(1,1,2,2,0,0,1,java.util.Collections.singleton("EXEMPLO"));
        p.recordStructure(1,0,1,1,1,0,0,java.util.Collections.singleton("EXEMPLO"));
        ok(p.maxSelectorActionNodes==1&&p.maxUpLabels==2&&p.maxUpActionNodes==1&&p.maxDownActionNodes==0&&p.maxPassiveAccountContainers==1);
        ok(p.blockerFrames.get("EXEMPLO")==2);
        System.out.println(n+" chart click probe checks passed");
    }
}
