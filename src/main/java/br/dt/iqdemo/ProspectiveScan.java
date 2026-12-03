package br.dt.iqdemo;
import java.util.*;

/** Prospective directional paper research, with persistent local evidence. No broker execution. */
final class ProspectiveScan {
    static final String VERSION="0.15-contextual-duration-shadow-v1";
    static final String[] SYMBOLS={"BTCUSDT","ETHUSDT","SOLUSDT","BNBUSDT","XRPUSDT","ADAUSDT"};
    static final long MINUTE=60000L, SAFETY_MS=10000L;
    static final int N=SYMBOLS.length,K=StrategyLab.COUNT,ROWS=600,WARMUP=360,MIN_EVIDENCE=30,MAX_ROUNDS=125;
    static final int INITIAL=ShortDemo.INITIAL,RISK=ShortDemo.RISK,LIMIT=ShortDemo.LIMIT,WIN=RISK*80/100,LOSS=-RISK,TIE=0;
    static final class Stats{
        int wins,losses,ties;
        int n(){return wins+losses+ties;}
        int decisive(){return wins+losses;}
        long net(){return (long)wins*WIN+(long)losses*LOSS+(long)ties*TIE;}
        void add(int v){if(v>0)wins++;else if(v<0)losses++;else ties++;}
        double score(){
            double n=decisive();if(n==0)return 0;
            double p=wins/n,z=1.96,z2=z*z;
            return (p+z2/(2*n)-z*Math.sqrt(p*(1-p)/n+z2/(4*n*n)))/(1+z2/n);
        }
        boolean eligible(){return decisive()>=MIN_EVIDENCE&&net()>0;}
    }
    static Stats combined(Stats historical,Stats observed){
        Stats x=new Stats();
        x.wins=historical.wins+observed.wins;x.losses=historical.losses+observed.losses;x.ties=historical.ties+observed.ties;
        return x;
    }
    static Stats[] stats(){Stats[] a=new Stats[K];for(int i=0;i<K;i++)a[i]=new Stats();return a;}
    static final class Market{
        final int asset;final long end;
        final List<CandleCsv.Candle> rows;
        final boolean[] traded;
        final int[] directions,variants;
        final MarketContext context;
        final Stats[] historical;
        final String digest;
        Market(int asset,long end,List<CandleCsv.Candle> input,boolean[] traded,boolean train,String digest){
            if(asset<0||asset>=N||end%MINUTE!=0||input==null||input.size()!=ROWS||traded==null||traded.length!=ROWS||digest==null||!digest.matches("[a-f0-9]{64}"))throw new IllegalArgumentException("Amostra invalida");
            this.asset=asset;this.end=end;this.rows=Collections.unmodifiableList(new ArrayList<>(input));this.traded=traded.clone();this.digest=digest;
            for(int i=0;i<ROWS;i++)if(rows.get(i).time.toEpochMilli()!=end-(ROWS-i)*MINUTE)throw new IllegalArgumentException("Grade temporal invalida");
            // The signal uses only the last completed candles. Its target opens one full minute
            // after end, allowing the decision to be recorded before that target opens.
            directions=traded[ROWS-1]?StrategyLab.expand(ShortDemo.signals(rows,ROWS)):new int[K];
            context=MarketContext.classify(rows,traded,ROWS);
            variants=context.id==MarketContext.UNKNOWN?new int[MarketContext.VARIANTS.length]:MarketContext.variants(rows,ROWS);
            historical=train?stats():null;
            if(train)for(int i=WARMUP;i<ROWS;i++){
                if(Thread.currentThread().isInterrupted())throw new IllegalStateException("Cancelado");
                if(!traded[i]||!traded[i-2])continue;
                int[] d=ShortDemo.signals(rows,i-1);
                int actual=rows.get(i).c.compareTo(rows.get(i).o);
                for(int k=0;k<StrategyLab.BASE;k++)if(d[k]!=0)historical[k].add(d[k]*actual);
            }
        }
        CandleCsv.Candle at(long time){
            long i=(time-(end-ROWS*MINUTE))/MINUTE;
            if(i<0||i>=ROWS||!traded[(int)i])return null;
            CandleCsv.Candle c=rows.get((int)i);return c.time.toEpochMilli()==time?c:null;
        }
    }
    static final class Batch{
        final long serverStart,serverEnd,end;
        final Market[] markets;
        final String[] status;
        Batch(long start,long finish,long end,Market[] m,String[] s){
            if(start<=0||finish<start||finish-start>45000||end!=(start-3000)/MINUTE*MINUTE||m.length!=N||s.length!=N)throw new IllegalArgumentException("Lote fora do tempo");
            this.serverStart=start;this.serverEnd=finish;this.end=end;markets=m.clone();status=s.clone();
            for(int i=0;i<N;i++)if(markets[i]!=null&&(markets[i].asset!=i||markets[i].end!=end))throw new IllegalArgumentException("Mercado fora do lote");
        }
    }
    static final class Candidate{
        final int asset,rule,direction,n,wins,losses,ties;
        final long net;
        final double score;final String basis;final boolean eligible;
        Integer outcome; // null is never evaluated or never resolved.
        Candidate(int a,int r,int d,Stats s,String basis,boolean permitted){
            asset=a;rule=r;direction=d;n=s.n();wins=s.wins;losses=s.losses;ties=s.ties;net=s.net();score=s.score();this.basis=basis;eligible=permitted&&s.eligible();
        }
    }
    static final class Round{
        final long target,decision,signalEnd,serverStart,serverEnd;
        final List<Candidate> candidates=new ArrayList<>();
        final String[] availability,digests=new String[N];
        final CandleCsv.Candle[] outcomes=new CandleCsv.Candle[N];
        Candidate picked;
        ContextResearch.Round context;
        String reason="SEM_SINAL",state="PENDENTE";
        long persistedAt,resolvedAt;
        int net,balance;
        Round(Batch b,long now,int balance){
            target=b.end+MINUTE;decision=now;signalEnd=b.end;serverStart=b.serverStart;serverEnd=b.serverEnd;
            availability=b.status.clone();this.balance=balance;
            for(int i=0;i<N;i++)if(b.markets[i]!=null)digests[i]=b.markets[i].digest;
        }
    }
    final LearningMemory memory;
    final ContextResearch challenger;
    final Stats[][] base,shadow=new Stats[N][];
    final long[] baselineEnd;
    final String[] baselineDigest;
    final Stats pickedStats=new Stats();
    final Stats[] pickedByAsset=new Stats[N],pickedByRule=stats();
    final List<Round> rounds=new ArrayList<>();
    int balance=INITIAL,peak=INITIAL,drawdown,unresolved;
    long lastTarget;
    Round pending;
    boolean uncertain;
    ProspectiveScan(){this(new LearningMemory());}
    ProspectiveScan(LearningMemory memory){this(memory,null);}
    ProspectiveScan(LearningMemory memory,ContextMemory context){this.memory=memory;challenger=context==null?null:new ContextResearch(memory,context);base=memory.baseline;baselineEnd=memory.baselineEnd;baselineDigest=memory.baselineDigest;lastTarget=memory.lastCommitted;for(int i=0;i<N;i++){shadow[i]=stats();pickedByAsset[i]=new Stats();}}
    boolean[] needsHistory(){boolean[] a=new boolean[N];for(int i=0;i<N;i++)a[i]=base[i]==null;return a;}
    boolean can(){return !uncertain&&balance>=RISK&&balance-RISK>=INITIAL-LIMIT&&balance-RISK>=peak-LIMIT;}
    Round plan(Batch b,long now,long deadline){
        if(pending!=null||uncertain||rounds.size()>=MAX_ROUNDS)return null;
        long target=b.end+MINUTE;
        if(now<b.serverEnd-5000||now>b.serverEnd+10000||target<=lastTarget||now+SAFETY_MS>=target||b.serverEnd+SAFETY_MS>=target||target+MINUTE+15000>deadline)return null;
        Round q=new Round(b,now,balance);
        for(int i=0;i<N;i++){
            Market m=b.markets[i];if(m==null||!m.traded[ROWS-1])continue;
            if(base[i]==null){
                if(m.historical==null)continue;
                base[i]=m.historical;baselineEnd[i]=m.end;baselineDigest[i]=m.digest;
            }
            for(int k=0;k<K;k++)if(m.directions[k]!=0){
                LearningMemory.History history=memory.histories[i][k];
                Stats observed=history.window();
                boolean lab=k>=StrategyLab.BASE;
                StrategyLab.Gate gate=lab?StrategyLab.gate(history):null;
                boolean online=observed.decisive()>=MIN_EVIDENCE;
                Stats evidence=lab?gate.validation:online?observed:combined(base[i][k],observed);
                String basis=lab?"LAB_"+gate.state:online?"MEMORIA_PROSPECTIVA_RECENTE":observed.n()>0?"HISTORICO_E_MEMORIA":"HISTORICO_CONGELADO";
                Candidate c=new Candidate(i,k,m.directions[k],evidence,basis,!lab||gate.eligible());
                q.candidates.add(c);
                if(c.eligible&&(q.picked==null||c.score>q.picked.score))q.picked=c;
            }
        }
        if(q.candidates.isEmpty())q.reason="SEM_SINAL_OU_DADOS";
        else if(q.picked==null)q.reason="SEM_MODELO_ELEGIVEL";
        else if(!can()){q.picked=null;q.reason="LIMITE_RISCO";}
        else q.reason="MELHOR_SCORE_HEURISTICO";
        if(challenger!=null)q.context=challenger.plan(b,q.candidates);
        lastTarget=target;rounds.add(q);
        if(q.candidates.isEmpty()&&(q.context==null||q.context.signals.isEmpty()))q.state="ABSTENCAO";
        else pending=q;
        return q;
    }
    boolean confirmPersisted(Round r,long now){
        if(r==null||r!=pending||r.persistedAt!=0||now<r.decision||now+5000>=r.target)return false;
        memory.commit(r.target);r.persistedAt=now;return true;
    }
    void invalidate(String why){
        if(pending!=null){pending.state=why;pending.persistedAt=0;pending=null;}
    }
    boolean settle(Batch b,long now){
        Round q=pending;
        if(q==null||q.persistedAt==0||b.end<q.target+MINUTE||now<q.target+MINUTE||b.serverStart<q.target+MINUTE||now<b.serverEnd-5000||now>b.serverEnd+10000)return false;
        memory.resolve(q.target);
        for(Candidate c:q.candidates){
            Market m=b.markets[c.asset];
            CandleCsv.Candle bar=m==null?null:m.at(q.target);
            if(bar==null)continue;
            q.outcomes[c.asset]=bar;
            c.outcome=Integer.signum(bar.c.compareTo(bar.o))*c.direction;
            shadow[c.asset][c.rule].add(c.outcome);
            memory.histories[c.asset][c.rule].add(q.target,c.outcome,c==q.picked);
        }
        q.resolvedAt=now;
        q.state="AVALIADO";
        if(q.picked!=null){
            Candidate c=q.picked;
            if(c.outcome==null){q.state="SELECAO_SEM_RESULTADO";unresolved++;uncertain=true;}
            else{
                q.net=c.outcome>0?WIN:c.outcome<0?LOSS:TIE;
                balance+=q.net;peak=Math.max(peak,balance);drawdown=Math.max(drawdown,peak-balance);
                pickedStats.add(c.outcome);pickedByAsset[c.asset].add(c.outcome);pickedByRule[c.rule].add(c.outcome);
            }
        }
        if(challenger!=null){challenger.settle(q,b);if(challenger.uncertain){uncertain=true;q.state="SELECAO_SEM_RESULTADO";}}
        q.balance=balance;pending=null;return true;
    }
    void stop(String why){
        if(pending!=null){if(challenger!=null)challenger.stop(pending);pending.state=why;if(pending.picked!=null&&pending.persistedAt!=0)unresolved++;pending=null;}
    }
}
