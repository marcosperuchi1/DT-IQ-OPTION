package br.dt.iqdemo;
import java.util.*;

/** Pre-registered, closed-candle research proxies inspired by the supplied transcripts.
 * No live execution, no unfinished candles, no hindsight pivots, no volume inference.
 * Each rule emits -1/0/+1 independently and is evaluated in shadow only.
 */
final class AlexResearch {
    static final String VERSION="alex-shadow-ohlc-v1";
    static final String[] NAMES={
        "DT-ALEX 01 Rejeicao pivo Keltner","DT-ALEX 05 Reteste Keltner Aroon",
        "DT-ALEX 08 Suporte CCI","DT-ALEX 11 Rejeicao banda Keltner CCI",
        "DT-ALEX 17 Pivo MACD","DT-ALEX 18 Keltner MACD continuidade",
        "DT-ALEX 20 Faixa lateral","DT-ALEX 21 Reteste Bollinger MACD",
        "DT-ALEX 22 Falha consolidacao","DT-ALEX 23 Falso rompimento",
        "DT-ALEX 25 Supertrend flip MACD","DT-ALEX 26 Confluencia tripla",
        "DT-ALEX CTRL Supertrend","DT-ALEX CTRL Supertrend MACD"};
    static final String[] DEFINITIONS={
        "Pivo confirmado +/-3; candle anterior forte >=0.7 ATR; pavio >=2 corpos, toque da banda Keltner EMA20 ATR14*2, fechamento interno, nivel a <=0.3 ATR",
        "Cruzamento da EMA20 nos 2-6 candles anteriores; mantem lado, toca e rejeita linha central em 0.2 ATR; Aroon25 concorda",
        "CCI20 cruza de volta +/-100; teste de extremo dos 20 anteriores nos ultimos 3 candles, tolerancia 0.3 ATR",
        "Banda externa Keltner EMA20 ATR14*2 tocada; fechamento interno; CCI20 anterior extremo +/-100 e enfraquece; candle de rejeicao",
        "Pivo confirmado +/-3; toque em 0.3 ATR, rejeicao e histograma MACD12/26/9 concordante",
        "ER20>=0.30; 3 fechamentos no lado da EMA20; histograma MACD concorda, candle direcional sem exceder banda externa",
        "ER20<0.30, faixa 20 anteriores >=2 ATR, toque interno a 0.2 ATR da borda, rejeicao e fechamento afastado 0.2 ATR",
        "SMA20 central Bollinger; rejeicao em 0.2 ATR, EMA9/21 e histograma MACD concordam",
        "SMA20 central Bollinger: cruzamento em candle anterior devolvido por fechamento no candle atual",
        "Extremo congelado dos 20 anteriores: atravessa e fecha novamente dentro da faixa, afastamento >=0.2 ATR",
        "Mudanca de estado Supertrend ATR10*3 no candle fechado e histograma MACD alinhado",
        "Ultimos 2 topos e 2 fundos confirmados +/-3 ascendentes/descendentes; Supertrend ATR10*3 e histograma MACD concordam",
        "Controle de estado Supertrend ATR10*3, mesma amostra e alvo",
        "Controle Supertrend ATR10*3 e histograma MACD concordante, mesma amostra e alvo"};
    static final int COUNT=NAMES.length, HYPOTHESES=12;
    static int agree(boolean buy,boolean sell){return buy==sell?0:buy?1:-1;}
    static final class Frame{
        final int n;
        final double[] o,h,l,c,a14,a10,ema20,ema9,ema21,macd,sma20,cci,up,down;
        final int[] st;
        Frame(List<CandleCsv.Candle> rows,int end){
            n=end;o=new double[n];h=new double[n];l=new double[n];c=new double[n];a14=new double[n];a10=new double[n];
            ema20=new double[n];ema9=new double[n];ema21=new double[n];macd=new double[n];sma20=new double[n];cci=new double[n];up=new double[n];down=new double[n];st=new int[n];
            double e12=0,e26=0,sig=0;
            for(int i=0;i<n;i++){
                CandleCsv.Candle b=rows.get(i);o[i]=b.o.doubleValue();h[i]=b.h.doubleValue();l[i]=b.l.doubleValue();c[i]=b.c.doubleValue();
                double tr=i==0?h[i]-l[i]:Math.max(h[i]-l[i],Math.max(Math.abs(h[i]-c[i-1]),Math.abs(l[i]-c[i-1])));
                if(i==0){e12=e26=ema20[i]=ema9[i]=ema21[i]=c[i];}
                else{e12+=(c[i]-e12)*2/13;e26+=(c[i]-e26)*2/27;ema20[i]=ema20[i-1]+(c[i]-ema20[i-1])*2/21;ema9[i]=ema9[i-1]+(c[i]-ema9[i-1])*2/10;ema21[i]=ema21[i-1]+(c[i]-ema21[i-1])*2/22;}
                double diff=e12-e26;sig+=(diff-sig)*2/10;macd[i]=diff-sig;
                a14[i]=i<14?((i==0?0:a14[i-1]*i)+tr)/(i+1):(13*a14[i-1]+tr)/14;
                a10[i]=i<10?((i==0?0:a10[i-1]*i)+tr)/(i+1):(9*a10[i-1]+tr)/10;
                if(i>=19){
                    double s=0,tp=0;for(int z=i-19;z<=i;z++){s+=c[z];tp+=(h[z]+l[z]+c[z])/3;}
                    sma20[i]=s/20;tp/=20;double md=0;for(int z=i-19;z<=i;z++)md+=Math.abs((h[z]+l[z]+c[z])/3-tp)/20;
                    cci[i]=md==0?0:((h[i]+l[i]+c[i])/3-tp)/(.015*md);
                }
                if(i>=9){
                    double mid=(h[i]+l[i])/2,bu=mid+3*a10[i],bl=mid-3*a10[i];
                    if(i==9){up[i]=bu;down[i]=bl;st[i]=c[i]>=mid?1:-1;}
                    else{
                        up[i]=bu<up[i-1]||c[i-1]>up[i-1]?bu:up[i-1];
                        down[i]=bl>down[i-1]||c[i-1]<down[i-1]?bl:down[i-1];
                        st[i]=st[i-1]<0?(c[i]>up[i]?1:-1):(c[i]<down[i]?-1:1);
                    }
                }
            }
        }
        double hi(int from,int to){double m=-Double.MAX_VALUE;for(int i=from;i<to;i++)m=Math.max(m,h[i]);return m;}
        double lo(int from,int to){double m=Double.MAX_VALUE;for(int i=from;i<to;i++)m=Math.min(m,l[i]);return m;}
        double body(int i){return Math.abs(c[i]-o[i]);}
        boolean reject(int i,int d,double unit){return d==1?c[i]>o[i]||Math.min(c[i],o[i])-l[i]>=Math.max(body(i),.1*unit):c[i]<o[i]||h[i]-Math.max(c[i],o[i])>=Math.max(body(i),.1*unit);}
        boolean near(double value,double level,double tol){return Math.abs(value-level)<=tol;}
        boolean retest(int i,double[] line,int d,double tol){return d*(c[i-1]-line[i-1])>0&&d*(c[i]-line[i])>0&&near(d==1?l[i]:h[i],line[i],tol)&&reject(i,d,tol);}
        boolean recentCross(int i,double[] line,int d){
            for(int z=i-2;z>=i-6;z--){
                if(d*(c[z]-line[z])<=0)break;
                if(d*(c[z-1]-line[z-1])<=0){
                    for(int k=z+1;k<i;k++)if(d*(c[k]-line[k])<=0)return false;
                    return true;
                }
            }
            // Crossing on the immediately preceding closed candle is intentionally excluded.
            return false;
        }
        int aroon(int i){int hi=i,lo=i;for(int k=i-25;k<i;k++){if(h[k]>h[hi]||(h[k]==h[hi]&&k>hi))hi=k;if(l[k]<l[lo]||(l[k]==l[lo]&&k>lo))lo=k;}return Integer.compare(hi,lo);}
        double er(int i){double path=0;for(int k=i-19;k<=i;k++)path+=Math.abs(c[k]-c[k-1]);return path==0?0:Math.abs(c[i]-c[i-20])/path;}
        double upper(int i){return ema20[i]+2*a14[i];}
        double lower(int i){return ema20[i]-2*a14[i];}
    }
    // Pivots must be strictly greater/less than all six neighbors. At decision i,
    // only pivots with all right-hand bars closed BEFORE i are eligible.
    static double[] pivots(Frame f,int before,boolean high){
        double[] values={Double.NaN,Double.NaN};
        for(int k=before-4;k>=Math.max(3,before-160);k--){
            double v=high?f.h[k]:f.l[k];boolean good=true;
            for(int z=k-3;z<=k+3;z++)if(z!=k&&(high?f.h[z]>=v:f.l[z]<=v)){good=false;break;}
            if(good){if(Double.isNaN(values[0]))values[0]=v;else{values[1]=v;break;}}
        }
        return values;
    }
    static int[] signals(List<CandleCsv.Candle> rows,int end){
        if(end<100||end>rows.size())throw new IllegalArgumentException("Aquecimento Alex");
        Frame f=new Frame(rows,end);int i=end-1;int[] out=new int[COUNT];
        double unit=f.a14[i-1];if(!(unit>0)||!Double.isFinite(unit))return out;
        double[] top=pivots(f,i,true),bottom=pivots(f,i,false);
        double hi=f.hi(i-20,i),lo=f.lo(i-20,i),c=f.c[i],o=f.o[i],p=f.c[i-1],h=f.h[i],l=f.l[i],body=f.body(i);
        double er=f.er(i),mac=f.macd[i],tol=.2*unit;
        boolean nearHi=f.near(h,top[0],.3*unit),nearLo=f.near(l,bottom[0],.3*unit);
        boolean inside=c>lo&&c<hi,rejUp=f.reject(i,1,unit),rejDn=f.reject(i,-1,unit);
        boolean longWick=h-Math.max(c,o)>=Math.max(2*body,.2*unit),shortWick=Math.min(c,o)-l>=Math.max(2*body,.2*unit);
        out[0]=agree(nearLo&&shortWick&&p<f.o[i-1]&&f.body(i-1)>=.7*unit&&l<=f.lower(i)&&c>f.lower(i),nearHi&&longWick&&p>f.o[i-1]&&f.body(i-1)>=.7*unit&&h>=f.upper(i)&&c<f.upper(i));
        int ar=f.aroon(i);
        out[1]=agree(ar>0&&f.recentCross(i,f.ema20,1)&&f.retest(i,f.ema20,1,tol),ar<0&&f.recentCross(i,f.ema20,-1)&&f.retest(i,f.ema20,-1,tol));
        // Compare lows/highs of the three recent bars against a reference frozen before them.
        double earlierLo=f.lo(i-22,i-2),earlierHi=f.hi(i-22,i-2);
        out[2]=agree(f.cci[i-1]<=-100&&f.cci[i]>-100&&f.lo(i-2,i+1)<=earlierLo+.3*unit&&c>earlierLo, f.cci[i-1]>=100&&f.cci[i]<100&&f.hi(i-2,i+1)>=earlierHi-.3*unit&&c<earlierHi);
        out[3]=agree(l<=f.lower(i)&&c>f.lower(i)&&f.cci[i-1]<=-100&&f.cci[i]>f.cci[i-1]&&rejUp,h>=f.upper(i)&&c<f.upper(i)&&f.cci[i-1]>=100&&f.cci[i]<f.cci[i-1]&&rejDn);
        out[4]=agree(nearLo&&rejUp&&mac>0,nearHi&&rejDn&&mac<0);
        boolean holdUp=true,holdDn=true;for(int k=i-2;k<=i;k++){holdUp&=f.c[k]>f.ema20[k];holdDn&=f.c[k]<f.ema20[k];}
        out[5]=agree(er>=.30&&c>f.c[i-20]&&holdUp&&mac>0&&c>o&&c<f.upper(i),er>=.30&&c<f.c[i-20]&&holdDn&&mac<0&&c<o&&c>f.lower(i));
        out[6]=agree(er<.30&&hi-lo>=2*unit&&inside&&l>=lo&&l<=lo+tol&&c>=lo+tol&&rejUp,er<.30&&hi-lo>=2*unit&&inside&&h<=hi&&h>=hi-tol&&c<=hi-tol&&rejDn);
        out[7]=agree(f.ema9[i]>f.ema21[i]&&mac>0&&f.retest(i,f.sma20,1,tol),f.ema9[i]<f.ema21[i]&&mac<0&&f.retest(i,f.sma20,-1,tol));
        out[8]=agree(f.c[i-2]>f.sma20[i-2]&&p<f.sma20[i-1]&&c>f.sma20[i],f.c[i-2]<f.sma20[i-2]&&p>f.sma20[i-1]&&c<f.sma20[i]);
        out[9]=agree(l<lo&&inside&&c>=lo+tol,h>hi&&inside&&c<=hi-tol);
        out[10]=agree(f.st[i-1]<0&&f.st[i]>0&&mac>0,f.st[i-1]>0&&f.st[i]<0&&mac<0);
        out[11]=agree(top[0]>top[1]&&bottom[0]>bottom[1]&&f.st[i]>0&&mac>0,top[0]<top[1]&&bottom[0]<bottom[1]&&f.st[i]<0&&mac<0);
        out[12]=f.st[i];out[13]=agree(f.st[i]>0&&mac>0,f.st[i]<0&&mac<0);
        return out;
    }
}
