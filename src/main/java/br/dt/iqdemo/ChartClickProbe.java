package br.dt.iqdemo;

import java.util.*;

// Historical class name retained for compatibility; since 0.9.5 this is read-only.
final class ChartClickProbe {
    static final String PKG="com.iqoption",BUTTON=PKG+":id/buttonChartType",TITLE=PKG+":id/chartTypeTitle";
    static final int WAIT=0,END=2;
    static final long LOAD_MS=30000,TEST_MS=15000,MAX_MS=LOAD_MS+TEST_MS;
    final long start;
    long readyAt=-1;
    int loadingFrames,observations,stable,window=-1;
    int maxSelectorNodes,maxSelectorActionNodes,maxUpLabels,maxDownLabels,maxUpActionNodes,maxDownActionNodes;
    boolean menuSeen,done;
    String result="AGUARDANDO_JANELA_DE_PRATICA";
    final TreeMap<String,Integer> diagnostics=new TreeMap<>(),blockerFrames=new TreeMap<>();
    ChartClickProbe(long now){start=now;}
    void note(String reason){diagnostics.put(reason,diagnostics.getOrDefault(reason,0)+1);}
    void recordStructure(int selectors,int selectorActions,int up,int down,int upActions,int downActions,Set<String> blockers){
        maxSelectorNodes=Math.max(maxSelectorNodes,selectors);maxSelectorActionNodes=Math.max(maxSelectorActionNodes,selectorActions);
        maxUpLabels=Math.max(maxUpLabels,up);maxDownLabels=Math.max(maxDownLabels,down);
        maxUpActionNodes=Math.max(maxUpActionNodes,upActions);maxDownActionNodes=Math.max(maxDownActionNodes,downActions);
        for(String reason:blockers)blockerFrames.put(reason,blockerFrames.getOrDefault(reason,0)+1);
    }
    // Only a fixed category of an already omitted resource, never export the ID or read its text.
    static String omissionFamily(String id){
        if(id==null||!id.startsWith(PKG+":id/"))return "OMITIDO_OUTRA_FAMILIA";
        String n=id.substring((PKG+":id/").length()).toLowerCase(Locale.ROOT).replace("_","");
        if(n.matches(".*(?:login|signin|logout|password|passwd|senha|credential|token|secret|sessionid|pin|otp|splash).*"))return "OMITIDO_AUTENTICACAO_OU_INICIALIZACAO";
        if(n.matches(".*(?:email|phone|mobile|cpf|profile|user|address|customer|personal|birth|document|verification|kyc).*"))return "OMITIDO_DADOS_PESSOAIS";
        if(n.matches(".*(?:wallet|deposit|withdraw|payment|fund|bank).*"))return "OMITIDO_RECURSO_FINANCEIRO";
        if(n.matches(".*(?:balance|account).*"))return "OMITIDO_CONTA_OU_SALDO";
        return "OMITIDO_OUTRA_FAMILIA";
    }
    // Compatibility classification only, not an action authorization.
    static boolean exactControl(String pkg,String id,int rootWindow,int nodeWindow,boolean visible,boolean enabled,boolean clickable,boolean selected,boolean editable,boolean password,boolean checkable,boolean hasClick){
        return PKG.equals(pkg)&&BUTTON.equals(id)&&rootWindow>=0&&rootWindow==nodeWindow&&visible&&enabled&&clickable&&!selected&&!editable&&!password&&!checkable&&hasClick;
    }
    static boolean labelAction(boolean visible,boolean enabled,boolean clickable,boolean hasClick,boolean editable,boolean password,boolean up,boolean down){
        return visible&&enabled&&clickable&&hasClick&&!editable&&!password&&(up!=down);
    }
    static boolean knownLoading(boolean brand,boolean progress,int visible,boolean noMarket,boolean hardUnsafe){
        return brand&&progress&&visible>0&&visible<=12&&noMarket&&!hardUnsafe;
    }
    long deadline(){return readyAt<0?start+LOAD_MS:Math.min(start+MAX_MS,readyAt+TEST_MS);}
    String expiryReason(){return readyAt<0?"TEMPO_CARREGAMENTO_SEM_CONTEXTO_PRATICA":"DIAGNOSTICO_ENCERRADO_POR_TEMPO";}
    boolean expired(long now){return now<start||now>=deadline();}
    int finish(String why){if(!done){done=true;result=why;}return END;}
    int waitLoading(long now){
        if(done)return END;if(expired(now))return finish(expiryReason());
        if(readyAt>=0)return finish("CARREGAMENTO_APOS_CONTEXTO_PRATICA");
        loadingFrames++;note("TELA_CARREGAMENTO_RECONHECIDA");result="AGUARDANDO_CARREGAMENTO";return WAIT;
    }
    int step(long now,int win,boolean target,boolean practice,boolean unsafe,boolean chartContext,boolean selector,boolean menuOpen,boolean chartTitle){
        if(done)return END;if(expired(now))return finish(expiryReason());
        if(unsafe){note("CONTEXTO_RESTRITO");return finish("DIAGNOSTICO_COM_RESTRICAO");}
        if(!target||win<0||!practice){
            note(!target||win<0?"JANELA_ALVO_AUSENTE":"PRATICA_NAO_IDENTIFICADA");
            if(readyAt>=0)return finish("JANELA_OU_PRATICA_ALTERADA");
            result="AGUARDANDO_JANELA_DE_PRATICA";return WAIT;
        }
        observations++;if(window!=-1&&window!=win)return finish("JANELA_ALTERADA");
        if(menuOpen||chartTitle){menuSeen=true;return finish("MENU_VISIVEL_SOMENTE_LEITURA");}
        if(!chartContext){note("CONTEXTO_GRAFICO_INCOMPLETO");stable=0;return WAIT;}
        if(readyAt<0){readyAt=now;window=win;}
        if(!selector){note("SELETOR_AUSENTE_OU_INCOMPATIVEL");stable=0;return WAIT;}
        stable++;result="SELETOR_CANDIDATO_SOMENTE_LEITURA";
        return stable>=3?finish("DIAGNOSTICO_ESTRUTURAL_CONCLUIDO"):WAIT;
    }
}
