package br.dt.iqdemo;
import java.util.*;

/** Separate menu observations, never inferred from chart range, countdown or disabled items. */
final class MenuReadout {
    static final String VERSION="iq-known-menu-readonly-v1";
    static final String[] FAMILIES={"TIPO_GRAFICO_MENU","INTERVALOS_WHITE_NO_MENU_GRAFICO","INTERVALOS_NO_MENU_GRAFICO","OPCOES_EXPIRACAO_MENU"};
    static final int TYPE=0,WHITE=1,INTERVAL=2,EXPIRY=3,MAX_OPTIONS=48,MAX_CHANGES=24;
    static final class Options {
        final TreeSet<String> options=new TreeSet<>(),selected=new TreeSet<>(),disabled=new TreeSet<>();
        int nodes;boolean invalid;
        void add(String v,boolean selection,boolean enabled){
            if(++nodes>MAX_OPTIONS){invalid=true;return;}
            if(v==null||v.isEmpty())return;
            if(!options.add(v))invalid=true;
            if(selection)selected.add(v);
            if(!enabled)disabled.add(v);
        }
        boolean valid(){return !invalid&&!options.isEmpty()&&selected.size()<=1;}
        String key(){return options.toString()+"|"+selected+"|"+disabled;}
    }
    static final class Change {
        final long ms;final List<String> options,selected,disabled;
        Change(long ms,Options o){this.ms=ms;options=new ArrayList<>(o.options);selected=new ArrayList<>(o.selected);disabled=new ArrayList<>(o.disabled);}
    }
    static final class Family {
        int present,ambiguous,readable,stable,dropped,run;
        String candidate="",last="";
        final ArrayList<Change> changes=new ArrayList<>();
        void reset(){candidate="";run=0;}
        void observe(Options o,long ms){
            if(o==null){reset();return;}
            present++;
            if(!o.valid()){ambiguous++;reset();return;}
            readable++;
            String k=o.key();if(k.equals(candidate))run++;else{candidate=k;run=1;}
            if(run<ControlReadout.STABLE)return;
            stable++;
            if(!k.equals(last)){
                last=k;
                if(changes.size()<MAX_CHANGES)changes.add(new Change(ms,o));else dropped++;
            }
        }
    }
    final Family[] families=new Family[FAMILIES.length];
    MenuReadout(){for(int i=0;i<families.length;i++)families[i]=new Family();}
    void reset(){for(Family f:families)f.reset();}
    void observe(Options[] values,long ms){
        if(ms<0||ms>ControlReadout.LIMIT_MS){reset();return;}
        for(int i=0;i<families.length;i++)families[i].observe(values[i],ms);
    }
    int recognized(){int n=0;for(Family f:families)if(!f.changes.isEmpty())n++;return n;}
}
