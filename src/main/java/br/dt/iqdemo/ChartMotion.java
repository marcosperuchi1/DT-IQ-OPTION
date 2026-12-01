package br.dt.iqdemo;
import java.util.*;

// Descriptive comparison of equal-size crops, not candle-close confirmation.
final class ChartMotion {
    static final class Result{
        final String state;final int matches,shift;final double residual;
        Result(String state,int matches,int shift,double residual){this.state=state;this.matches=matches;this.shift=shift;this.residual=residual;}
    }
    static Result compare(ChartPixels.Result old,ChartPixels.Result now){
        if(old==null||now==null||old.width!=now.width||old.height!=now.height)return new Result("SEM_COMPARACAO_DIMENSOES",0,0,0);
        ChartCalibration.Grid a=ChartCalibration.fit(old),b=ChartCalibration.fit(now);
        if(!a.valid||!b.valid||Math.abs(a.step-b.step)>.04*a.step)return new Result("GRADE_OU_ZOOM_ALTERADO",0,0,0);
        int limitA=a.slots[a.slots.length-1]-2,limitB=b.slots[b.slots.length-1]-2;
        int best=0,bestShift=0,solutions=0;double bestResidual=0;
        for(int shift=-4;shift<=4;shift++){
            ArrayList<Double> deltas=new ArrayList<>();int match=0,common=0;
            for(int i=0;i<a.slots.length;i++){
                int slot=a.slots[i];if(slot>limitA)continue;
                int j=Arrays.binarySearch(b.slots,slot+shift);if(j<0||b.slots[j]>limitB)continue;
                ChartPixels.Body x=old.bodies.get(i),y=now.bodies.get(j);
                if(x.small||y.small)continue;
                common++;
                if(x.color!=y.color||Math.abs((x.bottom-x.top)-(y.bottom-y.top))>2||Math.abs((x.bodyBottom-x.bodyTop)-(y.bodyBottom-y.bodyTop))>2)continue;
                deltas.add((double)(y.bodyTop-x.bodyTop));
            }
            if(common<8||deltas.size()*10<common*9)continue;
            Collections.sort(deltas);double median=deltas.get(deltas.size()/2),max=0;
            for(double d:deltas){double e=Math.abs(d-median);if(e<=2){match++;max=Math.max(max,e);}}
            if(match<8||match*10<common*9)continue;
            solutions++;
            if(match>best){best=match;bestShift=shift;bestResidual=max;}
        }
        if(solutions!=1)return new Result(solutions==0?"SEM_ALINHAMENTO_CONFIAVEL":"ALINHAMENTO_AMBIGUO",0,0,0);
        return new Result("SEMELHANCA_GEOMETRICA_CANDIDATA",best,bestShift,bestResidual);
    }
}
