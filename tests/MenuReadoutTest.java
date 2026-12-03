package br.dt.iqdemo;
public final class MenuReadoutTest{
    static int checks;static void ok(boolean b){if(!b)throw new AssertionError("menu "+(checks+1));checks++;}
    static MenuReadout.Options[] frame(MenuReadout.Options o){MenuReadout.Options[] f=new MenuReadout.Options[4];f[1]=o;return f;}
    public static void main(String[] a){
        MenuReadout m=new MenuReadout();
        MenuReadout.Options o=new MenuReadout.Options();o.add("PERIODO_SEGUNDOS:60",false,false);o.add("PERIODO_SEGUNDOS:300",true,true);
        ok(o.valid()&&o.selected.size()==1&&o.disabled.contains("PERIODO_SEGUNDOS:60"));
        m.observe(frame(o),1);m.observe(frame(o),2);ok(m.recognized()==0);
        m.reset();m.observe(frame(o),3);m.observe(frame(o),4);ok(m.recognized()==0);
        m.observe(frame(o),5);ok(m.recognized()==1&&m.families[1].changes.size()==1);
        ok(m.families[1].changes.get(0).selected.get(0).equals("PERIODO_SEGUNDOS:300"));
        MenuReadout.Options bad=new MenuReadout.Options();bad.add("a",true,true);bad.add("b",true,true);ok(!bad.valid());
        MenuReadout.Options dup=new MenuReadout.Options();dup.add("a",false,true);dup.add("a",false,true);ok(!dup.valid());
        m.observe(frame(bad),6);ok(m.families[1].ambiguous==1);
        MenuReadout.Options d=new MenuReadout.Options();d.add("PERIODO_SEGUNDOS:60",false,false);ok(d.valid()&&d.selected.isEmpty());
        m.observe(frame(d),7);m.observe(frame(d),8);m.observe(frame(d),9);ok(m.families[1].changes.size()==2);
        m.observe(frame(o),91000);ok(m.families[1].changes.size()==2);
        System.out.println(checks+" read-only menu observation checks passed");
    }
}
