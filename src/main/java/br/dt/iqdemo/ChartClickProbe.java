package br.dt.iqdemo;

// One explicitly authorized, nonfinancial navigation action, never a trading action.
final class ChartClickProbe {
    static final String PKG="com.iqoption", BUTTON=PKG+":id/buttonChartType", TITLE=PKG+":id/chartTypeTitle";
    static final int WAIT=0,CLICK=1,END=2;
    static final long MAX_MS=15000,ACK_MS=5000;
    final long start;
    long requestedAt=-1;
    int stable,window=-1,observations,requests,dispatches;
    boolean accepted,menuSeen,done;
    String result="AGUARDANDO_JANELA_DE_PRATICA";
    ChartClickProbe(long now){start=now;}
    static boolean exactControl(String pkg,String id,int rootWindow,int nodeWindow,boolean visible,boolean enabled,boolean clickable,boolean selected,boolean editable,boolean password,boolean checkable,boolean hasClick){
        return PKG.equals(pkg)&&BUTTON.equals(id)&&rootWindow>=0&&rootWindow==nodeWindow&&visible&&enabled&&clickable&&!selected&&!editable&&!password&&!checkable&&hasClick;
    }
    int finish(String why){if(!done){done=true;result=why;}return END;}
    int step(long now,int win,boolean target,boolean practice,boolean unsafe,boolean chartContext,boolean selector,boolean menuOpen,boolean chartTitle){
        if(done)return END;
        if(now<start||now-start>=MAX_MS)return finish(requests==0?"TEMPO_SEM_CANDIDATO":"TEMPO_SEM_CONFIRMACAO_MENU");
        if(unsafe)return finish("CONTEXTO_INCOMPATIVEL");
        if(!target||win<0||!practice){
            if(requests>0||stable>0)return finish("JANELA_OU_PRATICA_ALTERADA");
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
        if(!chartContext||!selector){stable=0;window=-1;result="AGUARDANDO_CONTROLE_UNICO";return WAIT;}
        window=win;stable++;
        if(stable<3){result="VALIDANDO_CONTROLE_EM_3_LEITURAS";return WAIT;}
        requests=1;requestedAt=now;result="CLIQUE_SOLICITADO";return CLICK;
    }
    void actionResult(boolean ok){if(done||requests!=1)return;accepted=ok;if(!ok)finish("CLIQUE_ANDROID_REJEITADO");}
}
