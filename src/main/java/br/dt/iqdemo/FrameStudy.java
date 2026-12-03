package br.dt.iqdemo;
import java.util.*;

/** Separate native-chart shadow study. Closed chart candles, exact M1 endpoints. */
final class FrameStudy {
    static final String VERSION="native-frame-shadow-v1|5,15,30|matched-expiry|gap1m|56-rules";
    static final int[] FRAMES={5,15,30};
    static final int F=FRAMES.length,A=ProspectiveScan.N,K=56,R=7,UNKNOWN=6,N=600;
    static final long M=60000L;
    static final int PENDING=3,MISSING=2,CENSORED=4,NO_SIGNAL=5;
    static void require(boolean b,String s){if(!b)throw new IllegalArgumentException(s);}
    static int key(int f,int a,int k,int r){require(f>=0&&f<F&&a>=0&&a<A&&k>=0&&k<K&&r>=0&&r<R,"Chave temporal");return ((f*A+a)*K+k)*R+r;}
    static int frame(int key){return key/R/K/A;}
    static int asset(int key){return key/R/K%A;}
    static int rule(int key){return key/R%K;}
    static int regime(int key){return key%R;}
    static final class Sample{
        final int frame,asset;final long end;final String digest;
        final int[] signals;final int regime;
        Sample(int f,int a,long end,List<CandleCsv.Candle> rows,boolean[] traded,String digest){
            require(f>=0&&f<F&&a>=0&&a<A&&rows.size()==N&&traded.length==N&&end>0&&end%(FRAMES[f]*M)==0&&digest.matches("[a-f0-9]{64}"),"Amostra temporal");
            this.frame=f;asset=a;this.end=end;this.digest=digest;
            long interval=FRAMES[f]*M;
            for(int i=0;i<N;i++)require(rows.get(i).time.toEpochMilli()==end-(N-i)*interval,"Grade temporal");
            MarketContext ctx=MarketContext.classify(rows,traded,N);regime=ctx.id==MarketContext.UNKNOWN?UNKNOWN:ctx.id;
            signals=new int[K];
            if(traded[N-1]){
                int[] base=StrategyLab.expand(ShortDemo.signals(rows,N));
                System.arraycopy(base,0,signals,0,base.length);
                if(regime!=UNKNOWN){int[] variants=MarketContext.variants(rows,N);System.arraycopy(variants,0,signals,base.length,variants.length);}
            }
        }
    }
    static final class Entry{
        final ProspectiveScan.Stats stats=new ProspectiveScan.Stats();long last;
    }
    static final class Memory {
        final long[] lastEnd=new long[F],issued=new long[F],resolved=new long[F],missing=new long[F],censored=new long[F];
        final TreeMap<Integer,Entry> records=new TreeMap<>();
        long pending(int f){return issued[f]-resolved[f]-missing[f]-censored[f];}
        void abandon(){for(int f=0;f<F;f++)censored[f]+=pending(f);}
        void record(int f,int a,int k,int r,long target,int result){
            int id=key(f,a,k,r);Entry e=records.get(id);if(e==null){e=new Entry();records.put(id,e);}
            require(target>e.last&&target%M==0&&Math.abs(result)<=1,"Resultado temporal repetido");
            e.last=target;e.stats.add(result);resolved[f]++;
        }
        String encode(){
            StringBuilder b=new StringBuilder(VERSION).append('\n');
            for(int f=0;f<F;f++)b.append(lastEnd[f]).append(',').append(issued[f]).append(',').append(resolved[f]).append(',').append(missing[f]).append(',').append(censored[f]).append('\n');
            for(Map.Entry<Integer,Entry> x:records.entrySet()){Entry e=x.getValue();b.append(x.getKey()).append(',').append(e.last).append(',').append(e.stats.wins).append(',').append(e.stats.losses).append(',').append(e.stats.ties).append('\n');}
            String s=b.toString();return RecentM1.sha(s)+"\n"+s;
        }
        static long positive(String s){long n=Long.parseLong(s);require(n>=0,"Contador temporal");return n;}
        static int count(String s){long n=positive(s);require(n<=Integer.MAX_VALUE/3,"Contador temporal");return (int)n;}
        static Memory decode(String raw){
            require(CheckpointStorage.signed(raw),"Integridade temporal");
            String[] l=raw.substring(65).split("\n",-1);
            require(l.length>=F+2&&l.length<=F+2+F*A*K*R&&VERSION.equals(l[0])&&l[l.length-1].isEmpty(),"Schema temporal");
            Memory m=new Memory();long[] totals=new long[F];
            for(int f=0;f<F;f++){
                String[] x=l[1+f].split(",",-1);require(x.length==5,"Cabecalho temporal");
                m.lastEnd[f]=positive(x[0]);m.issued[f]=positive(x[1]);m.resolved[f]=positive(x[2]);m.missing[f]=positive(x[3]);m.censored[f]=positive(x[4]);
                require(m.lastEnd[f]%(FRAMES[f]*M)==0&&m.issued[f]<=Integer.MAX_VALUE&&m.resolved[f]<=m.issued[f]&&m.missing[f]<=m.issued[f]-m.resolved[f]&&m.censored[f]<=m.issued[f]-m.resolved[f]-m.missing[f]&&(m.lastEnd[f]>0||m.issued[f]==0),"Balanco temporal");
            }
            int previous=-1;
            for(int i=1+F;i<l.length-1;i++){
                String[] x=l[i].split(",",-1);require(x.length==5,"Registro temporal");int k=count(x[0]);require(k>previous&&k<F*A*K*R,"Indice temporal");previous=k;int f=frame(k);
                Entry e=new Entry();e.last=positive(x[1]);e.stats.wins=count(x[2]);e.stats.losses=count(x[3]);e.stats.ties=count(x[4]);
                require(e.last>M&&e.last<=m.lastEnd[f]+M&&(e.last-M)%(FRAMES[f]*M)==0&&e.stats.n()>0,"Evidencia temporal");
                totals[f]+=e.stats.n();m.records.put(k,e);
            }
            for(int f=0;f<F;f++)require(totals[f]==m.resolved[f],"Soma temporal");
            require(m.encode().equals(raw),"Canonico temporal");return m;
        }
    }
    static final class Trial {
        final int frame;final long end,target,expiry,decision;
        long persistedAt;
        final Sample[] samples;
        final int[] code=new int[A],signalCount=new int[A];
        final long[] assessed=new long[A];
        final CandleCsv.Candle[] entries=new CandleCsv.Candle[A],exits=new CandleCsv.Candle[A];
        Trial(int f,long end,long decision,Sample[] s){
            frame=f;this.end=end;target=end+M;expiry=target+FRAMES[f]*M;this.decision=decision;samples=s.clone();
            Arrays.fill(code,NO_SIGNAL);
            for(int a=0;a<A;a++)if(s[a]!=null){for(int v:s[a].signals)if(v!=0)signalCount[a]++;if(signalCount[a]>0)code[a]=PENDING;}
        }
        int n(){int n=0;for(int v:signalCount)n+=v;return n;}
    }
    final Memory memory;final List<Trial> trials=new ArrayList<>();
    final long[] beforeIssued,beforeResolved,beforeMissing,beforeCensored;
    FrameStudy(Memory m){require(ContextMemory.RULES==K&&MarketContext.COUNT==UNKNOWN,"Versao temporal");memory=m;beforeIssued=m.issued.clone();beforeResolved=m.resolved.clone();beforeMissing=m.missing.clone();beforeCensored=m.censored.clone();}
    Trial plan(int f,long end,long now,long deadline,Sample[] samples){
        require(f>=0&&f<F&&samples.length==A,"Plano temporal");
        if(end<=memory.lastEnd[f]||end%(FRAMES[f]*M)!=0||now<end||now+10000>=end+M||end+M+FRAMES[f]*M+15000>deadline)return null;
        for(int a=0;a<A;a++)if(samples[a]!=null)require(samples[a].frame==f&&samples[a].asset==a&&samples[a].end==end,"Sinal fora do quadro");
        Trial t=new Trial(f,end,now,samples);memory.lastEnd[f]=end;memory.issued[f]+=t.n();trials.add(t);return t;
    }
    void mark(Trial t,int a,int code,long now){
        require(t.code[a]==PENDING,"Resultado temporal repetido");t.code[a]=code;t.assessed[a]=now;
        if(code==MISSING)memory.missing[t.frame]+=t.signalCount[a];
        else if(code==CENSORED)memory.censored[t.frame]+=t.signalCount[a];
        else for(int k=0;k<K;k++){int d=t.samples[a].signals[k];if(d!=0)memory.record(t.frame,a,k,t.samples[a].regime,t.target,code*d);}
    }
    boolean confirm(Trial t,long now){
        require(trials.contains(t)&&t.persistedAt==0,"Confirmacao temporal");
        if(now<t.decision||now+5000>=t.target){cancel(t,now);return false;}
        t.persistedAt=now;return true;
    }
    void cancel(Trial t,long now){for(int a=0;a<A;a++)if(t.code[a]==PENDING)mark(t,a,CENSORED,now);}
    void stop(long now){for(Trial t:trials)cancel(t,now);}
    void settle(ProspectiveScan.Batch b,long now){
        if(now<b.serverEnd-5000||now>b.serverEnd+10000)return;
        for(Trial t:trials){
            if(t.persistedAt==0||b.end<t.expiry||b.serverStart<t.expiry||now<t.expiry)continue;
            for(int a=0;a<A;a++)if(t.code[a]==PENDING){
                ProspectiveScan.Market m=b.markets[a];
                t.entries[a]=m==null?null:m.at(t.target);t.exits[a]=m==null?null:m.at(t.expiry-M);
                if(t.entries[a]==null||t.exits[a]==null){mark(t,a,MISSING,now);continue;}
                mark(t,a,Integer.signum(t.exits[a].c.compareTo(t.entries[a].o)),now);
            }
        }
    }
}
