package br.dt.iqdemo;
import java.util.*;
import java.math.BigDecimal;
import java.math.RoundingMode;

// Experimental image geometry. Never fills missing bars or authenticates market data.
final class ChartCalibration {
    private ChartCalibration(){}
    static final class Grid {
        final boolean valid;final String reason;final double step,origin,maxResidual;final int[] slots,missing;
        Grid(boolean valid,String reason,double step,double origin,double residual,int[] slots,int[] missing){
            this.valid=valid;this.reason=reason;this.step=step;this.origin=origin;maxResidual=residual;this.slots=slots;this.missing=missing;
        }
    }
    static Grid rejected(String reason){return new Grid(false,reason,0,0,0,new int[0],new int[0]);}
    static Grid fit(ChartPixels.Result r){
        if(!r.pattern)return rejected("SEM_PADRAO_ACEITO");
        double[] x=new double[r.bodies.size()];for(int i=0;i<x.length;i++)x[i]=r.bodies.get(i).center();
        return fit(x);
    }
    static Grid fit(double[] x){
        if(x.length<8||x.length>120)return rejected("AMOSTRA_INSUFICIENTE");
        double[] gaps=new double[x.length-1];
        for(int i=0;i<x.length;i++){
            if(!Double.isFinite(x[i])||x[i]<0||x[i]>10000)return rejected("COORDENADA_INVALIDA");
            if(i>0){gaps[i-1]=x[i]-x[i-1];if(gaps[i-1]<=0)return rejected("CENTROS_NAO_ORDENADOS");}
        }
        double[] sorted=gaps.clone();Arrays.sort(sorted);
        double median=sorted[sorted.length/2];
        if(sorted.length%2==0)median=(median+sorted[sorted.length/2-1])/2;
        if(median<3)return rejected("PASSO_SUBPIXEL");
        int[] slots=new int[x.length];List<Integer> absent=new ArrayList<>();
        for(int i=1;i<x.length;i++){
            int steps=(int)Math.round(gaps[i-1]/median);
            if(steps<1||steps>8||Math.abs(gaps[i-1]/median-steps)>.38)return rejected("LACUNA_AMBIGUA");
            slots[i]=slots[i-1]+steps;
            for(int k=slots[i-1]+1;k<slots[i];k++)absent.add(k);
        }
        if(absent.size()>x.length/3)return rejected("LACUNAS_EXCESSIVAS");
        // Least-squares line across occupied slots. Residual checks reject a false lattice.
        double mx=0,ms=0;for(int i=0;i<x.length;i++){mx+=x[i]/x.length;ms+=(double)slots[i]/x.length;}
        double cov=0,var=0;for(int i=0;i<x.length;i++){double d=slots[i]-ms;cov+=d*(x[i]-mx);var+=d*d;}
        double step=cov/var,origin=mx-step*ms,residual=0;
        if(!Double.isFinite(step)||step<3||Math.abs(step-median)>.18*median)return rejected("PASSO_INCONSISTENTE");
        for(int i=0;i<x.length;i++)residual=Math.max(residual,Math.abs(x[i]-(origin+step*slots[i])));
        if(residual>Math.max(1.5,.28*step))return rejected("GRADE_INCONSISTENTE");
        int[] missing=new int[absent.size()];for(int i=0;i<missing.length;i++)missing[i]=absent.get(i);
        return new Grid(true,"GRADE_CANDIDATA",step,origin,residual,slots,missing);
    }
    static final class PriceScale {
        final double yTop,yBottom,high,low,perPixel,minimumUncertainty;final int decimals;
        PriceScale(double yt,double yb,double high,double low,double sampling){
            if(!Double.isFinite(yt)||!Double.isFinite(yb)||!Double.isFinite(high)||!Double.isFinite(low)||!Double.isFinite(sampling)
                ||yt<0||yb-yt<20||high<=low||low<=0||high>1e8||sampling<1||sampling>100)throw new IllegalArgumentException("ANCORAS_PRECO_INVALIDAS");
            yTop=yt;yBottom=yb;this.high=high;this.low=low;perPixel=(high-low)/(yb-yt);
            minimumUncertainty=perPixel*(2+sampling);
            if(!Double.isFinite(perPixel)||perPixel<1e-10)throw new IllegalArgumentException("ESCALA_PRECO_INSUFICIENTE");
            decimals=Math.max(0,Math.min(10,(int)Math.ceil(-Math.log10(perPixel))));
        }
        double price(double y){
            if(!Double.isFinite(y)||y<yTop||y>yBottom)throw new IllegalArgumentException("ANCORAS_NAO_ABRANGEM_FORMAS");
            double p=high-(y-yTop)*perPixel;
            return BigDecimal.valueOf(p).setScale(decimals,RoundingMode.HALF_UP).doubleValue();
        }
    }
    static double sourceY(int y,int y0,int ch,int sampleH){return y0+(long)y*ch/sampleH;}
    static double[] estimate(ChartPixels.Body b,PriceScale scale,int y0,int ch,int sampleH){
        double h=scale.price(sourceY(b.top,y0,ch,sampleH)),l=scale.price(sourceY(b.bottom,y0,ch,sampleH));
        double upper=scale.price(sourceY(b.bodyTop,y0,ch,sampleH)),lower=scale.price(sourceY(b.bodyBottom,y0,ch,sampleH));
        if(h<upper||upper<lower||lower<l||l<=0)throw new IllegalArgumentException("GEOMETRIA_OHLC_INVALIDA");
        return new double[]{b.color==2?lower:upper,h,l,b.color==2?upper:lower};
    }
    static final class TimeScale {
        final double secondsPerSlot,error,declared;
        final boolean compatible;
        TimeScale(Grid grid,double xLeft,double xRight,int elapsed,int period,double cropWidth,int sampleWidth){
            if(!grid.valid||!Double.isFinite(xLeft)||!Double.isFinite(xRight)||xLeft<0||xRight-xLeft<20||elapsed<1||elapsed>86400||period<1||period>3600||cropWidth<=0||sampleWidth<=0)
                throw new IllegalArgumentException("ANCORAS_TEMPO_INVALIDAS");
            double stepSource=grid.step*cropWidth/sampleWidth;
            secondsPerSlot=elapsed*stepSource/(xRight-xLeft);declared=period;
            error=Math.abs(secondsPerSlot-period)/period;
            // Includes a two-pixel click tolerance, not a proof of bar timestamps.
            compatible=error<=Math.max(.08,4/(xRight-xLeft));
        }
    }
}
