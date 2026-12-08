package br.dt.iqdemo;
import java.util.*;

// Bounded observations of recognized labels in the actual asset-list subtree.
// A visible label or enabled node does not establish market availability.
final class IqMarketInventory {
    static final String VERSION="iq-market-inventory-v1";
    static final long LIMIT_MS=90000L;
    static final int MAX_ASSETS=256,MAX_MODES=16,MAX_FRAME_LABELS=256;
    static final class Entry {
        final String label;
        long first,last;
        int frames,run,maxRun;
        Entry(String label,long now){this.label=label;first=last=now;}
        void seen(long now,boolean continued){
            last=now;frames++;run=continued?run+1:1;maxRun=Math.max(maxRun,run);
        }
    }
    final TreeMap<String,Entry> assets=new TreeMap<>(),modes=new TreeMap<>();
    final TreeMap<String,Integer> blocks=new TreeMap<>();
    private Set<String> priorAssets=Collections.emptySet(),priorModes=Collections.emptySet();
    long lastFrame=-1;
    int acceptedFrames,unknownAssetLabelFrames,dropped;
    boolean truncated;
    void block(String why){
        priorAssets=Collections.emptySet();priorModes=Collections.emptySet();lastFrame=-1;
        blocks.put(why,blocks.getOrDefault(why,0)+1);
    }
    private Set<String> add(Set<String> observed,TreeMap<String,Entry> entries,Set<String> prior,long now,int limit,String role){
        Set<String> current=new HashSet<>();
        for(String label:new TreeSet<>(observed)){
            if(label==null||label.isEmpty()||!label.equals(Vision.value(role,label)))continue;
            Entry e=entries.get(label);
            if(e==null){
                if(entries.size()>=limit){dropped++;truncated=true;continue;}
                e=new Entry(label,now);entries.put(label,e);
            }
            e.seen(now,prior.contains(label));current.add(label);
        }
        return current;
    }
    boolean observe(long now,boolean compatible,boolean menu,Set<String> observedAssets,Set<String> observedModes,boolean unknown){
        if(!compatible){block("CONTEXTO_NAO_VALIDADO");return false;}
        if(!menu){block("LISTA_FECHADA");return false;}
        if(now<0||now>LIMIT_MS||(lastFrame>=0&&now<=lastFrame)||observedAssets==null||observedModes==null||
            observedAssets.size()>MAX_FRAME_LABELS||observedModes.size()>MAX_MODES){
            block("QUADRO_INVALIDO");return false;
        }
        if(lastFrame>=0&&now-lastFrame>2500){priorAssets=Collections.emptySet();priorModes=Collections.emptySet();}
        priorAssets=add(observedAssets,assets,priorAssets,now,MAX_ASSETS,"ATIVO");
        priorModes=add(observedModes,modes,priorModes,now,MAX_MODES,"MODALIDADE");
        lastFrame=now;acceptedFrames++;if(unknown)unknownAssetLabelFrames++;
        return true;
    }
    int stableAssets(){int n=0;for(Entry e:assets.values())if(e.maxRun>=2)n++;return n;}
}
