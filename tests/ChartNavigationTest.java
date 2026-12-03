package br.dt.iqdemo;
public final class ChartNavigationTest{
    static int checks;static void ok(boolean b){if(!b)throw new AssertionError("navigation "+(checks+1));checks++;}
    static int frame(ChartNavigation n,long t,boolean menu,String selected){
        return n.step(t,7,true,true,true,menu,false,!menu,selected,true,menu);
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
        ok(frame(n,9800,true,"LINHA")==ChartNavigation.CLOSE&&n.typeConfirmed&&!n.menuClosedConfirmed&&n.attempts==4&&n.accepted==3);
        n.acknowledge(ChartNavigation.CLOSE,true,9800);
        ok(frame(n,10600,false,"")==ChartNavigation.WAIT);
        ok(frame(n,11400,false,"")==ChartNavigation.WAIT);
        ok(frame(n,12200,false,"")==ChartNavigation.END&&n.menuClosedConfirmed&&n.result.equals("ALTERACAO_VISUAL_CONFIRMADA_MENU_FECHADO")&&n.accepted==4);
        ok(frame(n,13000,false,"")==ChartNavigation.END&&n.attempts==4);
        ChartNavigation same=new ChartNavigation("VELAS",0);
        frame(same,1000,false,"");frame(same,2000,false,"");frame(same,3000,false,"");same.acknowledge(ChartNavigation.OPEN,true,3000);
        frame(same,4000,true,"VELAS");frame(same,5000,true,"VELAS");
        ok(frame(same,6000,true,"VELAS")==ChartNavigation.CLOSE&&same.attempts==2&&same.typeConfirmed);
        same.acknowledge(ChartNavigation.CLOSE,true,6000);
        frame(same,7000,false,"");frame(same,8000,false,"");
        ok(frame(same,9000,false,"")==ChartNavigation.END&&same.menuClosedConfirmed&&same.result.equals("TIPO_JA_SELECIONADO_MENU_FECHADO"));
        ChartNavigation bad=new ChartNavigation("VELAS",0);
        ok(bad.step(1000,7,true,false,true,false,false,true,"",true,false)==ChartNavigation.END&&bad.attempts==0);
        ChartNavigation lost=new ChartNavigation("LINHA",0);
        frame(lost,1000,false,"");
        ok(lost.missing(1200)==ChartNavigation.END&&lost.attempts==0);
        ChartNavigation denied=new ChartNavigation("LINHA",0);
        frame(denied,1000,false,"");frame(denied,2000,false,"");frame(denied,3000,false,"");denied.acknowledge(ChartNavigation.OPEN,false,3000);
        ok(denied.done&&denied.accepted==0&&denied.attempts==1);
        ChartNavigation other=new ChartNavigation("LINHA",0);
        ok(other.step(1000,7,true,true,true,false,true,true,"",true,false)==ChartNavigation.END&&other.attempts==0);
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
        ok(restricted.step(2000,7,true,false,true,false,false,true,"",true,false)==ChartNavigation.END&&restricted.attempts==0);
        // Actual observed path: menu stays open after type selection.
        ChartNavigation open=new ChartNavigation("LINHA",0);
        frame(open,1000,false,"");frame(open,2000,false,"");frame(open,3000,false,"");open.acknowledge(ChartNavigation.OPEN,true,3000);
        frame(open,4000,true,"VELAS");frame(open,5000,true,"VELAS");frame(open,6000,true,"VELAS");open.acknowledge(ChartNavigation.SELECT,true,6000);
        frame(open,7000,true,"LINHA");frame(open,8000,true,"LINHA");
        ok(frame(open,9000,true,"LINHA")==ChartNavigation.CLOSE&&open.attempts==3&&open.typeConfirmed);
        open.acknowledge(ChartNavigation.CLOSE,true,9000);
        ok(frame(open,10000,true,"LINHA")==ChartNavigation.WAIT&&!open.menuClosedConfirmed);
        frame(open,11000,false,"");frame(open,12000,false,"");
        ok(frame(open,13000,false,"")==ChartNavigation.END&&open.menuClosedConfirmed&&open.attempts==3);
        ChartNavigation noClose=new ChartNavigation("VELAS",0);
        frame(noClose,1000,false,"");frame(noClose,2000,false,"");frame(noClose,3000,false,"");noClose.acknowledge(ChartNavigation.OPEN,true,3000);
        frame(noClose,4000,true,"VELAS");frame(noClose,5000,true,"VELAS");
        ok(noClose.step(6000,7,true,true,true,true,false,false,"VELAS",false,false)==ChartNavigation.END&&noClose.typeConfirmed&&!noClose.menuClosedConfirmed&&noClose.attempts==1);
        ChartNavigation refused=new ChartNavigation("VELAS",0);
        frame(refused,1000,false,"");frame(refused,2000,false,"");frame(refused,3000,false,"");refused.acknowledge(ChartNavigation.OPEN,true,3000);
        frame(refused,4000,true,"VELAS");frame(refused,5000,true,"VELAS");frame(refused,6000,true,"VELAS");
        refused.acknowledge(ChartNavigation.CLOSE,false,6000);
        ok(refused.done&&refused.typeConfirmed&&!refused.menuClosedConfirmed&&refused.attempts==2);
        ChartNavigation stuck=new ChartNavigation("VELAS",0);
        frame(stuck,1000,false,"");frame(stuck,2000,false,"");frame(stuck,3000,false,"");stuck.acknowledge(ChartNavigation.OPEN,true,3000);
        frame(stuck,4000,true,"VELAS");frame(stuck,5000,true,"VELAS");frame(stuck,6000,true,"VELAS");stuck.acknowledge(ChartNavigation.CLOSE,true,6000);
        ok(frame(stuck,12999,true,"VELAS")==ChartNavigation.WAIT);
        ok(frame(stuck,13000,true,"VELAS")==ChartNavigation.END&&stuck.typeConfirmed&&!stuck.menuClosedConfirmed&&stuck.attempts==2);
        ok(ChartNavigation.DISMISS.equals(open.nameFor(ChartNavigation.CLOSE)));
        ok(ChartNavigation.SELECTOR.equals(open.nameFor(ChartNavigation.OPEN)));
        ok(open.afterClose.size()==4&&open.afterClose.get(0).endsWith(":ABERTO")&&open.afterClose.get(3).endsWith(":FECHADO"));
        ok(open.events.stream().filter(x->x.contains(":everything:FECHAR_MENU:SOLICITADO")).count()==1);
        ok(open.events.stream().noneMatch(x->x.contains("buttonChartType:FECHAR_MENU")));
        ok(noClose.reasons.containsKey("FUNDO_MENU_NAO_VALIDADO"));
        System.out.println(checks+" bounded chart display, startup and popup dismissal checks passed");
    }
}
