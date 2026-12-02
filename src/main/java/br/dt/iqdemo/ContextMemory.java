package br.dt.iqdemo;
import java.util.*;

/** New evidence only: legacy memory is untouched and bound to this checkpoint by checksum. */
final class ContextMemory {
    static final String PRE_ALEX_VERSION="context-memory-v1|"+MarketContext.VERSION+"|variants6|"+LearningMemory.VERSION;
    static final String VERSION="context-memory-v2|"+MarketContext.VERSION+"|variants6|"+AlexResearch.VERSION+"|"+LearningMemory.VERSION;
    static final int RULES=StrategyLab.COUNT+MarketContext.VARIANTS.length, REGIMES=MarketContext.COUNT, GLOBAL=REGIMES, STRIDE=REGIMES+1, WINDOW=60;
    static final int OLD_RULES=StrategyLab.COUNT+MarketContext.ORIGINAL_VARIANTS,OLD_MAX_KEYS=ProspectiveScan.N*OLD_RULES*STRIDE;
    static final int MAX_KEYS=ProspectiveScan.N*RULES*STRIDE, ALEX_START=OLD_RULES;
    final long since;
    final TreeMap<Integer,LearningMemory.History> records=new TreeMap<>();
    final ProspectiveScan.Stats primary=new ProspectiveScan.Stats(),control=new ProspectiveScan.Stats();
    long rounds,primaryAbstain,controlAbstain,primaryMissing,controlMissing;
    ContextMemory(long since){if(since<0||since%60000!=0)throw new IllegalArgumentException("Inicio contexto");this.since=since;}
    static int key(int a,int k,int regime){
        if(a<0||a>=ProspectiveScan.N||k<0||k>=RULES||regime<0||regime>GLOBAL||(regime==GLOBAL&&k<StrategyLab.COUNT))throw new IllegalArgumentException("Chave contexto");
        if(k<OLD_RULES)return (a*OLD_RULES+k)*STRIDE+regime;
        return OLD_MAX_KEYS+(a*(RULES-OLD_RULES)+k-OLD_RULES)*STRIDE+regime;
    }
    static int asset(int key){return key<OLD_MAX_KEYS?key/STRIDE/OLD_RULES:(key-OLD_MAX_KEYS)/STRIDE/(RULES-OLD_RULES);}
    static int rule(int key){return key<OLD_MAX_KEYS?key/STRIDE%OLD_RULES:OLD_RULES+(key-OLD_MAX_KEYS)/STRIDE%(RULES-OLD_RULES);}
    static int regime(int key){return key%STRIDE;}
    LearningMemory.History history(int a,int k,int regime){
        LearningMemory.History h=records.get(key(a,k,regime));return h==null?new LearningMemory.History():h;
    }
    void addKey(int key,long time,int outcome){
        if(time<=since)throw new IllegalArgumentException("Contexto anterior ao inicio");
        LearningMemory.History h=records.get(key);
        if(h==null){h=new LearningMemory.History();records.put(key,h);}
        h.add(time,outcome,false);
        int max=regime(key)==GLOBAL?LearningMemory.RECENT:WINDOW;
        while(h.recent.size()>max)h.recent.removeFirst();
    }
    void add(int a,int k,int regime,long time,int outcome){
        addKey(key(a,k,regime),time,outcome);
        if(k>=StrategyLab.COUNT)addKey(key(a,k,GLOBAL),time,outcome);
    }
    long observations(){long n=0;for(Map.Entry<Integer,LearningMemory.History> e:records.entrySet())if(regime(e.getKey())!=GLOBAL)n+=e.getValue().total.n();return n;}
    long variantObservations(){long n=0;for(Map.Entry<Integer,LearningMemory.History> e:records.entrySet())if(regime(e.getKey())==GLOBAL)n+=e.getValue().total.n();return n;}
    long alexObservations(){long n=0;for(Map.Entry<Integer,LearningMemory.History> e:records.entrySet())if(rule(e.getKey())>=ALEX_START&&regime(e.getKey())==GLOBAL)n+=e.getValue().total.n();return n;}
    void record(boolean p,Integer pResult,boolean c,Integer cResult){
        rounds++;
        if(!p)primaryAbstain++;else if(pResult==null)primaryMissing++;else primary.add(pResult);
        if(!c)controlAbstain++;else if(cResult==null)controlMissing++;else control.add(cResult);
    }
    String encode(String legacy){
        StringBuilder b=new StringBuilder(VERSION).append('\n').append(RecentM1.sha(legacy)).append('\n')
            .append(since).append('|').append(rounds).append('|').append(primaryAbstain).append('|').append(controlAbstain).append('|').append(primaryMissing).append('|').append(controlMissing).append('|')
            .append(LearningMemory.counts(primary)).append('|').append(LearningMemory.counts(control)).append('\n');
        for(Map.Entry<Integer,LearningMemory.History> e:records.entrySet()){
            LearningMemory.History h=e.getValue();
            b.append(e.getKey()).append('|').append(h.last).append('|').append(LearningMemory.counts(h.total)).append('|').append(LearningMemory.counts(h.first)).append('|');
            for(LearningMemory.Observation o:h.recent)b.append(o.time/60000).append(':').append(o.value).append(',');
            b.append('\n');
        }
        String raw=b.toString();return RecentM1.sha(raw)+"\n"+raw;
    }
    static ContextMemory decode(String encoded,String legacy,LearningMemory m){
        if(encoded==null||encoded.length()<66||encoded.length()>4000000||encoded.charAt(64)!='\n')throw new IllegalArgumentException("Memoria contextual ausente");
        String raw=encoded.substring(65);
        if(!RecentM1.sha(raw).equals(encoded.substring(0,64)))throw new IllegalArgumentException("Integridade contexto");
        String[] lines=raw.split("\n",-1);
        boolean preAlex=PRE_ALEX_VERSION.equals(lines[0]);
        if(lines.length<4||lines.length>(preAlex?OLD_MAX_KEYS:MAX_KEYS)+4||(!preAlex&&!VERSION.equals(lines[0]))||!RecentM1.sha(legacy).equals(lines[1])||!lines[lines.length-1].isEmpty())throw new IllegalArgumentException("Checkpoint contextual incompatível");
        String[] f=lines[2].split("\\|",-1);if(f.length!=8)throw new IllegalArgumentException("Cabecalho contexto");
        ContextMemory x=new ContextMemory(Long.parseLong(f[0]));if(x.since>m.lastResolved)throw new IllegalArgumentException("Inicio futuro");
        x.rounds=Long.parseLong(f[1]);x.primaryAbstain=Long.parseLong(f[2]);x.controlAbstain=Long.parseLong(f[3]);x.primaryMissing=Long.parseLong(f[4]);x.controlMissing=Long.parseLong(f[5]);
        LearningMemory.readCounts(f[6],x.primary);LearningMemory.readCounts(f[7],x.control);
        if(x.rounds<0||x.rounds>LearningMemory.MAX_COUNT||x.primaryAbstain<0||x.controlAbstain<0||x.primaryMissing<0||x.controlMissing<0||x.primaryAbstain>x.rounds||x.controlAbstain>x.rounds||x.primaryMissing>x.rounds||x.controlMissing>x.rounds||x.primaryAbstain+x.primaryMissing+x.primary.n()!=x.rounds||x.controlAbstain+x.controlMissing+x.control.n()!=x.rounds)throw new IllegalArgumentException("Carteiras contexto");
        int previousKey=-1;
        for(int i=3;i<lines.length-1;i++){
            f=lines[i].split("\\|",-1);if(f.length!=5)throw new IllegalArgumentException("Registro contexto");
            int k=Integer.parseInt(f[0]);if(k<=previousKey||k>=(preAlex?OLD_MAX_KEYS:MAX_KEYS)||key(asset(k),rule(k),regime(k))!=k)throw new IllegalArgumentException("Chave");
            previousKey=k;LearningMemory.History h=new LearningMemory.History();h.last=Long.parseLong(f[1]);LearningMemory.readCounts(f[2],h.total);LearningMemory.readCounts(f[3],h.first);
            if(h.last<=x.since||h.last>m.lastResolved||h.total.n()==0||!LearningMemory.subset(h.first,h.total)||h.first.decisive()!=Math.min(h.total.decisive(),StrategyLab.TRAIN)||!f[4].endsWith(","))throw new IllegalArgumentException("Contagens contexto");
            String[] obs=f[4].substring(0,f[4].length()-1).split(",",-1);int max=regime(k)==GLOBAL?LearningMemory.RECENT:WINDOW;
            if(obs.length!=Math.min(max,h.total.n()))throw new IllegalArgumentException("Janela contexto");
            long prev=x.since;ProspectiveScan.Stats counts=new ProspectiveScan.Stats();
            for(String o:obs){
                String[] q=o.split(":",-1);if(q.length!=2)throw new IllegalArgumentException("Observacao contexto");
                long time=Math.multiplyExact(Long.parseLong(q[0]),60000L);int value=Integer.parseInt(q[1]);
                if(time<=prev||time>h.last||value< -1||value>1)throw new IllegalArgumentException("Tempo contexto");
                h.recent.addLast(new LearningMemory.Observation(time,value));counts.add(value);prev=time;
            }
            if(prev!=h.last||!LearningMemory.subset(counts,h.total))throw new IllegalArgumentException("Janela inconsistente");
            x.records.put(k,h);
        }
        for(int a=0;a<ProspectiveScan.N;a++)for(int k=0;k<RULES;k++){
            ProspectiveScan.Stats sum=new ProspectiveScan.Stats();
            for(int r=0;r<REGIMES;r++)sum=ProspectiveScan.combined(sum,x.history(a,k,r).total);
            if(k<StrategyLab.COUNT){if(!LearningMemory.subset(sum,m.histories[a][k].total))throw new IllegalArgumentException("Contexto legado divergente");}
            else if(!LearningMemory.counts(sum).equals(LearningMemory.counts(x.history(a,k,GLOBAL).total)))throw new IllegalArgumentException("Variantes divergentes");
        }
        return x;
    }
}
