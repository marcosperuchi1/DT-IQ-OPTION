package br.dt.iqdemo;
import java.util.*;

// Session-local lattice identity, not individual candle authentication or close detection.
final class ChartSequence {
    static final class Snapshot {
        final String state;
        final int segment,distinct,links,partialLinks;
        final int[] ids,newRight;
        final long spanMs;
        final double travel,period;
        final boolean compatible;
        Snapshot(String state,int segment,int distinct,int links,int partialLinks,int[] ids,int[] newRight,long spanMs,double travel,double period,boolean compatible){
            this.state=state;this.segment=segment;this.distinct=distinct;this.links=links;this.partialLinks=partialLinks;
            this.ids=ids;this.newRight=newRight;this.spanMs=spanMs;this.travel=travel;this.period=period;this.compatible=compatible;
        }
    }
    private int segment,offset,links,partialLinks,maxSeen;
    private long firstMs,lastMs=-1;
    private double lastStep,lastOrigin,travel,minRate,maxRate;
    private boolean cadence;
    private final Set<Integer> seen=new HashSet<>();
    void breakContinuity(){lastMs=-1;}
    private static boolean valid(int[] slots,double step,double origin){
        if(slots==null||slots.length<8||slots.length>120||slots[0]!=0||!Double.isFinite(step)||step<3||!Double.isFinite(origin))return false;
        for(int i=1;i<slots.length;i++)if(slots[i]<=slots[i-1]||slots[i]>1000)return false;
        return true;
    }
    Snapshot accept(long ms,int[] slots,double step,double origin,boolean linked,boolean full,int shift,double dx,int declaredSeconds){
        if(ms<0||!valid(slots,step,origin)){
            breakContinuity();return new Snapshot("SEM_GRADE",segment,0,0,0,new int[0],new int[0],0,0,Double.NaN,false);
        }
        long delta=ms-lastMs;
        boolean continuous=lastMs>=0&&delta>0&&delta<=25000&&linked&&shift>=-4&&shift<=4&&Double.isFinite(dx)
            &&Math.abs(step-lastStep)<=.04*lastStep
            &&Math.abs(origin+shift*step-lastOrigin-dx)<=2.5
            &&Math.abs(dx)<=4*lastStep;
        if(!continuous){
            segment++;offset=0;links=0;partialLinks=0;firstMs=ms;travel=0;
            minRate=Double.POSITIVE_INFINITY;maxRate=0;cadence=true;seen.clear();maxSeen=Integer.MIN_VALUE;
        }else{
            offset-=shift;links++;if(!full)partialLinks++;
            double advance=-dx/((step+lastStep)/2.0);
            travel+=advance;
            if(advance<=0)cadence=false;
            else{
                double rate=advance*1000.0/delta;
                minRate=Math.min(minRate,rate);maxRate=Math.max(maxRate,rate);
                if(maxRate>1.5*minRate)cadence=false;
            }
        }
        int[] ids=new int[slots.length];ArrayList<Integer> entries=new ArrayList<>();
        int previousMax=maxSeen;
        for(int i=0;i<slots.length;i++){
            int id=offset+slots[i];ids[i]=id;
            boolean fresh=seen.add(id);
            if(continuous&&fresh&&id>previousMax)entries.add(id);
            maxSeen=Math.max(maxSeen,id);
        }
        int[] right=new int[entries.size()];for(int i=0;i<right.length;i++)right[i]=entries.get(i);
        lastMs=ms;lastStep=step;lastOrigin=origin;
        long span=ms-firstMs;
        double period=cadence&&links>=6&&span>=120000&&travel>=1.5?span/1000.0/travel:Double.NaN;
        boolean compatible=Double.isFinite(period)&&declaredSeconds>0&&Math.abs(period-declaredSeconds)<=.1*declaredSeconds;
        return new Snapshot(continuous?(full?"CONTINUIDADE_GEOMETRICA_CANDIDATA":"CONTINUIDADE_PARCIAL_CANDIDATA"):"NOVA_SEQUENCIA",segment,seen.size(),links,partialLinks,ids,right,span,travel,period,compatible);
    }
}
