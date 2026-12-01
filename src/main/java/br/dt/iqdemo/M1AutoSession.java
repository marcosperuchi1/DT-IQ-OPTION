package br.dt.iqdemo;

import java.util.UUID;

/** Bounded foreground polling schedule. All mutations occur on the UI thread. */
final class M1AutoSession {
    static final long INTERVAL=60000L;
    static final int[] DURATIONS={5,15,30,60};
    final String id=UUID.randomUUID().toString();
    final long started,deadline,startedUtc;
    final int duration;
    final boolean[] enabled;
    final Counts[] counts={new Counts(),new Counts(),new Counts()};
    long nextAt,ended,endedUtc;
    String reason="";
    int rounds,cursor;
    boolean inRound;
    M1AutoSession(long now,long utc,int duration,boolean[] enabled){
        boolean valid=false;for(int n:DURATIONS)if(n==duration)valid=true;
        if(!valid||now<0||enabled==null||enabled.length!=3||(!enabled[0]&&!enabled[1]&&!enabled[2]))
            throw new IllegalArgumentException("Sessão automática inválida");
        this.enabled=enabled.clone();this.duration=duration;started=now;startedUtc=utc;
        deadline=now+duration*INTERVAL;nextAt=now;
    }
    boolean expired(long now){return now>=deadline;}
    boolean due(long now){return !inRound&&!expired(now)&&now>=nextAt&&reason.isEmpty();}
    boolean beginRound(long now){
        if(!due(now))return false;
        rounds++;cursor=0;inRound=true;
        nextAt=started+((now-started)/INTERVAL+1)*INTERVAL;
        return true;
    }
    int takeNext(long now){
        if(!inRound||expired(now)||!reason.isEmpty())return -1;
        while(cursor<enabled.length){int i=cursor++;if(enabled[i]){counts[i].attempts++;return i;}}
        inRound=false;
        // Do not burst through missed polling slots after a slow round.
        if(nextAt<now)nextAt=started+((now-started)/INTERVAL+1)*INTERVAL;
        return -1;
    }
    void finish(long now,long utc,String reason){
        if(!this.reason.isEmpty())return;
        ended=now;endedUtc=utc;this.reason=reason;inRound=false;
    }
    static final class Counts{
        int attempts,saved,empty,errors,interrupted;
        long candles,signals,noSignal,gaps;
        final long[] ops=new long[3],blocks=new long[3];
        final Cohort prior=new Cohort(),during=new Cohort();
        static final class Cohort {
            long candles,signals,noSignal;
            final long[] ops=new long[3],blocks=new long[3],net=new long[3];
            void add(int[] row){
                candles++;int n=0;for(int i=2;i<10;i++)if(row[i]!=0)n++;
                signals+=n;if(n==0)noSignal++;
                for(int g=0;g<3;g++){ops[g]+=row[10+g];blocks[g]+=row[13+g];net[g]+=row[16+g];}
            }
        }
        void accept(M1Ledger.Change c,long sessionStartUtc){
            if(c.count==0){empty++;return;}
            saved++;candles+=c.count;signals+=c.signals;noSignal+=c.noSignal;gaps+=c.gap;
            for(int g=0;g<3;g++){ops[g]+=c.ops[g];blocks[g]+=c.blocks[g];}
            for(int i=0;i<c.evidence.length;i++){
                long time=c.start+i*INTERVAL;
                (time<sessionStartUtc?prior:during).add(c.evidence[i]);
            }
        }
    }
}
