package br.dt.iqdemo;
import java.util.*;
public final class ChartSequenceTest {
    static int n;
    static void ok(boolean b){if(!b)throw new AssertionError("Sequence check "+(++n));n++;}
    static int[] slots(int n){int[] a=new int[n];for(int i=0;i<n;i++)a[i]=i;return a;}
    public static void main(String[] args){
        ChartSequence s=new ChartSequence();
        ChartSequence.Snapshot a=s.accept(0,slots(28),22.35,26.25,false,false,0,0,60);
        ok(a.distinct==28&&a.segment==1&&a.newRight.length==0);
        for(int i=1;i<=17;i++){
            double origin=26.25-i*3.725;
            int moved=0;while(origin<9){origin+=22.35;moved++;}
            int prevMoved=0;double prev=26.25-(i-1)*3.725;while(prev<9){prev+=22.35;prevMoved++;}
            int count=(int)Math.floor((630-origin)/22.35)+1;
            a=s.accept(i*10000,slots(count),22.35,origin,true,i%3!=0,prevMoved-moved,-3.725,60);
            ok(a.segment==1&&a.links==i&&a.ids[0]==moved);
        }
        ok(a.compatible&&Math.abs(a.period-60)<.001&&a.partialLinks==5);
        int distinct=a.distinct;double origin=26.25-17*3.725;while(origin<9)origin+=22.35;
        a=s.accept(180000,slots(a.ids.length),22.35,origin,true,true,0,0,60);
        ok(a.distinct==distinct&&a.newRight.length==0&&!Double.isFinite(a.period));
        s.breakContinuity();
        a=s.accept(190000,slots(28),22.35,26,false,false,0,0,60);
        ok(a.segment==2&&a.distinct==28&&a.newRight.length==0&&a.links==0);
        a=s.accept(200000,slots(28),22.35,26,true,true,-1,-3.5,60);
        ok(a.segment==3&&a.links==0); // inconsistent shift cannot propagate IDs
        a=s.accept(230000,slots(28),22.35,22.5,true,true,0,-3.5,60);
        ok(a.segment==4&&a.links==0); // long gap cannot propagate IDs
        a=s.accept(240000,new int[0],22.35,22.5,false,false,0,0,60);
        ok(a.state.equals("SEM_GRADE")&&a.ids.length==0);
        ChartSequence q=new ChartSequence();
        q.accept(0,slots(27),22.35,29,false,false,0,0,60);
        a=q.accept(10000,slots(28),22.35,25.275,true,false,0,-3.725,60);
        ok(a.newRight.length==1&&a.newRight[0]==27&&a.distinct==28&&a.partialLinks==1);
        System.out.println(n+" chart sequence checks passed");
    }
}
