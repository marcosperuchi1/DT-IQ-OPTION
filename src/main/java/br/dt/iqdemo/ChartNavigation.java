package br.dt.iqdemo;

import java.util.*;

/** One explicitly consented, non-financial chart display command.
 * No trading, amount, expiry, account, gestures, arbitrary target or retry path. */
final class ChartNavigation {
    static final String VERSION="chart-display-only-v2";
    static final String PACKAGE="com.iqoption";
    static final long LIMIT_MS=45000,LOAD_MS=20000,PHASE_MS=7000;
    static final int STABLE=3,MAX_ACTIONS=3;
    static final int WAIT=0,OPEN=1,SELECT=2,REOPEN=3,END=4;
    static final int READY=0,MENU=1,AFTER_SELECT=2,VERIFY=3;
    static final String SELECTOR="buttonChartType",CANDLES="candleChart",LINE="linerChart";
    static final Set<String> TYPES=Collections.unmodifiableSet(new TreeSet<>(Arrays.asList("AREA","BARRAS","LINHA","VELAS")));
    final String desired;
    final long start;
    long phaseStart;
    int phase=READY,window=-1,stable,attempts,accepted,validFrames,loadingFrames;
    int lastRequest=WAIT;boolean awaiting,done;
    String key="",initial="",observed="",result="AGUARDANDO_CONTEXTO";
    final ArrayList<String> events=new ArrayList<>();
    final TreeMap<String,Integer> reasons=new TreeMap<>();
    ChartNavigation(String target,long now){
        if(!"LINHA".equals(target)&&!"VELAS".equals(target))throw new IllegalArgumentException("Tipo visual inválido");
        desired=target;start=phaseStart=now;
    }
    String nameFor(int action){
        if(action==OPEN||action==REOPEN)return SELECTOR;
        if(action==SELECT)return "LINHA".equals(desired)?LINE:CANDLES;
        return "";
    }
    void note(String why){reasons.put(why,reasons.getOrDefault(why,0)+1);}
    int finish(String why){if(!done){done=true;awaiting=false;result=why;}return END;}
    int missing(long now){
        if(done)return END;
        note("JANELA_ALVO_AUSENTE");
        if(window>=0||now<start||now-start>=LOAD_MS)return finish("JANELA_AUSENTE_OU_ALTERADA");
        stable=0;key="";return WAIT;
    }
    // Loading is a waiting state only. No node becomes actionable or exempt
    // from the subsequent complete-context checks.
    int loading(long now){
        if(done)return END;
        if(now<start||now-start>=LOAD_MS)return finish("TEMPO_CARREGAMENTO_SEM_CONTEXTO");
        if(phase!=READY||window>=0||attempts!=0||awaiting)return finish("CARREGAMENTO_APOS_CONTEXTO");
        loadingFrames++;note("CARREGAMENTO_RECONHECIDO_SEM_ACAO");
        stable=0;key="";result="AGUARDANDO_CARREGAMENTO";return WAIT;
    }
    boolean steady(String s){
        if(s.equals(key))stable++;else{key=s;stable=1;}
        return stable>=STABLE;
    }
    void next(int step,long now){phase=step;phaseStart=now;stable=0;key="";}
    int request(int action,long now){
        if(awaiting||attempts>=MAX_ACTIONS)return finish("LIMITE_COMANDOS");
        attempts++;awaiting=true;lastRequest=action;
        events.add((now-start)+"ms:"+nameFor(action)+":SOLICITADO");
        return action;
    }
    void acknowledge(int action,boolean ok,long now){
        if(done||!awaiting||action!=lastRequest){finish("ESTADO_INCOMPATIVEL");return;}
        awaiting=false;events.add((now-start)+"ms:"+nameFor(action)+(ok?":ACEITO_PELO_ANDROID":":RECUSADO"));
        if(!ok){finish("COMANDO_NAO_ACEITO");return;}
        accepted++;
        next(action==OPEN?MENU:action==SELECT?AFTER_SELECT:VERIFY,now);
    }
    int step(long now,int win,boolean practice,boolean safe,boolean context,boolean openMenu,boolean otherMenu,boolean selector,String selection,boolean targetClickable){
        if(done)return END;
        if(now<start||now-start>=LIMIT_MS||now-phaseStart>=(phase==READY?LOAD_MS:PHASE_MS))return finish("TEMPO_LIMITE_SEM_CONFIRMACAO");
        if(awaiting)return finish("RESPOSTA_AUSENTE");
        if(!safe||otherMenu)return finish("CONTEXTO_RESTRITO");
        if(!practice||!context||win<0){
            note(!practice?"PRATICA_NAO_IDENTIFICADA":"CONTEXTO_INCOMPLETO");
            if(window>=0)return finish("CONTEXTO_ALTERADO");
            stable=0;key="";return WAIT;
        }
        if(window<0)window=win;
        if(window!=win)return finish("JANELA_ALTERADA");
        validFrames++;
        if(phase==READY){
            if(openMenu)return finish("MENU_JA_ABERTO");
            if(!selector){note("SELETOR_INDISPONIVEL");stable=0;key="";return WAIT;}
            return steady("SELETOR")?request(OPEN,now):WAIT;
        }
        if(openMenu){
            if(selection==null||!TYPES.contains(selection)){note("TIPO_NAO_UNICO");stable=0;key="";return WAIT;}
            if(!steady("MENU:"+selection))return WAIT;
            observed=selection;
            if(phase==MENU){
                initial=selection;
                if(desired.equals(selection))return finish("TIPO_JA_SELECIONADO");
                if(!targetClickable)return finish("OPCAO_INDISPONIVEL");
                return request(SELECT,now);
            }
            return finish(desired.equals(selection)?"ALTERACAO_VISUAL_CONFIRMADA":"ALTERACAO_NAO_CONFIRMADA");
        }
        // A chart selection may close the menu; reopen once for read-back.
        if(phase==AFTER_SELECT){
            if(!selector){note("SELETOR_INDISPONIVEL");stable=0;key="";return WAIT;}
            return steady("MENU_FECHADO")?request(REOPEN,now):WAIT;
        }
        stable=0;key="";return WAIT;
    }
}
