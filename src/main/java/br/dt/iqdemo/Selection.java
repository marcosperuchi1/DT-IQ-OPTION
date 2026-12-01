package br.dt.iqdemo;
import java.util.Set;
final class Selection {
    private Selection(){}
    static String unique(Set<String> values){return values.size()==1?values.iterator().next():"";}
    static String mode(String s){String n=Labels.norm(s);return "perpetual".equals(n)?"perpetuo":"binary".equals(n)||"binarias".equals(n)?"binaria":n;}
    static String status(String expected,Set<String> assets,Set<String> selectedModes,Set<String> visibleModes,boolean menu){
        String wanted=mode(expected), selected=mode(unique(selectedModes)), visible=mode(unique(visibleModes));
        if(!wanted.isEmpty()&&!"nao informada".equals(wanted)){
            String candidate=selected.isEmpty()&&selectedModes.isEmpty()?visible:selected;
            if(!candidate.isEmpty()&&!candidate.equals(wanted))return "DIVERGENTE";
        }
        if(menu)return "LISTA_ATIVOS_ABERTA";
        if(wanted.isEmpty()||"nao informada".equals(wanted)||unique(assets).isEmpty()||selected.isEmpty())return "NAO_IDENTIFICADA";
        return selected.equals(wanted)?"COMPATIVEL_CANDIDATA":"DIVERGENTE";
    }
}
