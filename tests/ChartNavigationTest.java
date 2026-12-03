package br.dt.iqdemo;
public final class ChartNavigationTest{
    static int checks;static void ok(boolean b){if(!b)throw new AssertionError("navigation "+(checks+1));checks++;}
    static int frame(ChartNavigation n,long t,boolean menu,String selected){
        return n.step(t,7,true,true,true,menu,false,!menu,selected,true);
    }
    public static void main(String[] a){
        ChartNavigation n=new ChartNavigation("LINHA",0);
        ok(frame(n,1000,false,"")==0);ok(frame(n,1800,false,"")==0);ok(frame(n,2600,false,"")==ChartNavigation.OPEN);
        n.acknowledge(ChartNavigation.OPEN,true,2600);
        ok(frame(n,3400,true,"VELAS")==0);ok(frame(n,4200,true,"VELAS")==0);ok(frame(n,5000,true,"VELAS")==ChartNavigation.SELECT);
        n.acknowledge(ChartNavigation.SELECT,true,5000);
        ok(frame(n,5800,false,"")==0);ok(frame(n,6600,false,"")==0);ok(frame(n,7400,false,"")==ChartNavigation.REOPEN);
        n.acknowledge(ChartNavigation.REOPEN,true,7400);
        ok(frame(n,8200,true,"LINHA")==0);ok(frame(n,9000,true,"LINHA")==0);
        ok(frame(n,9800,true,"LINHA")==ChartNavigation.END&&"ALTERACAO_VISUAL_CONFIRMADA".equals(n.result)&&n.attempts==3&&n.accepted==3);
        ok(frame(n,10600,false,"")==ChartNavigation.END&&n.attempts==3);
        ChartNavigation same=new ChartNavigation("VELAS",0);
        frame(same,1000,false,"");frame(same,2000,false,"");frame(same,3000,false,"");same.acknowledge(ChartNavigation.OPEN,true,3000);
        frame(same,4000,true,"VELAS");frame(same,5000,true,"VELAS");
        ok(frame(same,6000,true,"VELAS")==ChartNavigation.END&&same.attempts==1&&same.result.equals("TIPO_JA_SELECIONADO"));
        ChartNavigation bad=new ChartNavigation("VELAS",0);
        ok(bad.step(1000,7,true,false,true,false,false,true,"",true)==ChartNavigation.END&&bad.attempts==0);
        ChartNavigation lost=new ChartNavigation("LINHA",0);
        frame(lost,1000,false,"");
        ok(lost.missing(1200)==ChartNavigation.END&&lost.attempts==0);
        ChartNavigation denied=new ChartNavigation("LINHA",0);
        frame(denied,1000,false,"");frame(denied,2000,false,"");frame(denied,3000,false,"");denied.acknowledge(ChartNavigation.OPEN,false,3000);
        ok(denied.done&&denied.accepted==0&&denied.attempts==1);
        ChartNavigation other=new ChartNavigation("LINHA",0);
        ok(other.step(1000,7,true,true,true,false,true,true,"",true)==ChartNavigation.END&&other.attempts==0);
        try{new ChartNavigation("COMPRA",0);throw new AssertionError("arbitrary action");}catch(IllegalArgumentException expected){checks++;}
        ChartNavigation loading=new ChartNavigation("LINHA",0);
        ok(loading.loading(634)==ChartNavigation.WAIT&&loading.attempts==0&&loading.window==-1&&loading.loadingFrames==1);
        ok(loading.loading(1500)==ChartNavigation.WAIT&&loading.accepted==0);
        ok(frame(loading,3000,false,"")==ChartNavigation.WAIT);
        ok(frame(loading,3800,false,"")==ChartNavigation.WAIT);
        ok(frame(loading,4600,false,"")==ChartNavigation.OPEN&&loading.attempts==1);
        ChartNavigation slow=new ChartNavigation("LINHA",0);
        ok(slow.loading(19999)==ChartNavigation.WAIT&&slow.attempts==0);
        ok(slow.loading(20000)==ChartNavigation.END&&slow.attempts==0&&slow.result.equals("TEMPO_CARREGAMENTO_SEM_CONTEXTO"));
        ChartNavigation resumed=new ChartNavigation("LINHA",0);
        frame(resumed,1000,false,"");
        ok(resumed.loading(1500)==ChartNavigation.END&&resumed.attempts==0&&resumed.result.equals("CARREGAMENTO_APOS_CONTEXTO"));
        ChartNavigation restricted=new ChartNavigation("LINHA",0);
        restricted.loading(634);
        ok(restricted.step(2000,7,true,false,true,false,false,true,"",true)==ChartNavigation.END&&restricted.attempts==0);
        System.out.println(checks+" bounded chart display and startup checks passed");
    }
}
