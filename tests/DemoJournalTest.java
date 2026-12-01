package br.dt.iqdemo;
import java.util.*;
public final class DemoJournalTest{
    static int n;static void ok(boolean v){n++;if(!v)throw new AssertionError("Journal check "+n);}
    static void bad(String s){n++;try{DemoJournal.cents(s,true);throw new AssertionError("Expected rejection");}catch(IllegalArgumentException expected){}}
    public static void main(String[] args){
        ok(DemoJournal.cents("10000",false)==1000000);ok(DemoJournal.cents("-35,90",true)==-3590);ok(DemoJournal.cents("19.55",true)==1955);
        bad("10,000.00");bad("1e2");bad("NaN");bad("1.234");bad("10000000");bad("");
        ok(DemoJournal.reconciled(1000000,-2500,997500));ok(!DemoJournal.reconciled(1000000,-2500,997501));ok(!DemoJournal.reconciled(1,-2,-1));
        DemoJournal.Stats s=new DemoJournal.Stats(Arrays.asList(1955,-2500,-2500,-2500,1955));ok(s.net==-3590);ok(s.dd==7500);ok(s.n==5&&s.wins==2&&s.losses==3);ok(s.earlyN==3&&s.lateN==2);
        ok(s.study[0].balance==996410);ok(s.study[0].processed==5);ok(s.study[1].balance==995865);ok(s.study[1].drawdown==10000);ok(s.study[2].balance==986410);ok(s.study[2].drawdown==17500);
        for(int level=0;level<=2;level++){
            DemoJournal.Study g=new DemoJournal.Study(level);
            for(int i=0;i<100;i++){g.accept(-1);ok(g.drawdown<=20000);ok(g.balance>=980000);}
            ok(g.stopped&&g.blocked>0);int b=g.balance;g.accept(1);ok(g.balance==b);
            DemoJournal.Study tie=new DemoJournal.Study(level);tie.accept(-1);tie.accept(0);ok(tie.step==0);tie.accept(1);ok(tie.win==1);
            Random r=new Random(91+level);
            for(int i=0;i<100;i++){DemoJournal.Study a=new DemoJournal.Study(level);for(int k=0;k<50;k++){a.accept(r.nextInt(3)-1);ok(a.drawdown<=20000);ok(a.balance>=980000);}}
        }
        System.out.println(n+" demo journal checks passed");
    }
}
