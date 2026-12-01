package br.dt.iqdemo;

// One explicitly authorized, nonfinancial navigation action, never a trading action.
final class ChartClickProbe {
    static final String PKG="com.iqoption", BUTTON=PKG+":id/buttonChartType", TITLE=PKG+":id/chartTypeTitle";
    static final int WAIT=0,CLICK=1,END=2;
    static final long LOAD_MS=30000,TEST_MS=15000,MAX_MS=LOAD_MS+TEST_MS,ACK_MS=5000;
    final long start;
    long requestedAt=-1,readyAt=-1;
    int loadingFrames;
    final java.util.TreeMap<String,Integer> diagnostics=new java.util.TreeMap<>();
    void note(String reason){diagnostics.put(reason,diagnostics.getOrDefault(reason,0)+1);}
    long deadline(){return readyAt<0?start+LOAD_MS:Math.min(start+MAX_MS,readyAt+TEST_MS);}
    String expiryReason(){return readyAt<0?"TEMPO_CARREGAMENTO_SEM_CONTEXTO_PRATICA":requests==0?"TEMPO_SEM_CANDIDATO":"TEMPO_SEM_CONFIRMACAO_MENU";}
    boolean expired(long now){return now<start||now>=deadline();}
    int stable,window=-1,observations,requests,dispatches;
    boolean accepted,menuSeen,done;
    String result="AGUARDANDO_JANELA_DE_PRATICA";
    ChartClickProbe(long now){start=now;}
    static boolean exactControl(String pkg,String id,int rootWindow,int nodeWindow,boolean visible,boolean enabled,boolean clickable,boolean selected,boolean editable,boolean password,boolean checkable,boolean hasClick){
        return PKG.equals(pkg)&&BUTTON.equals(id)&&rootWindow>=0&&rootWindow==nodeWindow&&visible&&enabled&&clickable&&!selected&&!editable&&!password&&!checkable&&hasClick;
    }
    int finish(String why){if(!done){done=true;result=why;}return END;}
    // Explicitly recognized loading is only a reason to WAIT. Never a click eligibility exception.
    static boolean knownLoading(boolean brand,boolean progress,int visible,boolean noMarket,boolean hardUnsafe){
        return brand&&progress&&visible>0&&visible<=12&&noMarket&&!hardUnsafe;
    }
    int waitLoading(long now){
        if(done)return END;
        if(expired(now))return finish(expiryReason());
        if(readyAt>=0||requests>0||stable>0)return finish("CARREGAMENTO_APOS_CONTEXTO_PRATICA");
        loadingFrames++;note("TELA_CARREGAMENTO_RECONHECIDA");result="AGUARDANDO_CARREGAMENTO";return WAIT;
    }
    int step(long now,int win,boolean target,boolean practice,boolean unsafe,boolean chartContext,boolean selector,boolean menuOpen,boolean chartTitle){
        if(done)return END;
        if(expired(now))return finish(expiryReason());
        if(unsafe){note("CONTEXTO_INCOMPATIVEL");return finish("CONTEXTO_INCOMPATIVEL");}
        if(!target||win<0||!practice){
            note(!target||win<0?"JANELA_ALVO_AUSENTE":"PRATICA_NAO_IDENTIFICADA");
            if(readyAt>=0||requests>0||stable>0)return finish("JANELA_OU_PRATICA_ALTERADA");
            result="AGUARDANDO_JANELA_DE_PRATICA";return WAIT;
        }
        observations++;
        if(window!=-1&&window!=win)return finish("JANELA_ALTERADA");
        if(requests>0){
            if(!accepted)return finish("CLIQUE_ANDROID_REJEITADO");
            if(chartTitle){menuSeen=true;return finish("MENU_GRAFICO_OBSERVADO_APOS_CLIQUE");}
            if(now-requestedAt>=ACK_MS)return finish("CLIQUE_ACEITO_SEM_CONFIRMACAO_MENU");
            result="AGUARDANDO_MENU_GRAFICO";return WAIT;
        }
        if(menuOpen||chartTitle)return finish("MENU_JA_ABERTO_ANTES_DO_CLIQUE");
        if(!chartContext){note("CONTEXTO_GRAFICO_INCOMPLETO");stable=0;result="AGUARDANDO_GRAFICO";return WAIT;}
        if(readyAt<0){readyAt=now;window=win;note("INICIO_TESTE_GRAFICO");}
        if(!selector){note("SELETOR_AUSENTE_OU_INCOMPATIVEL");stable=0;result="AGUARDANDO_CONTROLE_UNICO";return WAIT;}
        window=win;stable++;
        if(stable<3){result="VALIDANDO_CONTROLE_EM_3_LEITURAS";return WAIT;}
        requests=1;requestedAt=now;result="CLIQUE_SOLICITADO";return CLICK;
    }
    void actionResult(boolean ok){if(done||requests!=1)return;accepted=ok;if(!ok)finish("CLIQUE_ANDROID_REJEITADO");}
}
