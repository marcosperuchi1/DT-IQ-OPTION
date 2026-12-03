package br.dt.iqdemo;
public final class ControlReadoutTest{
    static int checks;static void ok(boolean b){if(!b)throw new AssertionError("control "+(checks+1));checks++;}
    public static void main(String[] args){
        String p="com.iqoption";
        ok(ControlReadout.role(p+":id/buttonChartType",p)==ControlReadout.TYPE);
        ok(ControlReadout.role(p+":id/chartTimeframe",p)==ControlReadout.PERIOD);
        ok(ControlReadout.role(p+":id/timerInterval",p)==ControlReadout.TIMER);
        ok(ControlReadout.role(p+":id/balance",p)<0&&ControlReadout.role(p+":id/deposit",p)<0);
        ok(ControlReadout.role("com.other:id/amount",p)<0);
        ok(ControlReadout.value(ControlReadout.PERIOD,"M5").equals("PERIODO_SEGUNDOS:300"));
        ok(ControlReadout.value(ControlReadout.PERIOD,"15 min").equals("PERIODO_SEGUNDOS:900"));
        ok(ControlReadout.value(ControlReadout.EXPIRY,"12:30").equals("RELOGIO_OU_CONTAGEM:12:30"));
        ok(ControlReadout.value(ControlReadout.PERIOD,"12:30").isEmpty());
        ok(ControlReadout.value(ControlReadout.AMOUNT,"US$ 100,00").equals("USD:100.00"));
        ok(ControlReadout.value(ControlReadout.AMOUNT,"$1").equals("SIMBOLO_DOLAR:1.00"));
        ok(ControlReadout.value(ControlReadout.AMOUNT,"1,000.00").isEmpty());
        ok(ControlReadout.value(ControlReadout.AMOUNT,"123@example.com").isEmpty());
        ok(ControlReadout.value(ControlReadout.PAYOUT,"89%").equals("89%"));
        ok(ControlReadout.value(ControlReadout.PAYOUT,"8900%").isEmpty());
        ok(ControlReadout.consistent(ControlReadout.PERIOD,"1 min","5 min").isEmpty());
        ok(ControlReadout.direction("Compra","Venda")<0&&ControlReadout.direction("Comprar","")==ControlReadout.UP);
        ControlReadout c=new ControlReadout();ControlReadout.Frame f=new ControlReadout.Frame();
        f.add(ControlReadout.PERIOD,false,true,"PERIODO_SEGUNDOS:60");
        f.add(ControlReadout.AMOUNT,true,false,"USD:100.00");
        c.observe(f,1000);c.observe(f,1750);ok(c.stableFields()==0);
        c.block("JANELA_AUSENTE");c.observe(f,2500);c.observe(f,3250);ok(c.stableFields()==0);
        c.observe(f,4000);ok(c.stableFields()==1&&c.fields[0].changes.size()==1);
        ok(c.fields[ControlReadout.AMOUNT].readable==0&&c.fields[ControlReadout.AMOUNT].editable==5);
        ControlReadout.Frame g=new ControlReadout.Frame();g.add(0,false,true,"PERIODO_SEGUNDOS:300");g.add(0,false,true,"PERIODO_SEGUNDOS:300");
        c.observe(g,4750);ok(c.fields[0].ambiguous==1&&c.fields[0].changes.size()==1);
        ControlReadout.Frame h=new ControlReadout.Frame();h.add(0,false,true,"PERIODO_SEGUNDOS:300");
        c.observe(h,5500);c.observe(h,6250);c.observe(h,7000);ok(c.fields[0].changes.size()==2&&c.fields[0].lastStable.equals("PERIODO_SEGUNDOS:300"));
        c.observe(h,91000);ok(c.eligible==9);
        System.out.println(checks+" read-only control recognition checks passed");
    }
}
