package br.dt.iqdemo;

import java.util.*;
import java.time.Instant;
import java.math.BigDecimal;

// Offline fixed-horizon research. Money is integer cents; no broker or network access.
final class ShortDemo {
    static final String VERSION="0.9-m1-v1";
    static final String[] NAMES={"EMA 9/21","RSI 14","MACD 12/26/9","Bollinger 20/2","Rompimento 20","Pullback EMA","Engolfo","Confluência"};
    static final String[] RULES={
        "EMA9 cruza EMA21 no último candle encerrado",
        "RSI14 cruza de volta acima de 30 ou abaixo de 70",
        "MACD cruza a linha de sinal EMA9",
        "Fechamento volta para dentro da banda após fechamento externo; SMA20 +/- 2 desvios",
        "Fechamento supera máxima ou mínima dos 20 candles anteriores",
        "EMA9/21 define tendência; candle toca EMA9 e fecha a favor da tendência",
        "Corpo atual engloba corpo anterior em direção oposta",
        "EMA9/21, MACD histograma e RSI (50-70 ou 30-50) concordam; ATR14/close entre 0.00005 e 0.004"
    };
    static final int INITIAL=1000000,RISK=2500,FEE=25,STAKE=RISK-FEE,PAYOUT_PERCENT=80,WIN=STAKE*PAYOUT_PERCENT/100-FEE,LOSS=-RISK,TIE=-FEE,LIMIT=20000,WARMUP=100;
    private ShortDemo(){}
    static int cross(double before,double after){return before<=0&&after>0?1:before>=0&&after<0?-1:0;}
    static int[] signals(List<CandleCsv.Candle> bars,int end){
        if(end<WARMUP||end>bars.size())throw new IllegalArgumentException("Aquecimento insuficiente");
        double e9=0,e21=0,e12=0,e26=0,signal=0,rsGain=0,rsLoss=0,atr=0;
        double oldDiff=0,oldHist=0,oldRsi=50,oldUpper=0,oldLower=0,oldClose=0;
        double diff=0,hist=0,rsi=50,upper=0,lower=0,close=0;
        for(int i=0;i<end;i++){
            CandleCsv.Candle b=bars.get(i);close=b.c.doubleValue();
            if(i==0){e9=e21=e12=e26=close;atr=b.h.doubleValue()-b.l.doubleValue();}
            else{
                e9+=(close-e9)*.2;e21+=(close-e21)/11;e12+=(close-e12)*2/13;e26+=(close-e26)*2/27;
                double change=close-oldClose,gain=Math.max(0,change),loss=Math.max(0,-change);
                if(i<=14){rsGain+=gain/14;rsLoss+=loss/14;}else{rsGain=(rsGain*13+gain)/14;rsLoss=(rsLoss*13+loss)/14;}
                double tr=Math.max(b.h.doubleValue()-b.l.doubleValue(),Math.max(Math.abs(b.h.doubleValue()-oldClose),Math.abs(b.l.doubleValue()-oldClose)));
                atr=(atr*13+tr)/14;
            }
            double macd=e12-e26;signal+=(macd-signal)*.2;hist=macd-signal;diff=e9-e21;
            rsi=rsLoss==0?(rsGain==0?50:100):100-100/(1+rsGain/rsLoss);
            if(i>=19){
                double mean=0,variance=0;for(int j=i-19;j<=i;j++)mean+=bars.get(j).c.doubleValue()/20;
                for(int j=i-19;j<=i;j++){double d=bars.get(j).c.doubleValue()-mean;variance+=d*d/20;}
                double sd=Math.sqrt(variance);upper=mean+2*sd;lower=mean-2*sd;
            }
            if(i==end-1)break;
            oldDiff=diff;oldHist=hist;oldRsi=rsi;oldUpper=upper;oldLower=lower;oldClose=close;
        }
        CandleCsv.Candle a=bars.get(end-2),b=bars.get(end-1);
        double ao=a.o.doubleValue(),ac=a.c.doubleValue(),bo=b.o.doubleValue(),bc=b.c.doubleValue(),bh=b.h.doubleValue(),bl=b.l.doubleValue();
        double hi=-Double.MAX_VALUE,lo=Double.MAX_VALUE;
        for(int j=end-21;j<end-1;j++){hi=Math.max(hi,bars.get(j).h.doubleValue());lo=Math.min(lo,bars.get(j).l.doubleValue());}
        int[] d=new int[NAMES.length];
        d[0]=cross(oldDiff,diff);
        d[1]=oldRsi<=30&&rsi>30?1:oldRsi>=70&&rsi<70?-1:0;
        d[2]=cross(oldHist,hist);
        d[3]=oldClose<oldLower&&close>=lower&&close<=upper?1:oldClose>oldUpper&&close<=upper&&close>=lower?-1:0;
        d[4]=bc>hi?1:bc<lo?-1:0;
        d[5]=diff>0&&bl<=e9&&bc>e9&&bc>bo?1:diff<0&&bh>=e9&&bc<e9&&bc<bo?-1:0;
        d[6]=ac<ao&&bc>bo&&bo<=ac&&bc>=ao?1:ac>ao&&bc<bo&&bo>=ac&&bc<=ao?-1:0;
        if(atr/close>=.00005&&atr/close<=.004)d[7]=diff>0&&hist>0&&rsi>=50&&rsi<=70?1:diff<0&&hist<0&&rsi>=30&&rsi<=50?-1:0;
        return d;
    }
    static boolean clickAllowed(boolean running,boolean focused,boolean ownRoot,boolean marker,boolean unique,boolean enabled,int requested,int expected){
        return running&&focused&&ownRoot&&marker&&unique&&enabled&&(requested==1||requested==-1)&&requested==expected;
    }
    static int outcome(CandleCsv.Candle c,int d){
        if(d!=1&&d!=-1)throw new IllegalArgumentException("Direção inválida");
        int sign=c.c.compareTo(c.o)*d;return sign>0?WIN:sign<0?LOSS:TIE;
    }
    static final class Trade{
        final String time,closedAt,open,close;final int direction,net,balance;
        Trade(CandleCsv.Candle bar,int d,int p,int balance){
            time=bar.time.toString();closedAt=bar.time.plusSeconds(60).toString();open=bar.o.toPlainString();close=bar.c.toPlainString();direction=d;net=p;this.balance=balance;
        }
    }
    static final class Book{
        int balance=INITIAL,peak=INITIAL,drawdown,wins,losses,ties,grossProfit,grossLoss,fees,skips,riskBlocks,unresolved,unresolvedDirection;
        String unresolvedTime="";
        final List<Trade> trades=new ArrayList<>();
        boolean can(){return balance>=RISK&&balance-RISK>=INITIAL-LIMIT&&balance-RISK>=peak-LIMIT;}
        void add(CandleCsv.Candle bar,int d){
            if(!can())throw new IllegalStateException("Limite de risco");
            int p=outcome(bar,d);balance+=p;fees+=FEE;
            if(p==WIN){wins++;grossProfit+=STAKE*PAYOUT_PERCENT/100;}
            else if(p==LOSS){losses++;grossLoss+=STAKE;}
            else ties++;
            peak=Math.max(peak,balance);drawdown=Math.max(drawdown,peak-balance);
            trades.add(new Trade(bar,d,p,balance));
        }
        int net(){return balance-INITIAL;}
    }
    static final class Replay{
        final List<CandleCsv.Candle> bars;
        final Book[] books=new Book[NAMES.length];
        final int start,minutes,primary;
        int done,expected;
        int[] planned;
        boolean entered,stopped;
        Replay(CandleCsv.Series s,int start,int minutes,int primary){
            if(s==null||s.seconds!=60||s.gapCount!=0||start<WARMUP||start+minutes>s.rows.size()||!(minutes==5||minutes==10||minutes==15)||primary<0||primary>=NAMES.length)throw new IllegalArgumentException("Série ou sessão inválida");
            for(int i=0;i<s.rows.size();i++){
                long t=s.rows.get(i).time.getEpochSecond();if(t%60!=0||(i>0&&t-s.rows.get(i-1).time.getEpochSecond()!=60))throw new IllegalArgumentException("M1 descontínuo");
            }
            this.bars=Collections.unmodifiableList(new ArrayList<>(s.rows));this.start=start;this.minutes=minutes;this.primary=primary;
            for(int i=0;i<books.length;i++)books[i]=new Book();
        }
        boolean finished(){return done==minutes||stopped;}
        int prepare(){
            if(finished()||planned!=null||entered)throw new IllegalStateException("Etapa inválida");
            planned=signals(bars,start+done);
            for(int i=0;i<planned.length;i++){
                if(planned[i]==0)books[i].skips++;
                else if(!books[i].can()){books[i].riskBlocks++;planned[i]=0;}
            }
            expected=planned[primary];return expected;
        }
        void enter(int ack){
            if(finished()||planned==null||entered||ack!=expected)throw new IllegalStateException("Clique não confirmado");
            entered=true;
        }
        void finishBar(){
            if(finished()||!entered||planned==null)throw new IllegalStateException("Sem entrada");
            CandleCsv.Candle bar=bars.get(start+done);
            for(int i=0;i<books.length;i++)if(planned[i]!=0)books[i].add(bar,planned[i]);
            done++;planned=null;entered=false;expected=0;
        }
        void stop(){
            if(stopped)return;
            if(entered&&planned!=null)for(int i=0;i<books.length;i++)if(planned[i]!=0){
                books[i].unresolved++;books[i].unresolvedDirection=planned[i];books[i].unresolvedTime=bars.get(start+done).time.toString();
            }
            stopped=true;planned=null;entered=false;expected=0;
        }
        List<CandleCsv.Candle> visible(){int end=start+done;return bars.subList(Math.max(0,end-38),end);}
    }
    static CandleCsv.Series artificial(){
        ArrayList<CandleCsv.Candle> bars=new ArrayList<>();Random r=new Random(909);
        Instant start=Instant.parse("2025-01-01T00:00:00Z");long previous=110000;
        for(int i=0;i<600;i++){
            long open=previous,move=Math.round(8*Math.sin(i*.14)+4*Math.cos(i*.053))+r.nextInt(9)-4;
            long close=open+move,high=Math.max(open,close)+1+r.nextInt(6),low=Math.min(open,close)-1-r.nextInt(6);
            bars.add(new CandleCsv.Candle(new String[]{start.plusSeconds(i*60L).toString(),decimal(open),decimal(high),decimal(low),decimal(close)}));previous=close;
        }
        return new CandleCsv.Series(bars,0,0,60);
    }
    private static String decimal(long v){return BigDecimal.valueOf(v,5).toPlainString();}
}
