package br.dt.iqdemo;
import java.util.Arrays;
public final class M1ResearchTest{
    static void ok(boolean b){if(!b)throw new AssertionError("M1 research check");}
    public static void main(String[] args){
        M1Research r=new M1Research();
        int[] d={1,0,0,0,0,0,0,0};
        long start=1767225600000L;
        for(int i=0;i<50;i++)ok(r.observe(start+i*60000L,d,1)==-1);
        ok(r.rules[0].n()==50&&r.rules[0].eligible()&&r.picked.n()==0);
        ok(r.observe(start+50*60000L,d,-1)==0);
        ok(r.picked.n()==1&&r.picked.loss==1&&r.picked.net()==-2500);
        int[] no=new int[8];
        ok(r.observe(start+51*60000L,no,0)==-1&&r.noSignal==1);
        ok(r.candles==52&&r.noEligible==50&&r.selections[0]==1);
        r.validate(52,start+52*60000L);
        try{r.observe(start+51*60000L,no,0);throw new AssertionError("Duplicate accepted");}catch(IllegalArgumentException expected){}
        ok(r.candles==52);
        M1Research low=new M1Research();
        for(int i=0;i<100;i++)low.observe(start+i*60000L,d,i%2==0?1:-1);
        ok(!low.rules[0].eligible()&&low.picked.n()==0);
        ok(low.recentStats(0).n()==100&&low.recentStats(0).win==50&&low.recentStats(0).loss==50);
        low.observe(start+100*60000L,d,-1);
        ok(low.recentStats(0).n()==100&&low.recentStats(0).win==49&&low.recentStats(0).loss==51);
        ok(low.rules[0].n()==101);
        ok(low.rules[0].reason().equals("resultado_nao_positivo"));
        low.validate(101,start+101*60000L);
        M1Research migrated=new M1Research();migrated.validate(240,start);
        System.out.println("M1 research: cold start, prior-only selection, abstention, duplicate rejection and accounting passed");
    }
}
