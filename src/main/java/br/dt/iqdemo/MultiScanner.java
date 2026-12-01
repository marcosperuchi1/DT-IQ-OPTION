package br.dt.iqdemo;
import java.util.*;
import java.time.Instant;
import java.io.*;
import java.nio.charset.StandardCharsets;

// Historical research only. All amounts virtual. No account or trade API.
final class MultiScanner {
    static final String VERSION="0.6-replay-v1";
    static final int MIN_BARS=600,MIN_SIGNALS=60,MAX_MARKETS=8,MAX_SESSION_SECONDS=14400;
    static final double INITIAL=1000,RISK=5,DD=.10;
    static final String[] MODES={"Blitz","Binárias","Digital","Forex","Commodities","Criptomoedas","Perpétuos","Ações","Índices","ETFs"};
    static boolean fixed(String mode){return mode.equals("Blitz")||mode.equals("Binárias");}
    static boolean supported(String mode){return Arrays.asList(MODES).contains(mode)&&!mode.equals("Digital")&&!mode.equals("Perpétuos");}
    static final class Market {
        final String asset,mode;final CandleCsv.Series series;final StrategyEngine.Config cfg;
        final boolean synthetic;final StrategyEngine.Indicators indicators;
        Market(String asset,String mode,CandleCsv.Series s,StrategyEngine.Config cfg,boolean synthetic){
            if(!asset.matches("[A-Z0-9]{1,12}(?:[/.-][A-Z0-9]{1,12}){0,2}(?:-OTC)?")||!supported(mode))throw new IllegalArgumentException("Ativo ou modalidade não suportado.");
            if(s.rows.size()<MIN_BARS||s.rows.size()>CandleCsv.MAX_ROWS||s.gapCount!=0||s.seconds<1||s.seconds>3600)
                throw new IllegalArgumentException("Scanner exige 600 a 5000 candles contínuos, intervalo de 1 a 3600 segundos.");
            for(int i=1;i<s.rows.size();i++)if(!StrategyEngine.contiguous(s,i-1,i))throw new IllegalArgumentException("Série descontínua.");
            this.asset=asset;this.mode=mode;series=s;this.cfg=cfg;this.synthetic=synthetic;
            indicators=new StrategyEngine.Indicators(s);
        }
        String key(){return mode+" | "+asset;}
    }
    static void check(List<Market> markets){
        if(markets.size()<2||markets.size()>MAX_MARKETS)throw new IllegalArgumentException("Adicione de 2 a 8 séries.");
        Market a=markets.get(0);Set<String> keys=new HashSet<>();
        for(Market m:markets){
            if(!keys.add(m.key()))throw new IllegalArgumentException("Série duplicada.");
            if(m.synthetic!=a.synthetic)throw new IllegalArgumentException("Não misture dados sintéticos e externos.");
            if(m.series.seconds!=a.series.seconds||m.series.rows.size()!=a.series.rows.size())throw new IllegalArgumentException("Use o mesmo intervalo e número de candles.");
            for(int i=0;i<a.series.rows.size();i++)if(!a.series.rows.get(i).time.equals(m.series.rows.get(i).time))throw new IllegalArgumentException("Os horários UTC devem coincidir.");
        }
    }
    // Same one-bar horizon, risk budget and round-trip cost accounting for both proxies.
    static double outcome(Market m,int index,int direction){
        CandleCsv.Candle c=m.series.rows.get(index);
        if(fixed(m.mode)){
            int sign=c.c.compareTo(c.o)*direction;
            return StrategyEngine.money(RISK*((sign>0?m.cfg.payout:sign<0?-1:0)-m.cfg.fee));
        }
        double raw=Math.max(-RISK,RISK*direction*(c.c.doubleValue()-c.o.doubleValue())/c.o.doubleValue());
        return StrategyEngine.money(raw-RISK*m.cfg.bps/10000);
    }
    static final class Score {
        final Market market;final int strategy;
        int n,n1,n2,wins;double sum,sum1,sum2,squares,mean,score;
        boolean eligible;
        Score(Market m,int k){market=m;strategy=k;}
        void add(double x,boolean first){n++;sum+=x;squares+=x*x;if(x>0)wins++;if(first){n1++;sum1+=x;}else{n2++;sum2+=x;}}
        void finish(){
            mean=n==0?0:sum/n;
            double variance=n<2?0:Math.max(0,(squares-sum*sum/n)/(n-1));
            score=n<2?0:mean-2*Math.sqrt(variance/n);
            // Descriptive penalty, NOT a confidence interval. Correlation/multiple testing remain.
            eligible=n>=MIN_SIGNALS&&n1>=15&&n2>=15&&sum1>0&&sum2>0&&score>0;
        }
        String key(){return market.key()+" | "+StrategyEngine.NAMES[strategy];}
    }
    static final class Pick {
        final Score score;final int direction;Pick(Score s,int d){score=s;direction=d;}
    }
    static Pick choose(List<Score> scores,int previous){
        Pick best=null;
        Map<String,Integer> signs=new HashMap<>();
        Set<String> conflict=new HashSet<>();
        for(Score s:scores){
            if(!s.eligible)continue;
            int d=s.market.indicators.directions[s.strategy][previous];if(d==0)continue;
            Integer old=signs.putIfAbsent(s.market.key(),d);if(old!=null&&old!=d)conflict.add(s.market.key());
        }
        for(Score s:scores){
            if(!s.eligible||conflict.contains(s.market.key()))continue;
            int d=s.market.indicators.directions[s.strategy][previous];if(d==0)continue;
            if(best==null||s.score>best.score.score||(s.score==best.score.score&&s.key().compareTo(best.score.key())<0))best=new Pick(s,d);
        }
        return best;
    }
    static final class Entry {
        final String market,strategy,signalTime,entryTime,exitTime;final int direction;final double score,net,balance;
        Entry(Pick pick,int i,double net,double balance){
            Market m=pick.score.market;market=m.key();strategy=StrategyEngine.NAMES[pick.score.strategy];direction=pick.direction;score=pick.score.score;
            signalTime=m.series.rows.get(i-1).time.plusSeconds(m.series.seconds).toString();
            entryTime=m.series.rows.get(i).time.toString();exitTime=m.series.rows.get(i).time.plusSeconds(m.series.seconds).toString();
            this.net=net;this.balance=balance;
        }
    }
    static final class Study {
        final List<Market> markets;final List<Score> scores;final List<Entry> entries=new ArrayList<>();
        final int split,end,seconds;
        int skipped,stoppedSteps,wins,losses,ties;double equity=INITIAL,peak=INITIAL,dd=0;String stop="FIM_SESSAO";
        Study(List<Market> m,List<Score> s,int split,int end,int seconds){markets=m;scores=s;this.split=split;this.end=end;this.seconds=seconds;}
    }
    static Study evaluate(List<Market> input,int durationMinutes){
        if(durationMinutes<1||durationMinutes>240)throw new IllegalArgumentException("Sessão de 1 a 240 minutos.");
        List<Market> markets=new ArrayList<>(input);check(markets);
        Market first=markets.get(0);int n=first.series.rows.size(),cut=n*7/10,seconds=first.series.seconds;
        int end=Math.min(n,cut+durationMinutes*60/seconds);
        if(end<=cut)throw new IllegalArgumentException("Sessão menor que um candle.");
        List<Score> scores=new ArrayList<>();
        for(Market m:markets)for(int k=0;k<StrategyEngine.NAMES.length;k++){
            Score s=new Score(m,k);
            // Only outcomes settled in the 70% reference; no score adjustment on evaluation.
            for(int i=1;i<cut;i++){
                int d=m.indicators.directions[k][i-1];if(d!=0)s.add(outcome(m,i,d),i<cut/2);
            }
            s.finish();scores.add(s);
        }
        Study result=new Study(markets,scores,cut,end,seconds);boolean stopped=false;
        for(int i=cut;i<end;i++){
            if(stopped){result.stoppedSteps++;continue;}
            // Score uses reference only; selection uses only the previous closed bar.
            Pick pick=choose(scores,i-1);
            if(pick==null){result.skipped++;continue;}
            // Worst modeled loss including cost. No doubling, leverage or borrowing.
            double worst=RISK*(1+(fixed(pick.score.market.mode)?pick.score.market.cfg.fee:pick.score.market.cfg.bps/10000));
            if(worst>result.equity||result.equity-worst<result.peak*(1-DD)-1e-8){
                result.stop="LIMITE_RISCO_PRE_ENTRADA";result.stoppedSteps++;stopped=true;continue;
            }
            double net=outcome(pick.score.market,i,pick.direction);
            result.equity=StrategyEngine.money(result.equity+net);result.peak=Math.max(result.peak,result.equity);
            result.dd=Math.max(result.dd,(result.peak-result.equity)/result.peak);
            if(net>0)result.wins++;else if(net<0)result.losses++;else result.ties++;
            result.entries.add(new Entry(pick,i,net,result.equity));
            if(result.dd>=DD-1e-9){result.stop="LIMITE_DRAWDOWN";stopped=true;}
        }
        return result;
    }
    static List<Market> synthetic()throws IOException{
        String[] assets={"EUR/USD","EUR/JPY","XAU","BTC","GBP/USD","US500"};
        String[] modes={"Forex","Blitz","Commodities","Criptomoedas","Binárias","Índices"};
        ArrayList<Market> list=new ArrayList<>();
        for(int k=0;k<assets.length;k++){
            Random rnd=new Random(606+k);double previous=100+20*k;StringBuilder b=new StringBuilder(CandleCsv.HEADER).append('\n');
            Instant start=Instant.parse("2025-01-02T00:00:00Z");
            for(int i=0;i<2400;i++){
                // Multiple deterministic regimes. Not calibrated to a real instrument.
                double drift=i<1680?(k%2==0?.12:.07)*Math.sin(i*.23+k):.08*Math.sin(i*.31+k);
                double noise=(rnd.nextDouble()-.5)*(k%3==0?.5:.18);
                double close=Math.max(1,previous+drift+noise);
                double h=Math.max(previous,close)+.02+rnd.nextDouble()*.08,l=Math.min(previous,close)-.02-rnd.nextDouble()*.08;
                b.append(String.format(Locale.ROOT,"%s,%.6f,%.6f,%.6f,%.6f%n",start.plusSeconds(30L*i),previous,h,l,close));previous=close;
            }
            CandleCsv.Series s=CandleCsv.parse(new ByteArrayInputStream(b.toString().getBytes(StandardCharsets.UTF_8)),30);
            list.add(new Market(assets[k],modes[k],s,new StrategyEngine.Config(80,0,10),true));
        }
        return list;
    }
}
