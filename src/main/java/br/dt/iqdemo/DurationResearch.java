package br.dt.iqdemo;

import java.util.*;

/** Prospective, fixed-entry, multi-expiry shadow experiment. No selection or wallet. */
final class DurationResearch {
    static final String VERSION="duration-shadow-m1-v1|56-rules|1,3,5,10,15,30,60,120";
    static final int[] MINUTES={1,3,5,10,15,30,60,120};
    static final int H=MINUTES.length,A=ProspectiveScan.N,K=56,R=7,UNKNOWN=6;
    static final int PENDING=3,MISSING=2,CENSORED=4,NO_SIGNAL=5;
    static final long M=ProspectiveScan.MINUTE;
    static int key(int h,int a,int k,int r){if(h<0||h>=H||a<0||a>=A||k<0||k>=K||r<0||r>=R)throw new IllegalArgumentException("Chave multiduracao");return ((h*A+a)*K+k)*R+r;}
    static int horizon(int key){return key/R/K/A;}
    static int asset(int key){return key/R/K%A;}
    static int rule(int key){return key/R%K;}
    static int regime(int key){return key%R;}
    static void require(boolean b,String why){if(!b)throw new IllegalArgumentException(why);}
    static final class Pair {
        final ProspectiveScan.Stats result=new ProspectiveScan.Stats(),m1=new ProspectiveScan.Stats();
        long last;
        void add(long t,int v,int baseline){
            require(t>last&&t%M==0&&Math.abs(v)<=1&&Math.abs(baseline)<=1,"Ordem multiduracao");
            result.add(v);m1.add(baseline);last=t;
        }
    }
    static final class Memory {
        final long since;
        long lastRegistered;
        final long[] issued=new long[H],resolved=new long[H],missing=new long[H],censored=new long[H];
        final TreeMap<Integer,Pair> records=new TreeMap<>();
        Memory(long since){require(ContextMemory.RULES==K&&MarketContext.COUNT==UNKNOWN&&since>=0&&since%M==0,"Schema multiduracao");this.since=since;lastRegistered=since;}
        long pending(int h){return issued[h]-resolved[h]-missing[h]-censored[h];}
        void abandonInterrupted(){for(int h=0;h<H;h++)censored[h]+=pending(h);}
        void record(int h,Signal s,long t,int actual,int base){
            int k=key(h,s.asset,s.rule,s.regime);
            Pair p=records.get(k);if(p==null){p=new Pair();records.put(k,p);}
            p.add(t,actual*s.direction,base*s.direction);resolved[h]++;
        }
        String encode(String legacy,String context){
            StringBuilder b=new StringBuilder(VERSION).append('\n').append(RecentM1.sha(legacy)).append('\n').append(RecentM1.sha(context)).append('\n').append(since).append(',').append(lastRegistered).append('\n');
            for(int h=0;h<H;h++)b.append(issued[h]).append(',').append(resolved[h]).append(',').append(missing[h]).append(',').append(censored[h]).append('\n');
            for(Map.Entry<Integer,Pair> e:records.entrySet()){
                Pair p=e.getValue();b.append(e.getKey()).append(',').append(p.last).append(',').append(p.result.wins).append(',').append(p.result.losses).append(',').append(p.result.ties).append(',').append(p.m1.wins).append(',').append(p.m1.losses).append(',').append(p.m1.ties).append('\n');
            }
            String raw=b.toString();return RecentM1.sha(raw)+"\n"+raw;
        }
        static long nonnegative(String v){long n=Long.parseLong(v);require(n>=0,"Contador multiduracao");return n;}
        static int count(String v){long n=nonnegative(v);require(n<=Integer.MAX_VALUE/3,"Contador multiduracao");return (int)n;}
        static Memory decode(String raw,String legacy,String context,long committed){
            require(CheckpointStorage.signed(raw),"Integridade multiduracao");
            String[] l=raw.substring(65).split("\n",-1);require(l.length>=H+5&&l.length<=H+5+H*A*K*R&&VERSION.equals(l[0])&&RecentM1.sha(legacy).equals(l[1])&&RecentM1.sha(context).equals(l[2])&&l[l.length-1].isEmpty(),"Checkpoint multiduracao incompativel");
            String[] header=l[3].split(",",-1);require(header.length==2,"Cabecalho multiduracao");Memory m=new Memory(nonnegative(header[0]));
            m.lastRegistered=nonnegative(header[1]);require(m.lastRegistered>=m.since&&m.lastRegistered<=committed&&m.lastRegistered%M==0,"Relogio multiduracao");
            for(int h=0;h<H;h++){
                String[] f=l[4+h].split(",",-1);require(f.length==4,"Contadores multiduracao");m.issued[h]=nonnegative(f[0]);m.resolved[h]=nonnegative(f[1]);m.missing[h]=nonnegative(f[2]);m.censored[h]=nonnegative(f[3]);
                require(m.issued[h]<=Integer.MAX_VALUE&&m.resolved[h]<=m.issued[h]&&m.missing[h]<=m.issued[h]-m.resolved[h]&&m.censored[h]<=m.issued[h]-m.resolved[h]-m.missing[h]&&(h==0||m.issued[h]==m.issued[0]),"Balanco multiduracao");
            }
            long[] sums=new long[H];int prev=-1;
            for(int i=H+4;i<l.length-1;i++){
                String[] f=l[i].split(",",-1);require(f.length==8,"Registro multiduracao");int k=count(f[0]);require(k>prev&&k<H*A*K*R,"Indice multiduracao");prev=k;
                Pair p=new Pair();p.last=nonnegative(f[1]);p.result.wins=count(f[2]);p.result.losses=count(f[3]);p.result.ties=count(f[4]);p.m1.wins=count(f[5]);p.m1.losses=count(f[6]);p.m1.ties=count(f[7]);
                require(p.last>m.since&&p.last<=m.lastRegistered&&p.last%M==0&&p.result.n()>0&&p.result.n()==p.m1.n(),"Evidencia multiduracao");
                if(horizon(k)==0)require(p.result.wins==p.m1.wins&&p.result.losses==p.m1.losses&&p.result.ties==p.m1.ties,"Paridade M1");
                sums[horizon(k)]+=p.result.n();m.records.put(k,p);
            }
            for(int h=0;h<H;h++)require(sums[h]==m.resolved[h],"Soma multiduracao");
            require(raw.equals(m.encode(legacy,context)),"Canonico multiduracao");
            return m;
        }
    }
    static final class Signal{
        final int asset,rule,direction,regime;
        Signal(int a,int k,int d,int r){asset=a;rule=k;direction=d;regime=r==MarketContext.UNKNOWN?UNKNOWN:r;key(0,a,k,regime);require(d==1||d==-1,"Direcao multiduracao");}
    }
    static final class Trial{
        final long target,decision,persistedAt;
        final ArrayList<Signal> signals=new ArrayList<>();
        final int[][] codes=new int[H][A];
        final long[][] assessedAt=new long[H][A];
        Trial(ProspectiveScan.Round q){
            target=q.target;decision=q.decision;persistedAt=q.persistedAt;
            TreeMap<Integer,Signal> unique=new TreeMap<>();
            for(ProspectiveScan.Candidate c:q.candidates){
                MarketContext x=q.context==null?null:q.context.markets[c.asset];
                unique.put(c.asset*K+c.rule,new Signal(c.asset,c.rule,c.direction,x==null?MarketContext.UNKNOWN:x.id));
            }
            if(q.context!=null)for(ContextResearch.Signal c:q.context.signals){
                Signal s=new Signal(c.asset,c.rule,c.direction,c.regime),prior=unique.put(c.asset*K+c.rule,s);
                require(prior==null||(prior.direction==s.direction&&prior.regime==s.regime),"Sinal duplicado divergente");
            }
            signals.addAll(unique.values());
            for(int[] v:codes)Arrays.fill(v,NO_SIGNAL);
            for(Signal s:signals)for(int h=0;h<H;h++)codes[h][s.asset]=PENDING;
        }
    }
    static final class Bar{
        final CandleCsv.Candle candle;final boolean traded;final long observed;
        Bar(CandleCsv.Candle c,boolean t,long when){candle=c;traded=t;observed=when;}
    }
    final Memory memory;
    final long firstMinute;
    final long[] beforeIssued,beforeResolved,beforeMissing,beforeCensored;
    final List<TreeMap<Long,Bar>> archive=new ArrayList<>();
    final List<Trial> trials=new ArrayList<>();
    DurationResearch(Memory m,long start){
        memory=m;firstMinute=(start+M-1)/M*M;
        beforeIssued=m.issued.clone();beforeResolved=m.resolved.clone();beforeMissing=m.missing.clone();beforeCensored=m.censored.clone();
        for(int a=0;a<A;a++)archive.add(new TreeMap<>());
    }
    void register(ProspectiveScan.Round q){
        require(q.persistedAt>=q.decision&&q.persistedAt>0&&q.persistedAt+5000<q.target&&q.target>memory.lastRegistered&&q.target>=firstMinute,"Precompromisso multiduracao");
        Trial t=new Trial(q);require(!t.signals.isEmpty(),"Sinal multiduracao ausente");
        memory.lastRegistered=q.target;trials.add(t);for(int h=0;h<H;h++)memory.issued[h]+=t.signals.size();
    }
    static boolean evaluated(int code){return code>=-1&&code<=1;}
    void mark(Trial t,int h,int a,int code,long now){
        require(t.codes[h][a]==PENDING,"Liquidacao repetida multiduracao");
        t.codes[h][a]=code;t.assessedAt[h][a]=now;
        for(Signal s:t.signals)if(s.asset==a){
            if(code==CENSORED)memory.censored[h]++;
            else if(code==MISSING)memory.missing[h]++;
            else memory.record(h,s,t.target,code,t.codes[0][a]);
        }
    }
    void observe(ProspectiveScan.Batch b,long now){
        if(now<b.serverEnd-5000||now>b.serverEnd+10000)return;
        for(int a=0;a<A;a++){
            ProspectiveScan.Market m=b.markets[a];if(m==null)continue;
            for(int i=0;i<m.rows.size();i++){
                CandleCsv.Candle c=m.rows.get(i);long t=c.time.toEpochMilli();
                if(t>=firstMinute&&t+M<=b.end&&t+M<=b.serverStart&&t+M<=now&&!archive.get(a).containsKey(t))
                    archive.get(a).put(t,new Bar(c,m.traded[i],now));
            }
        }
        for(Trial t:trials)for(int h=0;h<H;h++){
            long expiry=t.target+MINUTES[h]*M;
            if(b.end<expiry||b.serverStart<expiry||now<expiry)continue;
            for(int a=0;a<A;a++)if(t.codes[h][a]==PENDING){
                Bar entry=archive.get(a).get(t.target),exit=archive.get(a).get(expiry-M);
                if(entry==null||exit==null||!entry.traded||!exit.traded||(h>0&&!evaluated(t.codes[0][a]))){mark(t,h,a,MISSING,now);continue;}
                int v=Integer.signum(exit.candle.c.compareTo(entry.candle.o));mark(t,h,a,v,now);
            }
        }
    }
    void cancel(ProspectiveScan.Round q,long now){
        for(Trial t:trials)if(t.target==q.target){for(int h=0;h<H;h++)for(int a=0;a<A;a++)if(t.codes[h][a]==PENDING)mark(t,h,a,CENSORED,now);return;}
        throw new IllegalArgumentException("Cancelamento multiduracao");
    }
    void stop(long now){for(Trial t:trials)for(int h=0;h<H;h++)for(int a=0;a<A;a++)if(t.codes[h][a]==PENDING)mark(t,h,a,CENSORED,now);}
}
