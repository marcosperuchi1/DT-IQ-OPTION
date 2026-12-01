package br.dt.iqdemo;
import java.util.*;

// Descriptive alignment of equal-size crops; no prices, time confirmation or orders.
final class ChartMotion {
    private static final double BODY_TOL=3.0, X_TOL=2.0;
    static final class Result{
        final String state;final int matches,shift,common;
        final double residual,horizontalShift,horizontalResidual,verticalShift;
        Result(String state,int matches,int shift,int common,double residual,double horizontalShift,double horizontalResidual,double verticalShift){
            this.state=state;this.matches=matches;this.shift=shift;this.common=common;this.residual=residual;
            this.horizontalShift=horizontalShift;this.horizontalResidual=horizontalResidual;this.verticalShift=verticalShift;
        }
    }
    private static Result rejected(String state){return new Result(state,0,0,0,0,0,0,0);}
    private static double median(List<Double> values){
        Collections.sort(values);int n=values.size();
        return n%2==0?(values.get(n/2-1)+values.get(n/2))/2.0:values.get(n/2);
    }
    private static final class Pair{
        final ChartPixels.Body a,b;
        Pair(ChartPixels.Body a,ChartPixels.Body b){this.a=a;this.b=b;}
        double dx(){return b.center()-a.center();}
        double dyTop(){return b.bodyTop-a.bodyTop;}
        double dyBottom(){return b.bodyBottom-a.bodyBottom;}
        double dy(){return (dyTop()+dyBottom())/2.0;}
    }
    static Result compare(ChartPixels.Result old,ChartPixels.Result now){
        if(old==null||now==null||old.width!=now.width||old.height!=now.height)return rejected("SEM_COMPARACAO_DIMENSOES");
        ChartCalibration.Grid a=ChartCalibration.fit(old),b=ChartCalibration.fit(now);
        if(!a.valid||!b.valid||Math.abs(a.step-b.step)>.04*a.step)return rejected("GRADE_OU_ZOOM_ALTERADO");
        // The leftmost form can be clipped by the crop; the last two can be changing.
        int limitA=a.slots[a.slots.length-1]-2,limitB=b.slots[b.slots.length-1]-2;
        Result best=null;int solutions=0;
        for(int shift=-4;shift<=4;shift++){
            ArrayList<Pair> candidates=new ArrayList<>();ArrayList<Double> xs=new ArrayList<>(),ys=new ArrayList<>();
            int common=0;
            for(int i=0;i<a.slots.length;i++){
                int slot=a.slots[i];if(slot<=0||slot>limitA)continue;
                int j=Arrays.binarySearch(b.slots,slot+shift);
                if(j<0||b.slots[j]<=0||b.slots[j]>limitB)continue;
                ChartPixels.Body x=old.bodies.get(i),y=now.bodies.get(j);
                if(x.small||y.small)continue;
                common++;
                // Wick extrema are retained in the original observations, but are
                // not identity constraints: pixel connectivity can change them.
                if(x.color!=y.color||Math.abs((x.bodyBottom-x.bodyTop)-(y.bodyBottom-y.bodyTop))>BODY_TOL)continue;
                Pair pair=new Pair(x,y);candidates.add(pair);xs.add(pair.dx());ys.add(pair.dy());
            }
            if(common<8||candidates.size()<8||candidates.size()*10<common*9)continue;
            double dx=median(xs),dy=median(ys),maxX=0,maxY=0;int matches=0;
            for(Pair pair:candidates){
                double ex=Math.abs(pair.dx()-dx),ey=Math.max(Math.abs(pair.dyTop()-dy),Math.abs(pair.dyBottom()-dy));
                if(ex>X_TOL||ey>BODY_TOL)continue;
                matches++;maxX=Math.max(maxX,ex);maxY=Math.max(maxY,ey);
            }
            if(matches<8||matches*10<common*9)continue;
            // Keep unique-match requirement; do not force repetitive patterns to align.
            solutions++;
            best=new Result("SEMELHANCA_GEOMETRICA_CANDIDATA",matches,shift,common,maxY,dx,maxX,dy);
        }
        if(solutions!=1)return rejected(solutions==0?"SEM_ALINHAMENTO_CONFIAVEL":"ALINHAMENTO_AMBIGUO");
        return best;
    }
}
