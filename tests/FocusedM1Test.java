package br.dt.iqdemo;
import java.util.*;
final class FocusedM1Test{
    static int n;
    static void ok(boolean v){if(!v)throw new AssertionError("Focused M1 "+(n+1));n++;}
    static final long E=1800000000000L, M=FocusedM1.MINUTE;
    static final String HASH=String.join("",Collections.nCopies(64,"a"));
    static final int[] UP={1,0,1,0,0,0,0,0};
    static FocusedM1 fresh(){return new FocusedM1(new int[8][3],0);}
    static FocusedM1.Round plan(FocusedM1 f,long e,int[] d){
        return f.plan(e,e+4000,e+6000,e+7000,e+10*M,HASH,d);
    }
    static void close(FocusedM1 f,FocusedM1.Round r,int actual){
        ok(f.confirm(r,r.decision+10));
        ok(!f.settle(r.target,actual,"10","11",r.target+M-1,r.target+M-1));
        ok(!f.settle(r.target+M,actual,"10","11",r.target+2*M+4000,r.target+2*M+4000));
        ok(f.settle(r.target,actual,"10",actual>0?"11":actual<0?"9":"10",r.target+M+4000,r.target+M+4000));
        ok(!f.settle(r.target,actual,"10","11",r.target+M+4001,r.target+M+4001));
    }
    public static void main(String[] args){
        FocusedM1 f=fresh();
        ok(FocusedM1.WIN==1955&&FocusedM1.LOSS==-2500&&FocusedM1.TIE==-25);
        ok(FocusedM1.consensus(UP)==1&&FocusedM1.consensus(new int[]{-1,0,-1})==-1&&FocusedM1.consensus(new int[]{1,1,-1})==0);
        ok(f.plan(E,E+4000,E+6000,E+55000,E+10*M,HASH,UP)==null);
        ok(f.plan(E,E+4000,E+6000,E+7000,E+2*M,HASH,UP)==null);
        FocusedM1.Round r=plan(f,E,UP);
        ok(r!=null&&r.target==E+M&&r.directions[8]==1&&r.directions[9]==0&&r.entries[8]);
        ok(!f.settle(r.target,1,"10","11",r.target+M+4000,r.target+M+4000));
        ok(plan(f,E+M,UP)==null);
        close(f,r,1);
        ok(f.books[8].balance==FocusedM1.INITIAL+FocusedM1.WIN&&f.evidence[0].wins==1&&f.books[9].results.n()==0);
        ok(plan(f,E,UP)==null);
        r=plan(f,E+2*M,UP);close(f,r,-1);
        ok(f.books[8].balance==FocusedM1.INITIAL+FocusedM1.WIN+FocusedM1.LOSS&&f.books[8].drawdown==2500);
        r=plan(f,E+4*M,UP);close(f,r,0);ok(f.books[8].results.ties==1&&f.books[8].drawdown==2525);
        r=plan(f,E+6*M,UP);ok(!f.confirm(r,r.target-5000));f.discard("INTERROMPIDO");
        ok(f.pending==null&&f.books[8].results.n()==3&&plan(f,E+6*M,UP)==null);
        int[][] prior=new int[8][3];prior[2][0]=100;prior[2][1]=10;
        FocusedM1 adaptive=new FocusedM1(prior,E-M);
        r=plan(adaptive,E,UP);ok(r.picked==2&&r.directions[9]==1&&r.entries[9]);close(adaptive,r,1);
        ok(adaptive.evidence[2].wins==101&&adaptive.books[9].results.wins==1);
        prior[2][0]=18;prior[2][1]=12;ok(new FocusedM1(prior,E-M).select(UP)==-1);
        FocusedM1 capped=fresh();
        for(int i=0;i<9;i++){r=plan(capped,E+i*2*M,UP);ok(r!=null);close(capped,r,-1);}
        ok(capped.books[8].balance==FocusedM1.INITIAL-FocusedM1.LIMIT&&capped.books[8].blocked==1&&!capped.books[8].allows());
        ok(capped.books[8].results.losses==8&&capped.evidence[0].losses==9);
        System.out.println(n+" focused M1 paper ledger checks passed");
    }
}
