package br.dt.iqdemo;
import java.util.*;

/** Local prospective evidence only. Bounded recent observations including ties, cumulative counts and fixed cohorts. */
final class LearningMemory {
    static final String VERSION="memory-v1|"+StrategyLab.VERSION+"|refund80|"+ShortDemo.VERSION;
    static final int RECENT=160, MAX_COUNT=100000000, N=ProspectiveScan.N, K=StrategyLab.COUNT;
    static final class Observation{
        final long time;final int value;
        Observation(long time,int value){this.time=time;this.value=value;}
    }
    static final class History{
        final ProspectiveScan.Stats total=new ProspectiveScan.Stats(),selected=new ProspectiveScan.Stats(),first=new ProspectiveScan.Stats();
        final ArrayDeque<Observation> recent=new ArrayDeque<>();
        long last;
        void add(long time,int value,boolean chosen){
            if(time<=last||time%60000!=0||value< -1||value>1||total.n()>=MAX_COUNT)throw new IllegalArgumentException("Evidencia repetida ou invalida");
            total.add(value);if(chosen)selected.add(value);
            if(first.decisive()<StrategyLab.TRAIN)first.add(value);
            recent.addLast(new Observation(time,value));if(recent.size()>RECENT)recent.removeFirst();
            last=time;
        }
        ProspectiveScan.Stats screen(){return ProspectiveScan.combined(first,new ProspectiveScan.Stats());}
        ProspectiveScan.Stats window(){ProspectiveScan.Stats x=new ProspectiveScan.Stats();for(Observation o:recent)x.add(o.value);return x;}
        ProspectiveScan.Stats validation(){
            // The initial cohort never enters the validation window. Use the latest 50 decisive
            // observations from the later cohort; ties do not count toward the threshold.
            ProspectiveScan.Stats x=new ProspectiveScan.Stats();
            int later=total.decisive()-first.decisive();int remaining=Math.min(StrategyLab.VALID,later);
            Iterator<Observation> it=recent.descendingIterator();
            while(it.hasNext()&&x.decisive()<remaining){Observation o=it.next();if(o.value!=0)x.add(o.value);}
            return x;
        }
    }
    final History[][] histories=new History[N][K];
    final ProspectiveScan.Stats[][] baseline=new ProspectiveScan.Stats[N][];
    final long[] baselineEnd=new long[N];
    final String[] baselineDigest=new String[N];
    long lastCommitted,lastResolved;
    int sessions;
    String origin="NOVA_MEMORIA";
    LearningMemory(){for(int i=0;i<N;i++)for(int k=0;k<K;k++)histories[i][k]=new History();}
    void commit(long time){
        if(time<=lastCommitted||time%60000!=0)throw new IllegalArgumentException("Alvo repetido");
        lastCommitted=time;
    }
    void resolve(long time){
        if(time!=lastCommitted||time<=lastResolved)throw new IllegalArgumentException("Alvo ja resolvido");
        lastResolved=time;
    }
    long observations(){long n=0;for(History[] row:histories)for(History h:row)n+=h.total.n();return n;}
    long selected(){long n=0;for(History[] row:histories)for(History h:row)n+=h.selected.n();return n;}
    static String counts(ProspectiveScan.Stats s){return s.wins+","+s.losses+","+s.ties;}
    static void readCounts(String x,ProspectiveScan.Stats s){
        String[] a=x.split(",",-1);if(a.length!=3)throw new IllegalArgumentException("Contagens");
        s.wins=Integer.parseInt(a[0]);s.losses=Integer.parseInt(a[1]);s.ties=Integer.parseInt(a[2]);
        if(s.wins<0||s.losses<0||s.ties<0||(long)s.wins+s.losses+s.ties>MAX_COUNT)throw new IllegalArgumentException("Contagens");
    }
    static boolean subset(ProspectiveScan.Stats a,ProspectiveScan.Stats b){return a.wins<=b.wins&&a.losses<=b.losses&&a.ties<=b.ties;}
    String encode(){
        StringBuilder b=new StringBuilder(VERSION).append('\n').append(lastCommitted).append(',').append(lastResolved).append(',').append(sessions).append(',').append(origin).append('\n');
        for(int i=0;i<N;i++){
            b.append(baselineEnd[i]).append('|').append(baselineDigest[i]==null?"":baselineDigest[i]);
            if(baseline[i]!=null)for(int k=0;k<StrategyLab.BASE;k++)b.append('|').append(counts(baseline[i][k]));
            b.append('\n');
            for(int k=0;k<K;k++){
                History h=histories[i][k];b.append(h.last).append('|').append(counts(h.total)).append('|').append(counts(h.selected)).append('|').append(counts(h.first)).append('|');
                for(Observation o:h.recent)b.append(o.time/60000).append(':').append(o.value).append(',');
                b.append('\n');
            }
        }
        String raw=b.toString();return RecentM1.sha(raw)+"\n"+raw;
    }
    static LearningMemory decode(String encoded){
        if(encoded==null||encoded.length()>2000000||encoded.length()<66)throw new IllegalArgumentException("Memoria ausente ou acima do limite");
        String raw=encoded.substring(65);
        if(encoded.charAt(64)!='\n'||!RecentM1.sha(raw).equals(encoded.substring(0,64)))throw new IllegalArgumentException("Integridade da memoria");
        String[] lines=raw.split("\n",-1);
        if(lines.length!=2+N*(K+1)+1||!VERSION.equals(lines[0])||!lines[lines.length-1].isEmpty())throw new IllegalArgumentException("Versao da memoria");
        LearningMemory m=new LearningMemory();String[] header=lines[1].split(",",-1);
        if(header.length!=4)throw new IllegalArgumentException("Cabecalho");
        m.lastCommitted=Long.parseLong(header[0]);m.lastResolved=Long.parseLong(header[1]);m.sessions=Integer.parseInt(header[2]);m.origin=header[3];
        if(m.lastResolved<0||m.lastCommitted<m.lastResolved||m.lastCommitted%60000!=0||m.lastResolved%60000!=0||m.sessions<0||!(m.origin.equals("NOVA_MEMORIA")||m.origin.equals("MIGRACAO_LOCAL_0.11.1")))throw new IllegalArgumentException("Relogio memoria");
        int line=2;
        for(int i=0;i<N;i++){
            String[] base=lines[line++].split("\\|",-1);
            if(base.length<2)throw new IllegalArgumentException("Base");
            m.baselineEnd[i]=Long.parseLong(base[0]);
            if(m.baselineEnd[i]==0){if(base.length!=2||!base[1].isEmpty())throw new IllegalArgumentException("Base vazia");}
            else{
                if(m.baselineEnd[i]<0||m.baselineEnd[i]%60000!=0||base.length!=2+StrategyLab.BASE||!base[1].matches("[a-f0-9]{64}"))throw new IllegalArgumentException("Base historica");
                m.baselineDigest[i]=base[1];m.baseline[i]=ProspectiveScan.stats();
                for(int k=0;k<StrategyLab.BASE;k++){readCounts(base[k+2],m.baseline[i][k]);if(m.baseline[i][k].n()>ProspectiveScan.ROWS-ProspectiveScan.WARMUP)throw new IllegalArgumentException("Base grande");}
            }
            for(int k=0;k<K;k++){
                History h=m.histories[i][k];String[] f=lines[line++].split("\\|",-1);if(f.length!=5)throw new IllegalArgumentException("Regra");
                h.last=Long.parseLong(f[0]);readCounts(f[1],h.total);readCounts(f[2],h.selected);readCounts(f[3],h.first);
                if(!subset(h.first,h.total)||!subset(h.selected,h.total)||h.first.decisive()!=Math.min(h.total.decisive(),StrategyLab.TRAIN)||h.last>m.lastResolved)throw new IllegalArgumentException("Coortes");
                long prev=0;ProspectiveScan.Stats recentStats=new ProspectiveScan.Stats();
                if(!f[4].isEmpty()){
                    if(!f[4].endsWith(","))throw new IllegalArgumentException("Janela");
                    String[] obs=f[4].substring(0,f[4].length()-1).split(",",-1);
                    if(obs.length>RECENT)throw new IllegalArgumentException("Janela grande");
                    for(String o:obs){
                        String[] q=o.split(":",-1);if(q.length!=2)throw new IllegalArgumentException("Observacao");
                        long time=Math.multiplyExact(Long.parseLong(q[0]),60000L);int v=Integer.parseInt(q[1]);
                        if(time<=prev||time>h.last||v< -1||v>1||(m.baselineEnd[i]>0&&time<m.baselineEnd[i]))throw new IllegalArgumentException("Observacao invalida");
                        h.recent.addLast(new Observation(time,v));recentStats.add(v);prev=time;
                    }
                }
                if(prev!=h.last||h.recent.size()!=Math.min(h.total.n(),RECENT)||!subset(recentStats,h.total))throw new IllegalArgumentException("Janela inconsistente");
            }
        }
        return m;
    }
}
