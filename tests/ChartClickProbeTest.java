package br.dt.iqdemo;
import java.util.*;
public final class ChartClickProbeTest{
    static int n;
    static void ok(boolean b){n++;if(!b)throw new AssertionError("Structure probe check "+n);}
    static int ready(ChartClickProbe p,long t){return p.step(t,7,true,true,false,true,true,false,false);}
    public static void main(String[] args){
        ok(ChartClickProbe.omissionFamily("com.iqoption:id/balanceContainer").equals("OMITIDO_CONTA_OU_SALDO"));
        ok(ChartClickProbe.omissionFamily("com.iqoption:id/loginButton").equals("OMITIDO_AUTENTICACAO_OU_INICIALIZACAO"));
        ok(ChartClickProbe.omissionFamily("com.iqoption:id/deposit").equals("OMITIDO_RECURSO_FINANCEIRO"));
        ok(ChartClickProbe.omissionFamily("com.iqoption:id/userProfile").equals("OMITIDO_DADOS_PESSOAIS"));
        ok(ChartClickProbe.omissionFamily("com.iqoption.twa:id/balance").equals("OMITIDO_OUTRA_FAMILIA"));
        ok(ChartClickProbe.exactControl(ChartClickProbe.PKG,ChartClickProbe.BUTTON,7,7,true,true,true,false,false,false,false,true));
        ok(!ChartClickProbe.exactControl(ChartClickProbe.PKG,"com.iqoption:id/buttonBuy",7,7,true,true,true,false,false,false,false,true));
        for(int i=0;i<8;i++){boolean[] x={true,true,true,false,false,false,false,true};x[i]=!x[i];ok(!ChartClickProbe.exactControl(ChartClickProbe.PKG,ChartClickProbe.BUTTON,7,7,x[0],x[1],x[2],x[3],x[4],x[5],x[6],x[7]));}
        ok(ChartClickProbe.labelAction(true,true,true,true,false,false,true,false));
        ok(!ChartClickProbe.labelAction(true,true,false,true,false,false,true,false));
        ok(!ChartClickProbe.labelAction(true,true,true,true,false,false,true,true));
        ok(ChartClickProbe.knownLoading(true,true,5,true,false));
        ok(!ChartClickProbe.knownLoading(true,true,5,true,true));
        ok(!ChartClickProbe.knownLoading(true,true,13,true,false));
        ChartClickProbe p=new ChartClickProbe(0);
        for(int t=0;t<29000;t+=750)ok(p.waitLoading(t)==ChartClickProbe.WAIT);
        ok(ready(p,29000)==0);ok(p.deadline()==44000);ok(ready(p,29750)==0);ok(ready(p,30500)==ChartClickProbe.END);ok(p.stable==3&&p.done);
        ok(ready(p,31000)==ChartClickProbe.END);
        p=new ChartClickProbe(0);ok(p.waitLoading(100)==0);ok(p.step(900,7,true,true,true,true,true,false,false)==2);ok(p.result.equals("DIAGNOSTICO_COM_RESTRICAO"));
        p=new ChartClickProbe(0);ok(ready(p,100)==0);ok(p.step(900,8,true,true,false,true,true,false,false)==2);
        p=new ChartClickProbe(0);ok(p.step(100,7,true,true,false,true,true,true,true)==2);ok(p.menuSeen);
        p=new ChartClickProbe(0);ok(p.waitLoading(30000)==2);
        p=new ChartClickProbe(0);p.recordStructure(1,1,2,2,0,0,Collections.singleton("OMITIDO_CONTA_OU_SALDO"));p.recordStructure(1,0,2,2,0,0,Collections.singleton("OMITIDO_CONTA_OU_SALDO"));
        ok(p.maxSelectorActionNodes==1&&p.maxUpLabels==2&&p.maxDownActionNodes==0&&p.blockerFrames.get("OMITIDO_CONTA_OU_SALDO")==2);
        System.out.println(n+" read-only structure probe checks passed");
    }
}
