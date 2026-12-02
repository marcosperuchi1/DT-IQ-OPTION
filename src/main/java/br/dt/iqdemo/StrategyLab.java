package br.dt.iqdemo;

/** A bounded, deterministic grammar: all unordered pairs of the eight fixed rules. */
final class StrategyLab {
    static final String VERSION="pair-agreement-v1";
    static final int BASE=ShortDemo.NAMES.length, COUNT=BASE+BASE*(BASE-1)/2;
    static final int TRAIN=30, VALID=50;
    static final String[] NAMES=new String[COUNT];
    static final int[] LEFT=new int[COUNT],RIGHT=new int[COUNT];
    static{
        for(int i=0;i<BASE;i++){NAMES[i]=ShortDemo.NAMES[i];LEFT[i]=RIGHT[i]=-1;}
        int k=BASE;
        for(int i=0;i<BASE;i++)for(int j=i+1;j<BASE;j++){
            LEFT[k]=i;RIGHT[k]=j;NAMES[k]="LAB "+ShortDemo.NAMES[i]+" + "+ShortDemo.NAMES[j];k++;
        }
    }
    static int[] expand(int[] base){
        if(base.length!=BASE)throw new IllegalArgumentException("Sinais");
        int[] d=new int[COUNT];
        for(int i=0;i<BASE;i++){if(Math.abs(base[i])>1)throw new IllegalArgumentException("Direcao");d[i]=base[i];}
        for(int k=BASE;k<COUNT;k++)if(d[LEFT[k]]!=0&&d[LEFT[k]]==d[RIGHT[k]])d[k]=d[LEFT[k]];
        return d;
    }
    static String definition(int k){return k<BASE?ShortDemo.RULES[k]:"Ambas as regras devem emitir a mesma direcao: "+ShortDemo.NAMES[LEFT[k]]+" e "+ShortDemo.NAMES[RIGHT[k]];}
    static final class Gate{
        final ProspectiveScan.Stats screen,validation;
        final String state;
        Gate(ProspectiveScan.Stats a,ProspectiveScan.Stats b,String s){screen=a;validation=b;state=s;}
        boolean eligible(){return state.equals("LIBERADA_SIMULACAO");}
    }
    static Gate gate(LearningMemory.History h){
        // First 30 non-ties are the fixed screening cohort; later observations never change it.
        ProspectiveScan.Stats a=h.screen(),b=h.validation();
        String state=a.decisive()<TRAIN?"COLETA_TRIAGEM":a.net()<=0?"REPROVADA_TRIAGEM":
            b.decisive()<VALID?"COLETA_VALIDACAO":b.net()<=0||b.score()<=5.0/9.0?"BLOQUEADA_VALIDACAO":"LIBERADA_SIMULACAO";
        return new Gate(a,b,state);
    }
}
