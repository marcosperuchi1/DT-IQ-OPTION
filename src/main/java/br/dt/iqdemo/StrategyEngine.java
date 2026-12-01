package br.dt.iqdemo;

import java.util.*;
import java.time.Instant;
import java.math.BigDecimal;
import java.math.RoundingMode;

// Pure offline research. No account access, broker SDK, or order execution.
final class StrategyEngine {
    static final String VERSION="0.5-fixed-v1";
    static final String[] NAMES={"EMA_9_21","RSI_14_RETORNO","MACD_12_26_9","BOLLINGER_20_2","ROMPIMENTO_20_ATR","MOMENTUM_5_ATR"};
    static final String[] POLICIES={"LINEAR_FIXO","PAGAMENTO_FIXO","PAGAMENTO_G0_G1_G2"};
    static final int WARMUP=60, MIN_ROWS=200, MIN_TRADES=30, SAMPLE_MAX=40;
    static final double INITIAL=1000, BASE=5, LINEAR_NOTIONAL=100, STAKE_CAP=30, DD_LIMIT=.10;
    private StrategyEngine(){}
    static final class Config {
        final double payout, fee, bps;
        Config(double payoutPct,double feePct,double roundTripBps){
            if(!Double.isFinite(payoutPct)||payoutPct<10||payoutPct>100||!Double.isFinite(feePct)||feePct<0||feePct>5||!Double.isFinite(roundTripBps)||roundTripBps<0||roundTripBps>100)
                throw new IllegalArgumentException("Retorno 10-100%; taxa 0-5%; custo linear 0-100 bps.");
            payout=payoutPct/100;fee=feePct/100;bps=roundTripBps;
        }
    }
    static final class Indicators {
        final int n;
        final double[] e9,e21,e12,e26,macd,signal,rsi,atr,mid,upper,lower;
        final int[] age;
        final int[][] directions;
        Indicators(CandleCsv.Series series){
            List<CandleCsv.Candle> rows=series.rows;n=rows.size();
            e9=new double[n];e21=new double[n];e12=new double[n];e26=new double[n];macd=new double[n];signal=new double[n];rsi=new double[n];atr=new double[n];mid=new double[n];upper=new double[n];lower=new double[n];
            age=new int[n];directions=new int[NAMES.length][n];
            double gain=0,loss=0,tr=0;
            for(int i=0;i<n;i++){
                CandleCsv.Candle row=rows.get(i);double c=row.c.doubleValue(),h=row.h.doubleValue(),l=row.l.doubleValue();
                boolean first=i==0||!contiguous(series,i-1,i);
                age[i]=first?1:age[i-1]+1;
                if(first){
                    e9[i]=e21[i]=e12[i]=e26[i]=c;macd[i]=signal[i]=0;gain=loss=0;tr=h-l;
                }else{
                    double prev=rows.get(i-1).c.doubleValue(),d=c-prev;
                    e9[i]=ema(e9[i-1],c,9);e21[i]=ema(e21[i-1],c,21);e12[i]=ema(e12[i-1],c,12);e26[i]=ema(e26[i-1],c,26);
                    macd[i]=e12[i]-e26[i];signal[i]=ema(signal[i-1],macd[i],9);
                    double trueRange=Math.max(h-l,Math.max(Math.abs(h-prev),Math.abs(l-prev)));
                    if(age[i]<=15){
                        int count=age[i]-1;
                        gain=(gain*(count-1)+Math.max(d,0))/count;loss=(loss*(count-1)+Math.max(-d,0))/count;
                    }else{gain=(13*gain+Math.max(d,0))/14;loss=(13*loss+Math.max(-d,0))/14;}
                    if(age[i]<=14)tr=(tr*(age[i]-1)+trueRange)/age[i];else tr=(13*tr+trueRange)/14;
                }
                rsi[i]=loss==0?(gain==0?50:100):100-100/(1+gain/loss);atr[i]=tr;
                if(age[i]>=20){
                    double mean=0,var=0;
                    for(int k=i-19;k<=i;k++)mean+=rows.get(k).c.doubleValue()/20;
                    for(int k=i-19;k<=i;k++){double d=rows.get(k).c.doubleValue()-mean;var+=d*d/20;}
                    mid[i]=mean;double std=Math.sqrt(var);upper[i]=mean+2*std;lower[i]=mean-2*std;
                }
                if(age[i]<WARMUP||i==0)continue;
                double prev=rows.get(i-1).c.doubleValue();
                directions[0][i]=cross(e9[i-1]-e21[i-1],e9[i]-e21[i]);
                if(rsi[i-1]<30&&rsi[i]>=30)directions[1][i]=1;
                else if(rsi[i-1]>70&&rsi[i]<=70)directions[1][i]=-1;
                directions[2][i]=cross(macd[i-1]-signal[i-1],macd[i]-signal[i]);
                if(prev<lower[i-1]&&c>=lower[i])directions[3][i]=1;
                else if(prev>upper[i-1]&&c<=upper[i])directions[3][i]=-1;
                double high=-Double.MAX_VALUE,low=Double.MAX_VALUE;
                for(int k=i-20;k<i;k++){high=Math.max(high,rows.get(k).h.doubleValue());low=Math.min(low,rows.get(k).l.doubleValue());}
                if(c>high+.1*atr[i-1])directions[4][i]=1;
                else if(c<low-.1*atr[i-1])directions[4][i]=-1;
                double m=c-rows.get(i-5).c.doubleValue(),pm=prev-rows.get(i-6).c.doubleValue();
                if(atr[i]>0&&atr[i-1]>0){
                    if(pm<=atr[i-1]&&m>atr[i]&&c>e21[i])directions[5][i]=1;
                    else if(pm>=-atr[i-1]&&m< -atr[i]&&c<e21[i])directions[5][i]=-1;
                }
            }
        }
    }
    static double ema(double prev,double value,int n){return prev+(value-prev)*2/(n+1);}
    static int cross(double old,double now){return old<=0&&now>0?1:old>=0&&now<0?-1:0;}
    static boolean contiguous(CandleCsv.Series s,int a,int b){return b==a+1&&s.rows.get(b).time.getEpochSecond()-s.rows.get(a).time.getEpochSecond()==s.seconds;}
    static double money(double d){return BigDecimal.valueOf(d).setScale(6,RoundingMode.HALF_UP).doubleValue();}
    static final class Trade {
        final int index, direction, stage;final double stake,entry,exit,net,cost,equity;
        Trade(int i,int d,int stage,double stake,double entry,double exit,double net,double cost,double equity){
            index=i;direction=d;this.stage=stage;this.stake=stake;this.entry=entry;this.exit=exit;this.net=net;this.cost=cost;this.equity=equity;
        }
    }
    static final class Run {
        final String strategy,policy,phase;
        final int from,to;
        double equity=INITIAL,peak=INITIAL,maxDD=0,grossWins=0,grossLosses=0,costs=0,maxStake=0,totalStake=0;
        int trades,wins,losses,ties,signals,skippedGap,skippedRisk,lossStreak,maxLossStreak,cyclesWon,cyclesLost,cyclesNeutral,cyclesInterrupted;
        int afterLoss,winAfterLoss,afterTwoLoss,winAfterTwoLoss;
        final int[] stageTrades=new int[3],stageWins=new int[3],stageLosses=new int[3],stageTies=new int[3];
        final double[] stageNet=new double[3];
        final List<Trade> samples=new ArrayList<>();
        final List<Double> curve=new ArrayList<>();
        String stop="FIM_AMOSTRA";
        Run(String strategy,String policy,String phase,int from,int to){this.strategy=strategy;this.policy=policy;this.phase=phase;this.from=from;this.to=to;curve.add(INITIAL);}
        double net(){return money(equity-INITIAL);}
        boolean sufficient(){return trades>=MIN_TRADES;}
    }
    static double requiredStake(double cycleLoss,Config cfg){
        // Virtual-only recovery hypothesis; fees charged on stake; round upward to cents.
        return Math.ceil((cycleLoss+BASE*(cfg.payout-cfg.fee))/(cfg.payout-cfg.fee)*100-1e-9)/100;
    }
    static Run run(CandleCsv.Series s,int[] direction,int strategy,int policy,Config cfg,int from,int to,String phase){
        Run r=new Run(NAMES[strategy],POLICIES[policy],phase,from,to);
        boolean binary=policy!=0,progressive=policy==2,stopped=false;
        int stage=0,priorLoss=0;double cycleLoss=0,cycleNet=0;
        for(int i=Math.max(1,from);i<to;i++){
            if(!contiguous(s,i-1,i)){
                if(stage>0&&binary)r.cyclesInterrupted++;
                stage=priorLoss=0;cycleLoss=cycleNet=0;
                if(direction[i-1]!=0)r.skippedGap++;
                continue;
            }
            int d=direction[i-1];if(d==0)continue;r.signals++;
            if(stopped){r.skippedRisk++;continue;}
            CandleCsv.Candle bar=s.rows.get(i);
            double entry=bar.o.doubleValue(),exit=bar.c.doubleValue();
            double stake=binary?(progressive&&stage>0?requiredStake(cycleLoss,cfg):BASE):LINEAR_NOTIONAL;
            // Reject a recovery attempt beyond its cap; never silently raise stake or borrow.
            double max=binary?STAKE_CAP:LINEAR_NOTIONAL;
            double cost=stake*(binary?cfg.fee:cfg.bps/10000);
            if(stake>max+1e-9||stake+cost>r.equity+1e-9){
                r.stop=stake>max?"LIMITE_EXPOSICAO":"CAPITAL_INSUFICIENTE";r.skippedRisk++;stopped=true;continue;
            }
            double raw;
            if(binary){
                int outcome=bar.c.compareTo(bar.o)*d;
                raw=outcome>0?stake*cfg.payout:outcome<0?-stake:0;
            }else{
                // Stylized fixed-notional, linear directional return. No intrabar execution model.
                // Loss limited to virtual exposure; no leverage, financing or margin model.
                raw=Math.max(-stake,stake*d*(exit-entry)/entry);
            }
            double net=money(raw-cost);int result=net>0?1:net<0?-1:0;
            r.trades++;r.costs+=cost;r.totalStake+=stake;r.maxStake=Math.max(r.maxStake,stake);
            if(priorLoss>=1){r.afterLoss++;if(result>0)r.winAfterLoss++;}
            if(priorLoss>=2){r.afterTwoLoss++;if(result>0)r.winAfterTwoLoss++;}
            if(result>0){r.wins++;r.grossWins+=net;r.lossStreak=0;priorLoss=0;}
            else if(result<0){r.losses++;r.grossLosses-=net;r.lossStreak++;priorLoss++;r.maxLossStreak=Math.max(r.maxLossStreak,r.lossStreak);}
            else{r.ties++;r.lossStreak=0;priorLoss=0;}
            r.equity=money(r.equity+net);r.peak=Math.max(r.peak,r.equity);
            r.maxDD=Math.max(r.maxDD,(r.peak-r.equity)/r.peak);r.curve.add(r.equity);
            int st=binary?stage:0;
            r.stageTrades[st]++;r.stageNet[st]+=net;
            if(result>0)r.stageWins[st]++;else if(result<0)r.stageLosses[st]++;else r.stageTies[st]++;
            if(r.samples.size()<SAMPLE_MAX)r.samples.add(new Trade(i,d,st,stake,entry,exit,net,cost,r.equity));
            if(binary){
                cycleNet+=net;
                if(result<0&&stage<2){cycleLoss-=net;stage++;}
                else{
                    if(cycleNet>1e-8)r.cyclesWon++;else if(cycleNet< -1e-8)r.cyclesLost++;else r.cyclesNeutral++;
                    stage=0;cycleLoss=cycleNet=0;
                }
            }
            if(r.maxDD>=DD_LIMIT||r.equity<=0){r.stop="LIMITE_DRAWDOWN_FECHAMENTO";stopped=true;}
        }
        if(binary&&stage>0)r.cyclesInterrupted++;
        return r;
    }
    static final class Study {
        final int split;final Indicators indicators;final List<Run> runs;
        Study(int split,Indicators indicators,List<Run> runs){this.split=split;this.indicators=indicators;this.runs=runs;}
    }
    static Study evaluate(CandleCsv.Series s,Config cfg){
        if(s.rows.size()<MIN_ROWS)throw new IllegalArgumentException("Importe pelo menos 200 candles; o exemplo de 4 candles não serve para backtest.");
        int cut=s.rows.size()*7/10;
        Indicators ind=new Indicators(s);List<Run> out=new ArrayList<>();
        for(int i=0;i<NAMES.length;i++)for(int p=0;p<POLICIES.length;p++){
            out.add(run(s,ind.directions[i],i,p,cfg,0,cut,"REFERENCIA_70"));
            out.add(run(s,ind.directions[i],i,p,cfg,cut,s.rows.size(),"AVALIACAO_30"));
        }
        return new Study(cut,ind,out);
    }
    static String synthetic(){
        // deterministic stress fixture, not a price source or performance evidence.
        StringBuilder b=new StringBuilder(CandleCsv.HEADER).append('\n');
        Instant start=Instant.parse("2025-01-02T12:00:00Z");double prev=1.1;
        Random rnd=new Random(505);
        for(int i=0;i<1200;i++){
            double drift=(i/90%2==0?1:-1)*.00006;
            double c=prev+drift+.00016*Math.sin(i*.23)+.00015*(rnd.nextDouble()-.5);
            double h=Math.max(prev,c)+.00004+rnd.nextDouble()*.00010,l=Math.min(prev,c)-.00004-rnd.nextDouble()*.00010;
            b.append(String.format(Locale.ROOT,"%s,%.6f,%.6f,%.6f,%.6f%n",start.plusSeconds(60L*i),prev,h,l,c));prev=c;
        }
        return b.toString();
    }
}
