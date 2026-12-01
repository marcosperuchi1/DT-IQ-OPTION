package br.dt.iqdemo;
import java.util.*;

// Descriptive alignment of equal-size crops; no prices, time confirmation or orders.
final class ChartMotion {
    private static final double BODY_TOL=3.0, X_TOL=2.0;
    static final class Result{
        final String state;final int matches,shift,common;
        final double residual,horizontalShift,horizontalResidual,verticalShift,verticalScale;
        final int endpointMatches;
        final String model;
        Result(String state,int matches,int shift,int common,double residual,double horizontalShift,double horizontalResidual,double verticalShift){
            this(state,matches,shift,common,residual,horizontalShift,horizontalResidual,verticalShift,1.0,matches,"TRANSLACAO");
        }
        Result(String state,int matches,int shift,int common,double residual,double horizontalShift,double horizontalResidual,double verticalShift,double scale,int endpointMatches,String model){
            this.state=state;this.matches=matches;this.shift=shift;this.common=common;this.residual=residual;
            this.horizontalShift=horizontalShift;this.horizontalResidual=horizontalResidual;this.verticalShift=verticalShift;
            this.verticalScale=scale;this.endpointMatches=endpointMatches;this.model=model;
        }
        boolean full(){return "SEMELHANCA_GEOMETRICA_CANDIDATA".equals(state);}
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
        double midA(){return (a.bodyTop+a.bodyBottom)/2.0;}
        double midB(){return (b.bodyTop+b.bodyBottom)/2.0;}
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
        if(solutions>1)return rejected("ALINHAMENTO_AMBIGUO");
        if(solutions==1)return best;
        return affineFallback(old,now,a,b,limitA,limitB);
    }
    // Fit a single vertical affine transformation to many historical bodies.
    // A partial match is separately labelled and cannot establish a completed candle.
    private static Result affineFallback(ChartPixels.Result old,ChartPixels.Result now,ChartCalibration.Grid a,ChartCalibration.Grid b,int limitA,int limitB){
        Result best=null;int solutions=0;
        final double tol=3.5;
        for(int shift=-4;shift<=4;shift++){
            ArrayList<Pair> pairs=new ArrayList<>();ArrayList<Double> xs=new ArrayList<>(),slopes=new ArrayList<>();
            int common=0;double min=Double.POSITIVE_INFINITY,max=Double.NEGATIVE_INFINITY;
            for(int i=0;i<a.slots.length;i++){
                int slot=a.slots[i];if(slot<=0||slot>limitA)continue;
                int j=Arrays.binarySearch(b.slots,slot+shift);if(j<0||b.slots[j]<=0||b.slots[j]>limitB)continue;
                ChartPixels.Body x=old.bodies.get(i),y=now.bodies.get(j);
                if(x.small||y.small)continue;
                common++;if(x.color!=y.color)continue;
                Pair pair=new Pair(x,y);pairs.add(pair);xs.add(pair.dx());
                min=Math.min(min,pair.midA());max=Math.max(max,pair.midA());
            }
            if(common<8||pairs.size()<8||pairs.size()*10<common*9||max-min<40)continue;
            for(int i=0;i<pairs.size();i++)for(int j=i+1;j<pairs.size();j++){
                double delta=pairs.get(j).midA()-pairs.get(i).midA();
                if(Math.abs(delta)>=20)slopes.add((pairs.get(j).midB()-pairs.get(i).midB())/delta);
            }
            if(slopes.size()<8)continue;
            double scale=median(slopes);if(!Double.isFinite(scale)||scale<.8||scale>1.25)continue;
            ArrayList<Double> offsets=new ArrayList<>();
            for(Pair pair:pairs)offsets.add(pair.midB()-scale*pair.midA());
            double dy=median(offsets),dx=median(xs),maxX=0,maxY=0;int full=0,endpoint=0;
            for(Pair pair:pairs){
                double ex=Math.abs(pair.dx()-dx);
                if(ex>X_TOL)continue;
                double et=Math.abs(pair.b.bodyTop-(scale*pair.a.bodyTop+dy)),eb=Math.abs(pair.b.bodyBottom-(scale*pair.a.bodyBottom+dy));
                if(Math.min(et,eb)<=tol){endpoint++;maxX=Math.max(maxX,ex);}
                if(Math.max(et,eb)<=tol){full++;maxY=Math.max(maxY,Math.max(et,eb));}
            }
            boolean fullOk=full>=8&&full*10>=common*9;
            boolean partialOk=common>=12&&full>=8&&full*10>=common*6&&endpoint*10>=common*9;
            if(!fullOk&&!partialOk)continue;
            solutions++;
            best=new Result(fullOk?"SEMELHANCA_GEOMETRICA_CANDIDATA":"CORRESPONDENCIA_PARCIAL_CANDIDATA",
                full,shift,common,maxY,dx,maxX,dy,scale,endpoint,"AFIM_VERTICAL");
        }
        if(solutions!=1)return rejected(solutions==0?"SEM_ALINHAMENTO_CONFIAVEL":"ALINHAMENTO_AMBIGUO");
        return best;
    }
}
