package br.dt.iqdemo;
import java.util.*;

// Bounded observations of recognized labels in the actual asset-list subtree.
// A visible label or enabled node does not establish market availability.
final class IqMarketInventory {
    static final String VERSION="iq-market-inventory-v2";
    static final String PREFIX="com.iqoption:id/";
    static final int NONE=0,ORDINARY_ROW=1,CLOSED_ROW=2;
    // IDs seen in the installed app report; never treat them as actions.
    static int nameField(String id,boolean inList,boolean textLeaf){
        if(!inList||!textLeaf)return NONE;
        if((PREFIX+"optionItemName").equals(id))return ORDINARY_ROW;
        if((PREFIX+"optionClosedItemName").equals(id))return CLOSED_ROW;
        return NONE;
    }
    static String selectedCategory(String id,boolean inCategories,boolean selected){
        if(!inCategories||!selected)return "";
        if((PREFIX+"asset_selector_blitz_category").equals(id))return "blitz";
        if((PREFIX+"asset_selector_digital_category").equals(id))return "digital";
        return "";
    }
    static final long LIMIT_MS=90000L;
    static final int MAX_ASSETS=256,MAX_MODES=16,MAX_FRAME_LABELS=256;
    static final class Entry {
        final String label;
        long first,last;
        int frames,run,maxRun,ordinaryRowFrames,closedRowFrames;
        Entry(String label,long now){this.label=label;first=last=now;}
        void seen(long now,boolean continued){
            last=now;frames++;run=continued?run+1:1;maxRun=Math.max(maxRun,run);
        }
    }
    final TreeMap<String,Entry> assets=new TreeMap<>(),modes=new TreeMap<>();
    final TreeMap<String,Integer> categories=new TreeMap<>();
    int framesOrdinary,framesClosed,ambiguousCategoryFrames;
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
        return observe(now,compatible,menu,observedAssets,observedModes,unknown,
            Collections.emptySet(),Collections.emptySet(),Collections.emptySet());
    }
    boolean observe(long now,boolean compatible,boolean menu,Set<String> observedAssets,Set<String> observedModes,boolean unknown,
                    Set<String> ordinaryRows,Set<String> closedRows,Set<String> selectedCategories){
        if(!compatible){block("CONTEXTO_NAO_VALIDADO");return false;}
        if(!menu){block("LISTA_FECHADA");return false;}
        if(now<0||now>LIMIT_MS||(lastFrame>=0&&now<=lastFrame)||observedAssets==null||observedModes==null||
            observedAssets.size()>MAX_FRAME_LABELS||observedModes.size()>MAX_MODES||
            ordinaryRows==null||closedRows==null||selectedCategories==null||selectedCategories.size()>MAX_MODES||
            !observedAssets.containsAll(ordinaryRows)||!observedAssets.containsAll(closedRows)){
            block("QUADRO_INVALIDO");return false;
        }
        if(lastFrame>=0&&now-lastFrame>2500){priorAssets=Collections.emptySet();priorModes=Collections.emptySet();}
        priorAssets=add(observedAssets,assets,priorAssets,now,MAX_ASSETS,"ATIVO");
        priorModes=add(observedModes,modes,priorModes,now,MAX_MODES,"MODALIDADE");
        boolean ordinary=false,closed=false;
        for(String label:priorAssets){
            Entry e=assets.get(label);
            if(ordinaryRows.contains(label)){e.ordinaryRowFrames++;ordinary=true;}
            if(closedRows.contains(label)){e.closedRowFrames++;closed=true;}
        }
        if(ordinary)framesOrdinary++;if(closed)framesClosed++;
        if(selectedCategories.size()>1)ambiguousCategoryFrames++;
        if(selectedCategories.size()==1){
            String category=selectedCategories.iterator().next();
            if("blitz".equals(category)||"digital".equals(category))
                categories.put(category,categories.getOrDefault(category,0)+1);
        }
        lastFrame=now;acceptedFrames++;if(unknown)unknownAssetLabelFrames++;
        return true;
    }
    int stableAssets(){int n=0;for(Entry e:assets.values())if(e.maxRun>=2)n++;return n;}
}
