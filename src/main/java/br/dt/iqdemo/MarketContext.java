package br.dt.iqdemo;
import java.util.*;

/** Fixed ex ante context and parameter variations, using closed bars only. */
final class MarketContext {
    static final String VERSION="er20-tr20-vs40-v1";
    static final String[] NAMES={"LATERAL_NORMAL","LATERAL_VOL_ALTA","ALTA_NORMAL","ALTA_VOL_ALTA","BAIXA_NORMAL","BAIXA_VOL_ALTA"};
    static final int COUNT=NAMES.length,UNKNOWN=-1;
    static final int ORIGINAL_VARIANTS=6;
    static final String[] VARIANTS=join(new String[]{"LAB EMA 5/13","LAB EMA 12/26","LAB RSI 7","LAB RSI 21","LAB Rompimento 10","LAB Rompimento 40"},AlexResearch.NAMES);
    static final String[] DEFINITIONS=join(new String[]{"Cruzamento EMA5/13","Cruzamento EMA12/26","RSI7 retorna de 30/70","RSI21 retorna de 30/70","Fechamento rompe extremos das 10 velas anteriores","Fechamento rompe extremos das 40 velas anteriores"},AlexResearch.DEFINITIONS);
    static String[] join(String[] a,String[] b){String[] out=Arrays.copyOf(a,a.length+b.length);System.arraycopy(b,0,out,a.length,b.length);return out;}
    final int id;
    final double efficiency,relativeVolatility,atrFraction;
    MarketContext(int id,double e,double v,double a){this.id=id;efficiency=e;relativeVolatility=v;atrFraction=a;}
    static MarketContext classify(List<CandleCsv.Candle> rows,boolean[] traded,int end){
        if(end<61||end>rows.size()||traded.length<end)throw new IllegalArgumentException("Janela contexto");
        int active=0;double path=0,trRecent=0,trPrior=0;
        for(int j=end-60;j<end;j++){
            if(traded[j])active++;
            CandleCsv.Candle b=rows.get(j);double c=b.c.doubleValue(),prev=rows.get(j-1).c.doubleValue();
            double h=b.h.doubleValue(),l=b.l.doubleValue();
            double tr=Math.max(h-l,Math.max(Math.abs(h-prev),Math.abs(l-prev)));
            if(j>=end-20){path+=Math.abs(c-prev);trRecent+=tr/20;}else trPrior+=tr/40;
        }
        double close=rows.get(end-1).c.doubleValue(),delta=close-rows.get(end-21).c.doubleValue();
        if(active<45||!traded[end-1]||trPrior<=0||close<=0)return new MarketContext(UNKNOWN,0,0,0);
        double e=path==0?0:Math.min(1,Math.abs(delta)/path),v=trRecent/trPrior,a=trRecent/close;
        if(!Double.isFinite(e)||!Double.isFinite(v)||!Double.isFinite(a))return new MarketContext(UNKNOWN,0,0,0);
        int trend=e<.30||delta==0?0:delta>0?1:2;
        return new MarketContext(trend*2+(v>=1.20?1:0),e,v,a);
    }
    static int cross(double prev,double now){return prev<=0&&now>0?1:prev>=0&&now<0?-1:0;}
    static int emaCross(List<CandleCsv.Candle> rows,int end,int fast,int slow){
        double a=rows.get(0).c.doubleValue(),b=a,prev=0;
        for(int i=1;i<end;i++){prev=a-b;double c=rows.get(i).c.doubleValue();a+=(c-a)*2/(fast+1);b+=(c-b)*2/(slow+1);}
        return cross(prev,a-b);
    }
    static double rsi(double g,double l){return l==0?(g==0?50:100):100-100/(1+g/l);}
    static int rsiReturn(List<CandleCsv.Candle> rows,int end,int period){
        double gain=0,loss=0,previous=50;
        for(int i=1;i<end;i++){
            previous=rsi(gain,loss);
            double change=rows.get(i).c.doubleValue()-rows.get(i-1).c.doubleValue();
            double g=Math.max(0,change),l=Math.max(0,-change);
            if(i<=period){gain+=g/period;loss+=l/period;}
            else{gain=(gain*(period-1)+g)/period;loss=(loss*(period-1)+l)/period;}
        }
        double now=rsi(gain,loss);
        return previous<=30&&now>30?1:previous>=70&&now<70?-1:0;
    }
    static int breakout(List<CandleCsv.Candle> rows,int end,int period){
        double hi=-Double.MAX_VALUE,lo=Double.MAX_VALUE;
        for(int i=end-1-period;i<end-1;i++){hi=Math.max(hi,rows.get(i).h.doubleValue());lo=Math.min(lo,rows.get(i).l.doubleValue());}
        double c=rows.get(end-1).c.doubleValue();return c>hi?1:c<lo?-1:0;
    }
    static int[] variants(List<CandleCsv.Candle> rows,int end){
        if(end<100||end>rows.size())throw new IllegalArgumentException("Aquecimento variantes");
        int[] old={emaCross(rows,end,5,13),emaCross(rows,end,12,26),rsiReturn(rows,end,7),rsiReturn(rows,end,21),breakout(rows,end,10),breakout(rows,end,40)};
        int[] out=Arrays.copyOf(old,VARIANTS.length);int[] alex=AlexResearch.signals(rows,end);System.arraycopy(alex,0,out,ORIGINAL_VARIANTS,alex.length);return out;
    }
}
