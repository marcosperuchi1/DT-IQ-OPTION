package br.dt.iqdemo;
import java.util.*;
public final class LearningMemoryTest{
    static int n;static void ok(boolean b){if(!b)throw new AssertionError("memory "+(n+1));n++;}
    static void rejects(Runnable r){try{r.run();throw new AssertionError("accepted invalid");}catch(IllegalArgumentException expected){n++;}}
    public static void main(String[] args){
        LearningMemory m=new LearningMemory();
        ok(StrategyLab.COUNT==36);
        int[] d=StrategyLab.expand(new int[]{1,1,-1,0,0,0,0,0});ok(d[8]==1&&d[9]==0);
        long t=1800000000000L;
        LearningMemory.History h=m.histories[0][8];
        for(int i=0;i<29;i++){t+=60000;m.commit(t);m.resolve(t);h.add(t,1,false);}
        ok(!StrategyLab.gate(h).eligible()&&StrategyLab.gate(h).state.equals("COLETA_TRIAGEM"));
        t+=60000;m.commit(t);m.resolve(t);h.add(t,0,false);ok(h.screen().decisive()==29);
        t+=60000;m.commit(t);m.resolve(t);h.add(t,1,false);ok(StrategyLab.gate(h).state.equals("COLETA_VALIDACAO"));
        for(int i=0;i<49;i++){t+=60000;m.commit(t);m.resolve(t);h.add(t,1,false);}
        ok(!StrategyLab.gate(h).eligible());
        t+=60000;m.commit(t);m.resolve(t);h.add(t,1,false);ok(StrategyLab.gate(h).eligible());
        m.sessions=2;String x=m.encode();LearningMemory copy=LearningMemory.decode(x);
        ok(copy.encode().equals(x)&&copy.histories[0][8].total.n()==81&&copy.observations()==81&&copy.sessions==2);
        final long old=t;rejects(()->copy.commit(old));rejects(()->copy.resolve(old));rejects(()->LearningMemory.decode((x.charAt(0)=='0'?"1":"0")+x.substring(1)));
        for(int i=0;i<60;i++){t+=60000;m.commit(t);m.resolve(t);h.add(t,-1,false);}
        ok(!StrategyLab.gate(h).eligible()&&h.screen().wins==30&&h.validation().losses==50);
        for(int i=0;i<50;i++){t+=60000;m.commit(t);m.resolve(t);h.add(t,1,false);}
        ok(h.recent.size()==LearningMemory.RECENT&&h.total.n()==191&&StrategyLab.gate(h).eligible());
        ok(LearningMemory.decode(m.encode()).histories[0][8].total.n()==191);
        ProspectiveScan.Stats ties=new ProspectiveScan.Stats();ties.add(0);ok(ties.net()==0&&ties.decisive()==0&&ties.score()==0);
        ties.add(1);ties.add(-1);ok(ties.net()==-500&&ties.decisive()==2);
        System.out.println(n+" memory and lab checks passed");
    }
}
