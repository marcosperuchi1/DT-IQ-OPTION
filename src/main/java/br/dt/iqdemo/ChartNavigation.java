package br.dt.iqdemo;

import java.util.*;

/** One explicitly consented, non-financial chart display command.
 * No trading, amount, expiry, account, gestures, arbitrary target or retry path. */
final class ChartNavigation {
    static final String VERSION="chart-display-only-v5";
    static final String PACKAGE="com.iqoption";
    static final long LIMIT_MS=45000,LOAD_MS=20000,PHASE_MS=7000;
    static final int STABLE=3,MAX_ACTIONS=4,MAX_PERIOD_ACTIONS=6;
    static final int WAIT=0,OPEN=1,SELECT=2,REOPEN=3,END=4,CLOSE=5,PERIOD=6;
    static final int READY=0,MENU=1,AFTER_SELECT=2,VERIFY=3,CLOSING=4,AFTER_PERIOD=5;
    static final String SELECTOR="buttonChartType",CANDLES="candleChart",LINE="linerChart",DISMISS="everything";
    static final Set<String> TYPES=Collections.unmodifiableSet(new TreeSet<>(Arrays.asList("AREA","BARRAS","LINHA","VELAS")));
    final String desired;
    final int periodSeconds;
    int periodFrom,periodObserved,periodClosedObserved,periodRequests;
    boolean periodConfirmed,periodConfirmedClosed;
    String periodResult="NAO_SOLICITADO";
    final ArrayList<String> periodReadings=new ArrayList<>();
    final long start;
    long phaseStart;
    int phase=READY,window=-1,stable,attempts,accepted,validFrames,loadingFrames;
    int lastRequest=WAIT;boolean awaiting,done,typeConfirmed,menuClosedConfirmed;
    String key="",initial="",observed="",result="AGUARDANDO_CONTEXTO";
    final ArrayList<String> events=new ArrayList<>(),afterClose=new ArrayList<>();
    final TreeMap<String,Integer> reasons=new TreeMap<>();
    ChartNavigation(String target,long now){this(target,now,0);}
    ChartNavigation(String target,long now,int period){
        if(!"LINHA".equals(target)&&!"VELAS".equals(target))throw new IllegalArgumentException("Tipo visual inválido");
        if(period!=0&&(!"VELAS".equals(target)||(period!=60&&period!=300)))throw new IllegalArgumentException("Período visual inválido");
        desired=target;periodSeconds=period;start=phaseStart=now;
        if(period>0)periodResult="AGUARDANDO_PERIODO";
    }
    int maxActions(){return periodSeconds==0?MAX_ACTIONS:MAX_PERIOD_ACTIONS;}
    String timeout(){return periodSeconds>0&&typeConfirmed&&!periodConfirmed&&phase!=CLOSING?"PERIODO_NAO_CONFIRMADO_POR_TEMPO":typeConfirmed?"FECHAMENTO_NAO_CONFIRMADO_POR_TEMPO":"TEMPO_LIMITE_SEM_CONFIRMACAO";}
    // Do not confuse 1M (possibly month) and 1m (minute).
    static int seconds(CharSequence raw){
        if(raw==null||raw.length()>24)return 0;
        String s=raw.toString().trim().replace('\u00a0',' ');
        if(s.matches("[MH][1-9][0-9]{0,2}"))s=s.substring(1)+Character.toLowerCase(s.charAt(0));
        if(s.matches("[1-9][0-9]{0,2}\\s*H"))s=s.toLowerCase(Locale.ROOT);
        if(!s.matches("[1-9][0-9]{0,2}\\s*(?:s|seg|segundos?|m|min|minutos?|h|horas?)"))return 0;
        String n=s.replaceFirst("[^0-9].*$",""),u=s.substring(n.length()).trim();
        int v=Integer.parseInt(n)*(u.startsWith("h")?3600:u.startsWith("m")?60:1);
        return v<=86400?v:0;
    }
    static int consistentSeconds(CharSequence a,CharSequence b){
        int x=seconds(a),y=seconds(b);
        if(x>0&&y>0&&x!=y)return 0;
        if(a!=null&&!a.toString().trim().isEmpty()&&x==0||b!=null&&!b.toString().trim().isEmpty()&&y==0)return 0;
        return x>0?x:y;
    }
    static final class IntervalView{
        final int header,selected,mirror;
        final boolean valid,row;
        final String detail;
        IntervalView(int h,int s,int m,boolean valid,boolean row,String detail){header=h;selected=s;mirror=m;this.valid=valid;this.row=row;this.detail=detail;}
        boolean agrees(){return valid&&header>0&&header==selected&&(mirror==0||mirror==header);}
        String key(){return header+":"+selected+":"+mirror+":"+valid+":"+row+":"+detail;}
    }
    String nameFor(int action){
        if(action==OPEN||action==REOPEN)return SELECTOR;
        if(action==CLOSE)return DISMISS;
        if(action==PERIOD)return "timerIntervalList";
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
        if(awaiting||attempts>=maxActions()||action==PERIOD&&(periodSeconds==0||periodRequests!=0))return finish("LIMITE_COMANDOS");
        if(action==PERIOD){periodRequests++;periodResult="PERIODO_SOLICITADO";}
        attempts++;awaiting=true;lastRequest=action;
        events.add((now-start)+"ms:"+nameFor(action)+(action==CLOSE?":FECHAR_MENU":action==PERIOD?":PERIODO_"+periodSeconds+"s":"")+":SOLICITADO");
        return action;
    }
    void acknowledge(int action,boolean ok,long now){
        if(done||!awaiting||action!=lastRequest){finish("ESTADO_INCOMPATIVEL");return;}
        awaiting=false;events.add((now-start)+"ms:"+nameFor(action)+(action==CLOSE?":FECHAR_MENU":action==PERIOD?":PERIODO_"+periodSeconds+"s":"")+(ok?":ACEITO_PELO_ANDROID":":RECUSADO"));
        if(!ok){if(action==PERIOD)periodResult="PERIODO_NAO_ACEITO";finish(action==CLOSE?"FECHAMENTO_NAO_ACEITO":action==PERIOD?"PERIODO_NAO_ACEITO":"COMANDO_NAO_ACEITO");return;}
        accepted++;
        next(action==OPEN?MENU:action==SELECT?AFTER_SELECT:action==PERIOD?AFTER_PERIOD:action==CLOSE?CLOSING:VERIFY,now);
    }
    int step(long now,int win,boolean practice,boolean safe,boolean context,boolean openMenu,boolean otherMenu,boolean selector,String selection,boolean targetClickable,boolean closeOverlay){
        return step(now,win,practice,safe,context,openMenu,otherMenu,selector,selection,targetClickable,closeOverlay,null);
    }
    int step(long now,int win,boolean practice,boolean safe,boolean context,boolean openMenu,boolean otherMenu,boolean selector,String selection,boolean targetClickable,boolean closeOverlay,IntervalView interval){
        if(done)return END;
        if(now<start||now-start>=LIMIT_MS||now-phaseStart>=(phase==READY?LOAD_MS:PHASE_MS))return finish(timeout());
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
        if(periodSeconds>0&&interval!=null&&periodReadings.size()<48)
            periodReadings.add((now-start)+"ms:"+interval.key());
        if(phase==READY){
            if(openMenu)return finish("MENU_JA_ABERTO");
            if(!selector){note("SELETOR_INDISPONIVEL");stable=0;key="";return WAIT;}
            return steady("SELETOR")?request(OPEN,now):WAIT;
        }
        if(phase==CLOSING){
            // A successful click is not proof of dismissal. Require three
            // compatible closed-menu frames and the unselected exact selector.
            if(afterClose.size()<16)afterClose.add((now-start)+"ms:"+(openMenu?"ABERTO":selector?"FECHADO":"INDEFINIDO"));
            if(openMenu||!selector){stable=0;key="";return WAIT;}
            int header=interval==null?0:interval.header;
            if(!steady("MENU_FECHADO"+(periodSeconds>0?":"+header:"")))return WAIT;
            menuClosedConfirmed=true;
            if(periodSeconds>0){
                periodClosedObserved=header;
                periodConfirmedClosed=periodConfirmed&&header==periodSeconds;
                return finish(periodConfirmedClosed?"PERIODO_VISUAL_CONFIRMADO_MENU_FECHADO":periodConfirmed?"PERIODO_NAO_CONFIRMADO_APOS_FECHAR":"TIPO_CONFIRMADO_MENU_FECHADO_PERIODO_NAO_CONFIRMADO");
            }
            return finish(desired.equals(initial)?"TIPO_JA_SELECIONADO_MENU_FECHADO":"ALTERACAO_VISUAL_CONFIRMADA_MENU_FECHADO");
        }
        if(openMenu){
            if(selection==null||!TYPES.contains(selection)){note("TIPO_NAO_UNICO");stable=0;key="";return WAIT;}
            if(!steady("MENU:"+selection+(periodSeconds>0&&desired.equals(selection)?"|"+(interval==null?"SEM_LEITURA":interval.key()):"")))return WAIT;
            observed=selection;
            if(phase==MENU){
                initial=selection;
                if(!desired.equals(selection)){
                    if(!targetClickable)return finish("OPCAO_INDISPONIVEL");
                    return request(SELECT,now);
                }
            }else if(!desired.equals(selection))return finish("ALTERACAO_NAO_CONFIRMADA");
            typeConfirmed=true;
            if(periodSeconds>0){
                if(interval!=null&&interval.agrees()){
                    periodObserved=interval.header;
                    if(periodRequests==0)periodFrom=interval.header;
                    if(interval.header==periodSeconds){
                        periodConfirmed=true;periodResult=periodRequests==0?"PERIODO_JA_SELECIONADO":"PERIODO_CONFIRMADO_NO_MENU";
                    }else if(periodRequests==0&&interval.row&&closeOverlay){
                        return request(PERIOD,now);
                    }else periodResult=periodRequests>0?"PERIODO_NAO_CONFIRMADO":"OPCAO_PERIODO_INDISPONIVEL";
                }else periodResult="PERIODO_SEM_CORRESPONDENCIA";
                if(!periodConfirmed)note(periodResult);
            }
            if(!closeOverlay){note("FUNDO_MENU_NAO_VALIDADO");return finish("TIPO_CONFIRMADO_FECHAMENTO_INDISPONIVEL");}
            return request(CLOSE,now);
        }
        // A chart selection may close the menu; reopen once for read-back.
        if(phase==AFTER_SELECT||phase==AFTER_PERIOD){
            if(!selector){note("SELETOR_INDISPONIVEL");stable=0;key="";return WAIT;}
            return steady("MENU_FECHADO")?request(REOPEN,now):WAIT;
        }
        stable=0;key="";return WAIT;
    }
}
