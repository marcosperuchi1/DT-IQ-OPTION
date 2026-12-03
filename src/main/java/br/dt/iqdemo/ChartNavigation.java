package br.dt.iqdemo;

import java.util.*;

/** One explicitly consented, non-financial chart display command.
 * No trading, amount, expiry, account, gestures, arbitrary target or retry path. */
final class ChartNavigation {
    static final String VERSION="chart-display-only-v15";
    static final String PACKAGE="com.iqoption";
    static final long LIMIT_MS=45000,LOAD_MS=20000,PHASE_MS=7000,SCALE_WAIT_MS=16000;
    static final int STABLE=3,MAX_ACTIONS=4,MAX_PERIOD_ACTIONS=10,MAX_SCROLLS=4;
    static final int WAIT=0,OPEN=1,SELECT=2,REOPEN=3,END=4,CLOSE=5,PERIOD=6,SCROLL_NEXT=7,SCROLL_PREV=8;
    static final int READY=0,MENU=1,AFTER_SELECT=2,VERIFY=3,CLOSING=4,AFTER_PERIOD=5,AFTER_SCROLL=6,WAIT_SCALE=7;
    static final String SELECTOR="buttonChartType",CANDLES="candleChart",LINE="linerChart",DISMISS="everything";
    static final Set<String> TYPES=Collections.unmodifiableSet(new TreeSet<>(Arrays.asList("AREA","BARRAS","LINHA","VELAS")));
    final String desired,asset;
    static boolean preparationAssetAllowed(String asset){return "EUR/USD".equals(asset)||"ETH".equals(asset);}
    boolean matchesMarket(String visibleAsset,String visibleMode){
        return asset.equals(visibleAsset)&&"blitz".equals(visibleMode);
    }
    final int periodSeconds;
    boolean assistedScaleAllowed=true;
    private int[] handoffBounds;
    static boolean periodAllowed(int period){return period==60||period==300||period==600;}
    static ChartNavigation afterValidatedScale(long now,int win,int l,int t,int w,int h){
        return afterValidatedScale(now,win,l,t,w,h,60);
    }
    static ChartNavigation afterValidatedScale(long now,int win,int l,int t,int w,int h,int period){
        return afterValidatedScale(now,win,l,t,w,h,period,"EUR/USD");
    }
    static ChartNavigation afterValidatedScale(long now,int win,int l,int t,int w,int h,int period,String asset){
        if(win<0||l<0||t<0||w<=h||h<=0||!periodAllowed(period)||!preparationAssetAllowed(asset))throw new IllegalArgumentException("Janela, período ou ativo incompatível");
        ChartNavigation nav=new ChartNavigation("VELAS",now,period,asset);
        nav.window=win;nav.assistedScaleAllowed=false;nav.handoffBounds=new int[]{l,t,w,h};
        return nav;
    }
    boolean sameHandoffBounds(int l,int t,int w,int h){
        return handoffBounds==null||Arrays.equals(handoffBounds,new int[]{l,t,w,h});
    }
    int periodFrom,periodObserved,periodClosedObserved,periodRequests,scrollRequests,scrollAccepted;
    boolean periodAnchor,periodExplicitSelection,scaleAdjustmentSuggested,scaleRecoveryUsed;
    int scaleWaitFrom,scaleWaitObserved,scaleHintHeader;
    boolean scrollClosureRecoveryUsed;
    int scrollClosureFrom,scrollClosureObserved;
    static final String SCALE_REQUIRED="ESCALA_MENOR_PODE_SER_NECESSARIA";
    String scrollViewport="",scrollList="";
    final Set<String> scrolledViewports=new HashSet<>();
    boolean periodConfirmed,periodConfirmedClosed;
    String periodResult="NAO_SOLICITADO";
    final ArrayList<String> periodReadings=new ArrayList<>(),scaleReadings=new ArrayList<>();
    final long start;
    long phaseStart;
    int phase=READY,window=-1,stable,attempts,accepted,validFrames,loadingFrames;
    int lastRequest=WAIT;boolean awaiting,done,typeConfirmed,menuClosedConfirmed;
    String key="",initial="",observed="",result="AGUARDANDO_CONTEXTO";
    final ArrayList<String> events=new ArrayList<>(),afterClose=new ArrayList<>();
    final TreeMap<String,Integer> reasons=new TreeMap<>();
    ChartNavigation(String target,long now){this(target,now,0);}
    ChartNavigation(String target,long now,int period){this(target,now,period,"EUR/USD");}
    private ChartNavigation(String target,long now,int period,String asset){
        if(!preparationAssetAllowed(asset))throw new IllegalArgumentException("Ativo visual incompatível");
        if(!"LINHA".equals(target)&&!"VELAS".equals(target))throw new IllegalArgumentException("Tipo visual inválido");
        if(period!=0&&(!"VELAS".equals(target)||!periodAllowed(period)))throw new IllegalArgumentException("Período visual inválido");
        desired=target;this.asset=asset;periodSeconds=period;start=phaseStart=now;
        if(period>0)periodResult="AGUARDANDO_PERIODO";
    }
    boolean confirmedPeriod(){return done&&typeConfirmed&&periodConfirmedClosed&&menuClosedConfirmed&&"PERIODO_VISUAL_CONFIRMADO_MENU_FECHADO".equals(result);}
    int maxActions(){return periodSeconds==0?MAX_ACTIONS:MAX_PERIOD_ACTIONS;}
    String timeout(){if(phase==WAIT_SCALE)return SCALE_REQUIRED;return periodSeconds>0&&typeConfirmed&&!periodConfirmed&&phase!=CLOSING?"PERIODO_NAO_CONFIRMADO_POR_TEMPO":typeConfirmed?"FECHAMENTO_NAO_CONFIRMADO_POR_TEMPO":"TEMPO_LIMITE_SEM_CONFIRMACAO";}
    private static String durationText(CharSequence raw){
        return raw.toString().replace('\u00a0',' ').replace('\u202f',' ').replace('\u2007',' ').trim();
    }
    // Diagnostic token only, never used to authorize a click. Preserve case.
    // Do not export arbitrary accessibility text or content descriptions.
    static String durationToken(CharSequence raw){
        if(raw==null)return "NULO";
        if(raw.length()>24)return "OMITIDO";
        String s=durationText(raw);
        if(s.isEmpty())return "VAZIO";
        if(!s.matches("(?i)(?:[MH][1-9][0-9]{0,2}|[1-9][0-9]{0,2}\\s*(?:s|seg|segundos?|m|min|minutos?|h|horas?))"))return "NAO_RECONHECIDO";
        return s;
    }
    // Read-only candidate label on the lower scale strip. Preserve the
    // distinction between 1M and 1m; never convert it to candle seconds.
    private static String scaleTokenOne(CharSequence raw){
        if(raw==null)return "";
        if(raw.length()>24)return null;
        String s=durationText(raw);
        if(s.isEmpty())return "";
        if(!s.matches("[1-9][0-9]{0,2}\\s*[sSmMhHdDwW]"))return null;
        return s.replaceAll("\\s+","");
    }
    static String scaleToken(CharSequence text,CharSequence description){
        String a=scaleTokenOne(text),b=scaleTokenOne(description);
        if(a==null||b==null||!a.isEmpty()&&!b.isEmpty()&&!a.equals(b))return "";
        return a.isEmpty()?b:a;
    }
    // Only labels to the right of the verified selector, on the same
    // lower horizontal band. Geometry is evidence, not an action target.
    static boolean scaleStripBounds(int w,int h,int al,int at,int ar,int ab,int l,int t,int r,int b){
        if(w<=h||w<320||h<180||al<0||at<0||ar<=al||ab<=at||ar>w||ab>h||at*100L<65L*h)return false;
        if(l<ar||t<0||r>w||b>h||r<=l||b<=t||r-l>2L*(ar-al)||b-t>2L*(ab-at))return false;
        return Math.abs((long)t+b-at-ab)<=Math.max(8L,ab-at);
    }
    // Broader lower-band geometry for read-only discovery. Never an
    // action target, never used to decide whether to click or scroll.
    static boolean scaleBandCandidate(int w,int h,int al,int at,int ar,int ab,int l,int t,int r,int b){
        if(w<=h||w<320||h<180||al<0||at<0||ar<=al||ab<=at||ar>w||ab>h||at*100L<65L*h)return false;
        if(l<ar-Math.max(2,(ar-al)/4)||t<0||r>w||b>h||r<=l||b<=t||
            (long)(r-l)*3>w||(long)(b-t)*5>h)return false;
        return ((long)t+b)*100>=130L*h&&Math.abs((long)t+b-at-ab)<=Math.max(16L,h/5);
    }
    void recordScale(long now,String evidence){
        if(periodSeconds>0&&scaleReadings.size()<40)
            scaleReadings.add((now-start)+"ms:fase="+phase+":"+evidence);
    }
    // Do not confuse 1M (possibly month) and 1m (minute).
    static int seconds(CharSequence raw){
        if(raw==null||raw.length()>24)return 0;
        String s=durationText(raw);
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
        final boolean valid,row,headerListed,targetListed;
        final int scroll;
        final String detail,viewport,list;
        IntervalView(int h,int s,int m,boolean valid,boolean row,String detail){
            this(h,s,m,valid,row,detail,h>0&&h==s,h>0&&h==s,WAIT,"","");
        }
        IntervalView(int h,int s,int m,boolean valid,boolean row,String detail,boolean headerListed,boolean targetListed,int scroll,String viewport,String list){
            header=h;selected=s;mirror=m;this.valid=valid;this.row=row;this.detail=detail;this.headerListed=headerListed;this.targetListed=targetListed;this.scroll=scroll;this.viewport=viewport;this.list=list;
        }
        boolean consistent(){return valid&&header>0&&(selected==0||selected==header)&&(mirror==0||mirror==header);}
        boolean agrees(){return consistent()&&header==selected;}
        boolean anchored(){return consistent()&&headerListed;}
        String key(){return header+":"+selected+":"+mirror+":"+valid+":"+row+":"+headerListed+":"+targetListed+":"+scroll+":"+list+":"+viewport+":"+detail;}
    }
    String nameFor(int action){
        if(action==OPEN||action==REOPEN)return SELECTOR;
        if(action==CLOSE)return DISMISS;
        if(action==PERIOD)return "timerIntervalList";
        if(action==SCROLL_NEXT||action==SCROLL_PREV)return scrollList;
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
    static boolean isScroll(int action){return action==SCROLL_NEXT||action==SCROLL_PREV;}
    private static boolean ascendingCenters(SortedMap<Integer,Integer> centers){
        if(centers.size()<2)return false;
        Integer last=null;
        for(int x:centers.values()){if(last!=null&&x<=last)return false;last=x;}
        return true;
    }
    // Both lists must show the same ordered interval sequence. The native
    // viewport may clip one extra entry at either edge in one of the lists.
    // Allow that narrow discrepancy only for determining a scroll direction,
    // never for selecting or confirming an interval.
    static int scrollDirection(SortedMap<Integer,Integer> main,SortedMap<Integer,Integer> mirror,int target){
        if(target<=0||!ascendingCenters(main)||!ascendingCenters(mirror))return WAIT;
        TreeSet<Integer> common=new TreeSet<>(main.keySet());
        common.retainAll(mirror.keySet());
        if(common.size()<2||main.size()-common.size()>1||mirror.size()-common.size()>1)return WAIT;
        if(!main.keySet().equals(mirror.keySet())){
            // No interior gaps or conflicting order; common labels must align.
            for(int v:main.keySet())if(v>common.first()&&v<common.last()&&!common.contains(v))return WAIT;
            for(int v:mirror.keySet())if(v>common.first()&&v<common.last()&&!common.contains(v))return WAIT;
            for(int v:common)if(Math.abs((long)main.get(v)-mirror.get(v))>8L)return WAIT;
        }
        if(target<main.firstKey()&&target<mirror.firstKey())return SCROLL_PREV;
        if(target>main.lastKey()&&target>mirror.lastKey())return SCROLL_NEXT;
        return WAIT;
    }
    // The mirrored list sometimes returns to the same page after a
    // bounce, with 1-2 bins of geometry noise (a bin is four pixels).
    // Exact duration sets and all corresponding centers must agree.
    private static SortedMap<Integer,Integer> viewportPositions(String part){
        if(!part.startsWith("{")||!part.endsWith("}"))return null;
        SortedMap<Integer,Integer> result=new TreeMap<>();
        String body=part.substring(1,part.length()-1).trim();
        if(body.isEmpty())return result;
        try{
            for(String pair:body.split(",\\s*")){
                if(!pair.matches("[0-9]{1,6}=-?[0-9]{1,6}"))return null;
                String[] kv=pair.split("=");
                int label=Integer.parseInt(kv[0]),x=Integer.parseInt(kv[1]);
                if(label<=0||result.put(label,x)!=null||result.size()>48)return null;
            }
        }catch(NumberFormatException e){return null;}
        return result;
    }
    static boolean sameViewport(String a,String b){
        if(a.equals(b))return true;
        if(a.length()>4096||b.length()>4096)return false;
        String[] x=a.split("\\|",-1),y=b.split("\\|",-1);
        if(x.length!=4||y.length!=4||!x[0].equals(y[0])||!x[1].equals(y[1])||
            !x[2].startsWith("x4=")||!y[2].startsWith("x4="))return false;
        for(int i=2;i<=3;i++){
            SortedMap<Integer,Integer> p=viewportPositions(i==2?x[i].substring(3):x[i]);
            SortedMap<Integer,Integer> q=viewportPositions(i==2?y[i].substring(3):y[i]);
            if(p==null||q==null||p.isEmpty()||!p.keySet().equals(q.keySet()))return false;
            for(int k:p.keySet())if(Math.abs((long)p.get(k)-q.get(k))>2L)return false;
        }
        return true;
    }
    private boolean newViewport(String v){
        for(String old:scrolledViewports)if(sameViewport(old,v))return false;
        return scrolledViewports.add(v);
    }
    private void suggestScale(int header){
        scaleAdjustmentSuggested=true;
        scaleHintHeader=header;
        periodResult=SCALE_REQUIRED;
        note(SCALE_REQUIRED);
    }
    // This is only a reason to request user assistance. It does not make
    // an invalid interval list actionable or establish the selected scale.
    private boolean longHeaderWithoutTarget(IntervalView v){
        return v!=null&&v.header>periodSeconds&&v.headerListed&&!v.targetListed&&
            (v.selected==0||v.selected==v.header)&&(v.mirror==0||v.mirror==v.header);
    }
    private boolean recoveryAvailable(){
        return !scaleRecoveryUsed&&!scrollClosureRecoveryUsed&&periodRequests==0&&attempts+1<maxActions();
    }
    private int reanchorAndReopen(long now){
        periodAnchor=false;periodFrom=0;periodConfirmed=false;periodConfirmedClosed=false;
        periodObserved=0;periodExplicitSelection=false;
        menuClosedConfirmed=false;scrolledViewports.clear();
        return request(REOPEN,now);
    }
    int request(int action,long now){
        if(awaiting||attempts>=maxActions()||action==PERIOD&&(periodSeconds==0||periodRequests!=0)||isScroll(action)&&(periodSeconds==0||periodRequests!=0||scrollRequests>=MAX_SCROLLS))return finish("LIMITE_COMANDOS");
        if(isScroll(action)){scrollRequests++;periodResult="BUSCANDO_PERIODO";}
        if(action==PERIOD){periodRequests++;periodResult="PERIODO_SOLICITADO";}
        attempts++;awaiting=true;lastRequest=action;
        events.add((now-start)+"ms:"+nameFor(action)+(action==CLOSE?":FECHAR_MENU":action==PERIOD?":PERIODO_"+periodSeconds+"s":action==SCROLL_NEXT?":ROLAR_ADIANTE":action==SCROLL_PREV?":ROLAR_ATRAS":"")+":SOLICITADO");
        return action;
    }
    void acknowledge(int action,boolean ok,long now){
        if(done||!awaiting||action!=lastRequest){finish("ESTADO_INCOMPATIVEL");return;}
        awaiting=false;events.add((now-start)+"ms:"+nameFor(action)+(action==CLOSE?":FECHAR_MENU":action==PERIOD?":PERIODO_"+periodSeconds+"s":action==SCROLL_NEXT?":ROLAR_ADIANTE":action==SCROLL_PREV?":ROLAR_ATRAS":"")+(ok?":ACEITO_PELO_ANDROID":":RECUSADO"));
        if(!ok){if(action==PERIOD)periodResult="PERIODO_NAO_ACEITO";if(isScroll(action))periodResult="ROLAGEM_NAO_ACEITA";finish(action==CLOSE?"FECHAMENTO_NAO_ACEITO":action==PERIOD?"PERIODO_NAO_ACEITO":isScroll(action)?"ROLAGEM_NAO_ACEITA":"COMANDO_NAO_ACEITO");return;}
        accepted++;if(isScroll(action))scrollAccepted++;
        next(action==OPEN?MENU:action==SELECT?AFTER_SELECT:action==PERIOD?AFTER_PERIOD:isScroll(action)?AFTER_SCROLL:action==CLOSE?CLOSING:VERIFY,now);
    }
    int step(long now,int win,boolean practice,boolean safe,boolean context,boolean openMenu,boolean otherMenu,boolean selector,String selection,boolean targetClickable,boolean closeOverlay){
        return step(now,win,practice,safe,context,openMenu,otherMenu,selector,selection,targetClickable,closeOverlay,null);
    }
    int step(long now,int win,boolean practice,boolean safe,boolean context,boolean openMenu,boolean otherMenu,boolean selector,String selection,boolean targetClickable,boolean closeOverlay,IntervalView interval){
        if(done)return END;
        if(now<start||now-start>=LIMIT_MS||now-phaseStart>=(phase==READY?LOAD_MS:phase==WAIT_SCALE?SCALE_WAIT_MS:PHASE_MS))return finish(timeout());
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
        if(phase==WAIT_SCALE){
            // User-assisted recovery only. No click on the scale strip.
            // Wait for a stable, smaller native candle-period readback;
            // this is not proof that a particular scale was selected.
            if(openMenu||!selector||interval==null||interval.header<=0||interval.header>=scaleWaitFrom){
                stable=0;key="";return WAIT;
            }
            if(!steady("AJUSTE_MANUAL_CANDIDATO:"+interval.header))return WAIT;
            if(!recoveryAvailable())return finish(SCALE_REQUIRED);
            scaleRecoveryUsed=true;scaleWaitObserved=interval.header;
            periodResult="REVALIDANDO_APOS_AJUSTE_MANUAL";
            note(periodResult);
            return reanchorAndReopen(now);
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
                if(!periodConfirmed&&scaleAdjustmentSuggested&&periodRequests==0){
                    if(assistedScaleAllowed&&recoveryAvailable()&&header==scaleHintHeader&&header>periodSeconds&&LIMIT_MS-(now-start)>SCALE_WAIT_MS){
                        scaleWaitFrom=header;note("AGUARDANDO_AJUSTE_MANUAL_ESCALA");
                        next(WAIT_SCALE,now);return WAIT;
                    }
                    return finish(SCALE_REQUIRED);
                }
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
                if(periodRequests==0&&periodAnchor&&(interval==null||interval.header!=periodFrom)){
                    periodResult="PERIODO_ATUAL_MUDOU_DURANTE_BUSCA";note(periodResult);return finish(periodResult);
                }
                if(periodRequests==0&&!periodAnchor&&interval!=null&&interval.anchored()){
                    periodFrom=interval.header;periodAnchor=true;
                }
                // Scrolling can hide the original selection. Keep the original
                // header anchor, require no explicit contradictory selection,
                // and verify the exact desired period in the two lists.
                if(interval!=null&&interval.consistent()&&periodAnchor){
                    if(interval.header==periodSeconds&&interval.headerListed){
                        periodObserved=interval.header;
                        periodConfirmed=true;periodExplicitSelection=interval.agrees();
                        periodResult=periodRequests==0?"PERIODO_JA_EXIBIDO":"PERIODO_CONFIRMADO_NO_MENU";
                    }else if(periodRequests>0){
                        periodResult="PERIODO_NAO_CONFIRMADO";
                    }else if(phase==AFTER_SCROLL&&sameViewport(interval.viewport,scrollViewport)){
                        periodResult="ROLAGEM_SEM_AVANCO";note("ROLAGEM_SEM_MUDANCA_NA_ARVORE");
                        if(lastRequest==SCROLL_PREV&&periodFrom>periodSeconds&&!interval.targetListed)suggestScale(periodFrom);
                    }else if(interval.header==periodFrom&&interval.row&&interval.targetListed&&closeOverlay){
                        return request(PERIOD,now);
                    }else if(interval.header==periodFrom&&!interval.targetListed&&isScroll(interval.scroll)&&closeOverlay&&
                             scrollRequests<MAX_SCROLLS&&!interval.viewport.isEmpty()&&newViewport(interval.viewport)){
                        scrollViewport=interval.viewport;scrollList=interval.list;return request(interval.scroll,now);
                    }else if(scrollRequests>=MAX_SCROLLS&&!interval.targetListed){
                        periodResult="LIMITE_ROLAGEM";
                    }else periodResult=interval.targetListed?"OPCAO_PERIODO_INDISPONIVEL":"ROLAGEM_INDISPONIVEL";
                    if(!periodConfirmed&&periodRequests==0&&!interval.targetListed&&periodFrom>periodSeconds&&
                        (lastRequest==SCROLL_PREV||interval.scroll==SCROLL_PREV))suggestScale(periodFrom);
                }else{
                    periodResult="PERIODO_SEM_CORRESPONDENCIA";
                    // Observed 8H case: stable header is in both lists,
                    // but a separate unknown label invalidates the page.
                    // Request assistance only; do not scroll or select it.
                    if(periodRequests==0&&longHeaderWithoutTarget(interval)){
                        note("LISTAS_SEM_CORRESPONDENCIA_ESCALA_CANDIDATA");
                        suggestScale(interval.header);
                    }
                }
                if(!periodConfirmed)note(periodResult);
            }
            if(!closeOverlay){note("FUNDO_MENU_NAO_VALIDADO");return finish("TIPO_CONFIRMADO_FECHAMENTO_INDISPONIVEL");}
            return request(CLOSE,now);
        }
        // Observed in the 0.20.6 report: a reverse scroll can be followed
        // by a closed popup and a smaller header. Do not claim which
        // interaction changed the header. Revalidate once, in the same
        // verified context, with three equal native header readings.
        if(phase==AFTER_SCROLL&&periodSeconds>0&&typeConfirmed&&periodAnchor&&lastRequest==SCROLL_PREV&&periodFrom>periodSeconds){
            if(!selector||interval==null||interval.header<=0){stable=0;key="";return WAIT;}
            int header=interval.header;
            if(afterClose.size()<16)afterClose.add((now-start)+"ms:FECHADO_APOS_ROLAGEM:"+header);
            if(!steady("FECHADO_APOS_ROLAGEM:"+header))return WAIT;
            menuClosedConfirmed=true;periodClosedObserved=header;
            note("MENU_FECHADO_APOS_ROLAGEM");
            if(header>periodFrom)return finish("PERIODO_ATUAL_MUDOU_DURANTE_BUSCA");
            if(!recoveryAvailable())return finish("RECUPERACAO_LIMITADA");
            if(header<periodFrom){
                scrollClosureRecoveryUsed=true;
                scrollClosureFrom=periodFrom;scrollClosureObserved=header;
                periodResult="REVALIDANDO_APOS_FECHAMENTO_DURANTE_ROLAGEM";
                note(periodResult);
                return reanchorAndReopen(now);
            }
            suggestScale(header);
            if(assistedScaleAllowed&&LIMIT_MS-(now-start)>SCALE_WAIT_MS){
                scaleWaitFrom=header;note("AGUARDANDO_AJUSTE_MANUAL_ESCALA");
                next(WAIT_SCALE,now);return WAIT;
            }
            return finish(SCALE_REQUIRED);
        }
        // A chart selection may close the menu; reopen once for read-back.
        if(phase==AFTER_SELECT||phase==AFTER_PERIOD){
            if(!selector){note("SELETOR_INDISPONIVEL");stable=0;key="";return WAIT;}
            return steady("MENU_FECHADO")?request(REOPEN,now):WAIT;
        }
        stable=0;key="";return WAIT;
    }
}
