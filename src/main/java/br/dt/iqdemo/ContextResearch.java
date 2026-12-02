package br.dt.iqdemo;
import java.util.*;

/** Conservative challenger vs the exact legacy selector. No historical profit can authorize the challenger. */
final class ContextResearch {
    static final String VERSION="context-challenger-v2-alex-shadow";
    static final int GLOBAL_MIN=30,CONTEXT_MIN=20,RECENT_MIN=10;
    static final double BREAK_EVEN=5.0/9.0;
    final LearningMemory legacy;
    final ContextMemory memory;
    final ProspectiveScan.Stats stats=new ProspectiveScan.Stats();
    int balance=ProspectiveScan.INITIAL,peak=balance,drawdown,unresolved,abstain;
    boolean uncertain;
    ContextResearch(LearningMemory legacy,ContextMemory memory){this.legacy=legacy;this.memory=memory;}
    static String name(int k){return k<StrategyLab.COUNT?StrategyLab.NAMES[k]:MarketContext.VARIANTS[k-StrategyLab.COUNT];}
    static String definition(int k){return k<StrategyLab.COUNT?StrategyLab.definition(k):MarketContext.DEFINITIONS[k-StrategyLab.COUNT];}
    static ProspectiveScan.Stats recentDecisive(LearningMemory.History h,int n){
        ProspectiveScan.Stats s=new ProspectiveScan.Stats();Iterator<LearningMemory.Observation> it=h.recent.descendingIterator();
        while(it.hasNext()&&s.decisive()<n){int v=it.next().value;if(v!=0)s.add(v);}return s;
    }
    static final class Signal{
        final int asset,rule,direction,regime;
        final ProspectiveScan.Stats global,local,last10;
        final String gate;
        final double score;
        Integer outcome;
        Signal(int a,int k,int d,int r,LearningMemory.History g,LearningMemory.History l,boolean experimental){
            asset=a;rule=k;direction=d;regime=r;global=g.window();local=l.window();last10=recentDecisive(g,RECENT_MIN);
            score=Math.min(global.score(),local.score());
            gate=k>=ContextMemory.ALEX_START?"ALEX_SOMBRA":experimental&&!StrategyLab.gate(g).eligible()?"LAB_"+StrategyLab.gate(g).state:
                global.decisive()<GLOBAL_MIN?"COLETA_GLOBAL":
                last10.decisive()<RECENT_MIN||last10.net()<=0?"VETO_RECENTE":
                global.net()<=0||global.score()<=BREAK_EVEN?"SEM_VANTAGEM_GLOBAL":
                local.decisive()<CONTEXT_MIN?"COLETA_CONTEXTO":
                local.net()<=0||local.score()<=BREAK_EVEN?"SEM_VANTAGEM_CONTEXTO":"ELEGIVEL";
        }
        boolean eligible(){return gate.equals("ELEGIVEL");}
    }
    static final class Round{
        final MarketContext[] markets=new MarketContext[ProspectiveScan.N];
        final List<Signal> signals=new ArrayList<>();
        Signal picked;
        String reason="SEM_CONTEXTO_OU_SINAL";
        int balance,net;
        Round(int b){balance=b;}
    }
    boolean can(){return !uncertain&&balance>=ProspectiveScan.RISK&&balance-ProspectiveScan.RISK>=ProspectiveScan.INITIAL-ProspectiveScan.LIMIT&&balance-ProspectiveScan.RISK>=peak-ProspectiveScan.LIMIT;}
    void offer(Round r,int a,int k,int d,int regime){
        if(d==0||regime==MarketContext.UNKNOWN)return;
        LearningMemory.History g=k<StrategyLab.COUNT?legacy.histories[a][k]:memory.history(a,k,ContextMemory.GLOBAL);
        Signal signal=new Signal(a,k,d,regime,g,memory.history(a,k,regime),k>=StrategyLab.BASE);
        r.signals.add(signal);
        if(signal.eligible()&&(r.picked==null||signal.score>r.picked.score))r.picked=signal;
    }
    Round plan(ProspectiveScan.Batch b,List<ProspectiveScan.Candidate> candidates){
        Round r=new Round(balance);
        for(int i=0;i<ProspectiveScan.N;i++)if(b.markets[i]!=null)r.markets[i]=b.markets[i].context;
        for(ProspectiveScan.Candidate c:candidates)offer(r,c.asset,c.rule,c.direction,r.markets[c.asset].id);
        for(int a=0;a<ProspectiveScan.N;a++){
            ProspectiveScan.Market m=b.markets[a];if(m==null||m.context.id==MarketContext.UNKNOWN)continue;
            for(int v=0;v<m.variants.length;v++)offer(r,a,StrategyLab.COUNT+v,m.variants[v],m.context.id);
        }
        if(!r.signals.isEmpty())r.reason=r.picked==null?"SEM_EVIDENCIA_SUFICIENTE":!can()?"LIMITE_RISCO":"MELHOR_EVIDENCIA_CONTEXTUAL";
        if(!can())r.picked=null;
        return r;
    }
    void settle(ProspectiveScan.Round q,ProspectiveScan.Batch b){
        Round r=q.context;if(r==null)throw new IllegalStateException("Rodada contextual ausente");
        for(Signal c:r.signals){
            ProspectiveScan.Market m=b.markets[c.asset];CandleCsv.Candle bar=m==null?null:m.at(q.target);
            if(bar==null)continue;
            q.outcomes[c.asset]=bar;
            c.outcome=Integer.signum(bar.c.compareTo(bar.o))*c.direction;
            memory.add(c.asset,c.rule,c.regime,q.target,c.outcome);
        }
        if(r.picked==null)abstain++;
        else if(r.picked.outcome==null){unresolved++;uncertain=true;}
        else{
            int v=r.picked.outcome;stats.add(v);r.net=v>0?ProspectiveScan.WIN:v<0?ProspectiveScan.LOSS:ProspectiveScan.TIE;
            balance+=r.net;peak=Math.max(peak,balance);drawdown=Math.max(drawdown,peak-balance);
        }
        r.balance=balance;
        memory.record(r.picked!=null,r.picked==null?null:r.picked.outcome,q.picked!=null,q.picked==null?null:q.picked.outcome);
    }
    void stop(ProspectiveScan.Round q){if(q!=null&&q.persistedAt!=0&&q.context!=null&&q.context.picked!=null)unresolved++;}
}
