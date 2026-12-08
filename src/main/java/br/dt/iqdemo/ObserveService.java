package br.dt.iqdemo;

import android.accessibilityservice.AccessibilityService;
import android.os.Handler;
import android.os.Looper;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import org.json.*;
import java.util.*;

public final class ObserveService extends AccessibilityService {
    private final Handler h=new Handler(Looper.getMainLooper());
    private ProgressNotice notices;
    private static ObserveService instance;
    private final Runnable pulse=new Runnable(){public void run(){if(State.active())inspect();State.persistStructuralIfEnded(ObserveService.this);if(notices!=null)notices.tick();h.postDelayed(this,750);}};
    @Override protected void onServiceConnected(){super.onServiceConnected();instance=this;State.connected=true;notices=new ProgressNotice(this);h.removeCallbacks(pulse);h.post(pulse);}
    @Override public void onAccessibilityEvent(AccessibilityEvent e){/* No actions. Explicitly authorized polling only. */}
    @Override public void onInterrupt(){State.stopIfActive("Serviço interrompido");State.persistStructuralIfEnded(this);if(notices!=null)notices.tick();}
    @Override public boolean onUnbind(android.content.Intent i){State.stopIfActive("Serviço desconectado");State.connected=false;State.persistStructuralIfEnded(this);if(instance==this)instance=null;if(notices!=null)notices.tick();h.removeCallbacks(pulse);return super.onUnbind(i);}
    @Override public void onDestroy(){State.stopIfActive("Serviço encerrado");State.connected=false;State.persistStructuralIfEnded(this);if(instance==this)instance=null;if(notices!=null)notices.tick();h.removeCallbacks(pulse);super.onDestroy();}
    // Legacy internal entrypoint retained for compilation only. No accessibility actions.
    static boolean clickLocalDemo(int direction){return false;}
    private static String str(CharSequence s){return s==null?"":s.toString();}
    private static final class Frame {
        int visited,visible,sensitive,demo,real,conflict,unknown,depositNodes,safeDepositNodes,standardDeposit,standardAccount;
        final List<android.graphics.Rect> accountChrome=new ArrayList<>();
        final android.graphics.Rect knownAccountHeader=new android.graphics.Rect();
        boolean accountChromeInvalid;
        boolean chart,up,down,privateOther,accountBounds=true,accountSeen,balanceSeen,projectionMenu;
        final android.graphics.Rect rootBounds=new android.graphics.Rect();
        boolean password,truncated,otherReal,assetMenu,privateSurface,editableVisible,privateResource,probeUnsafe,chartMenuTitle;
        int chartSelectors,selectorActions,upLabels,downLabels,upActions,downActions;
        int rootWindow=-1;
        final Set<String> menuAssets=new TreeSet<>(),menuModes=new TreeSet<>(),
            menuOrdinaryRows=new TreeSet<>(),menuClosedRows=new TreeSet<>(),menuCategories=new TreeSet<>();
        boolean unknownMenuAsset;
        final Set<String> probeBlocks=new TreeSet<>();
        final ControlReadout.Frame controls=new ControlReadout.Frame();
        void probeBlock(String reason){probeUnsafe=true;probeBlocks.add(reason);}
        boolean loadingBrand,loadingProgress,foreignVisible,fundsMentioned,navUnsafe;
        final Set<String> navReasons=new TreeSet<>();
        final Set<String> privateCategories=new TreeSet<>(), privacyDetails=new TreeSet<>();
        final LinkedHashMap<String,JSONObject> inventory=new LinkedHashMap<>();
        final LinkedHashMap<String,JSONObject> candidates=new LinkedHashMap<>();
        final LinkedHashMap<String,JSONObject> values=new LinkedHashMap<>();
    }
    private void inspect(){
        if(!State.active())return;
        AccessibilityNodeInfo root=null;
        try{
            root=getRootInActiveWindow();
            if(root==null||!State.target.equals(str(root.getPackageName()))||!Labels.allowed(str(root.getPackageName()))){State.missing++;if(State.marketInventory!=null)State.marketInventory.block("JANELA_ALVO_AUSENTE");if(State.chartNavigation!=null&&State.chartNavigation.missing(android.os.SystemClock.elapsedRealtime())==ChartNavigation.END)State.stop(State.chartNavigation.result);if(State.controlSurvey!=null)State.controlSurvey.block("JANELA_ALVO_AUSENTE");if(State.menuSurvey!=null)State.menuSurvey.reset();LiveVision.Session s=LiveVision.active();if(s!=null)LiveVision.blocked(s,"JANELA_ALVO_AUSENTE");ChartClickProbe p=State.chartProbe;if(p!=null&&p.step(android.os.SystemClock.elapsedRealtime(),-1,false,false,false,false,false,false,false)==ChartClickProbe.END)State.stop(p.result);return;}
            Frame f=new Frame();f.rootWindow=root.getWindowId();root.getBoundsInScreen(f.rootBounds);walk(root,0,f);
            if(f.password){if(State.chartProbe!=null){recordProbe(State.chartProbe,f);State.chartProbe.finish("CAMPO_SENHA");}LiveVision.Session s=LiveVision.active();if(s!=null)LiveVision.blocked(s,"CAMPO_SENHA");State.privateScreens++;State.ignoredSensitive+=f.sensitive;State.stop("Tela sensível: observação interrompida");return;}
            String account=Vision.combineAccount(f.demo,f.real,f.conflict,f.unknown,f.otherReal);
            if(Vision.REAL.equals(account)||Vision.CONFLICT.equals(account)){
                if(State.chartProbe!=null){f.probeBlocks.add(Vision.REAL.equals(account)?"INDICIO_REAL":"INDICIOS_CONFLITANTES");recordProbe(State.chartProbe,f);State.chartProbe.finish(Vision.REAL.equals(account)?"INDICIO_REAL":"INDICIOS_CONFLITANTES");}
                LiveVision.Session s=LiveVision.active();if(s!=null)LiveVision.blocked(s,Vision.REAL.equals(account)?"INDICIO_REAL":"INDICIOS_CONFLITANTES");
            }
            State.frame(account,f.visible,f.sensitive,f.truncated,f.inventory,f.candidates,
                State.marketInventory!=null?new LinkedHashMap<String,JSONObject>():f.values,f.assetMenu);
            if(State.marketInventory!=null&&State.active()){
                boolean compatible=root.isVisibleToUser()&&Vision.DEMO.equals(account)&&!f.truncated&&!f.foreignVisible&&
                    !f.otherReal&&!f.password&&!f.editableVisible&&!f.fundsMentioned&&!f.projectionMenu;
                State.marketInventory.observe(android.os.SystemClock.elapsedRealtime()-State.began,
                    compatible,f.assetMenu,f.menuAssets,f.menuModes,f.unknownMenuAsset,
                    f.menuOrdinaryRows,f.menuClosedRows,f.menuCategories);
            }
            if(State.controlSurvey!=null&&State.active()){
                ControlReadout survey=State.controlSurvey;
                if(!Vision.DEMO.equals(account))survey.block("PRATICA_NAO_IDENTIFICADA");
                else if(f.truncated||f.foreignVisible||f.otherReal)survey.block("CONTEXTO_INCOMPLETO_OU_CONFLITANTE");
                else if(f.assetMenu||f.projectionMenu)survey.block("MENU_VISIVEL");
                else if(!f.chart||!f.up||!f.down||!f.accountSeen||!f.balanceSeen)survey.block("CONTEXTO_GRAFICO_INCOMPLETO");
                else if(State.lastVisibleAsset.isEmpty()||State.lastVisibleMode.isEmpty()||!Selection.mode(State.modality).equals(Selection.mode(State.lastVisibleMode)))survey.block("MERCADO_UNICO_NAO_IDENTIFICADO");
                else survey.observe(f.controls,android.os.SystemClock.elapsedRealtime()-State.began);
            }
            if(State.menuSurvey!=null&&State.active()){
                if(Vision.DEMO.equals(account)&&!f.truncated&&!f.foreignVisible&&!f.otherReal&&!f.assetMenu&&!f.fundsMentioned&&f.chart&&f.accountSeen&&f.balanceSeen&&!State.lastVisibleAsset.isEmpty()&&!State.lastVisibleMode.isEmpty()&&Selection.mode(State.modality).equals(Selection.mode(State.lastVisibleMode))){
                    MenuReadout.Options[] menus=new MenuReadout.Options[MenuReadout.FAMILIES.length];
                    if(f.chartMenuTitle){
                        menus[MenuReadout.TYPE]=readChartTypes(root,f.rootWindow);
                        menus[MenuReadout.WHITE]=readMenu(root,f.rootWindow,"timerIntervalListWhite","name",ControlReadout.PERIOD);
                        menus[MenuReadout.INTERVAL]=readMenu(root,f.rootWindow,"timerIntervalList","name",ControlReadout.PERIOD);
                    }
                    menus[MenuReadout.EXPIRY]=readMenu(root,f.rootWindow,"expirations","itemExpirationTitle",ControlReadout.EXPIRY);
                    State.menuSurvey.observe(menus,android.os.SystemClock.elapsedRealtime()-State.began);
                }else State.menuSurvey.reset();
            }
            if(State.chartNavigation!=null&&State.active())navigateChart(root,f,account);
            if(State.chartProbe!=null&&State.active())probeChart(root,f,account);
        }catch(RuntimeException|JSONException e){State.stop("Leitura interrompida por erro de compatibilidade");}
        finally{if(root!=null)root.recycle();}
    }
    private void navigateChart(AccessibilityNodeInfo root,Frame f,String account){
        ChartNavigation nav=State.chartNavigation;long now=android.os.SystemClock.elapsedRealtime();
        if(nav==null||nav.done||!State.active())return;
        if(!nav.sameHandoffBounds(f.rootBounds.left,f.rootBounds.top,f.rootBounds.width(),f.rootBounds.height())){
            nav.finish("LIMITES_JANELA_ALTERADOS_APOS_ESCALA");State.stop(nav.result);return;
        }
        android.app.NotificationManager nm=getSystemService(android.app.NotificationManager.class);
        boolean notice=nm!=null&&nm.areNotificationsEnabled()&&(android.os.Build.VERSION.SDK_INT<33||checkSelfPermission("android.permission.POST_NOTIFICATIONS")==android.content.pm.PackageManager.PERMISSION_GRANTED);
        boolean practice=Vision.DEMO.equals(account);
        // The startup screen contains omitted resources. It is never eligible
        // for any action; only the bounded initial wait may continue.
        boolean noMarket=!f.accountSeen&&!f.balanceSeen&&!f.chart&&!f.up&&!f.down&&!f.assetMenu&&!f.projectionMenu&&f.chartSelectors==0&&!f.chartMenuTitle&&Vision.UNKNOWN.equals(account)&&f.demo==0&&f.real==0&&f.conflict==0;
        boolean loadingUnsafe=f.password||f.truncated||f.editableVisible||f.otherReal||f.foreignVisible||f.fundsMentioned||!f.privateCategories.isEmpty();
        if(notice&&root.isVisibleToUser()&&LiveVision.active()==null&&ChartClickProbe.knownLoading(f.loadingBrand,f.loadingProgress,f.visible,noMarket,loadingUnsafe)){
            int decision=nav.loading(now);
            if(decision==ChartNavigation.END)State.stop(nav.result);
            else State.status="Aguardando carregamento da IQ Option — nenhuma ação";
            return;
        }
        boolean safe=notice&&root.isVisibleToUser()&&f.rootBounds.width()>f.rootBounds.height()&&!f.password&&!f.truncated&&!f.foreignVisible&&!f.otherReal&&!f.editableVisible&&!f.fundsMentioned&&!f.navUnsafe&&LiveVision.active()==null;
        if(!safe){
            for(String s:f.navReasons)nav.note(s);
            if(f.editableVisible)nav.note("CAMPO_EDITAVEL_VISIVEL");
            if(f.fundsMentioned)nav.note("ROTULO_FINANCEIRO");
            if(!notice)nav.note("NOTIFICACOES_INDISPONIVEIS");
            if(!root.isVisibleToUser())nav.note("JANELA_NAO_VISIVEL");
            if(f.rootBounds.width()<=f.rootBounds.height())nav.note("ORIENTACAO_NAO_HORIZONTAL");
            if(f.truncated)nav.note("ESTRUTURA_INCOMPLETA");
            if(f.foreignVisible)nav.note("OUTRO_PACOTE_VISIVEL");
            if(f.otherReal)nav.note("INDICIO_REAL");
            if(LiveVision.active()!=null)nav.note("PROJECAO_CONCORRENTE");
        }
        boolean chartMenu=f.chartMenuTitle;
        // Never act if any unrelated menu or native expiration list is visible.
        boolean expiryMenu=visibleKnown(root,f.rootWindow,"expirations");
        boolean otherMenu=f.assetMenu||expiryMenu||(f.projectionMenu&&!chartMenu);
        boolean context=f.chart&&f.up&&f.down&&f.accountSeen&&f.balanceSeen&&nav.matchesMarket(State.lastVisibleAsset,Selection.mode(State.lastVisibleMode));
        boolean selector=safe&&practice&&context&&!otherMenu&&!chartMenu&&f.chartSelectors==1&&f.selectorActions==1&&ChartDisplayAction.uniqueClickable(root,ChartNavigation.SELECTOR,f.rootWindow,f.rootBounds);
        String selected="";boolean clickable=false,closeOverlay=false;
        if(safe&&practice&&context&&chartMenu&&!otherMenu){
            MenuReadout.Options o=readChartTypes(root,f.rootWindow);
            if(o.valid()&&o.options.equals(ChartNavigation.TYPES)&&o.selected.size()==1){
                selected=o.selected.first();
                clickable=ChartDisplayAction.uniqueClickable(root,nav.nameFor(ChartNavigation.SELECT),f.rootWindow,f.rootBounds);
                closeOverlay=f.chartSelectors==1&&ChartDisplayAction.uniqueDismiss(root,f.rootWindow,f.rootBounds,nav.desired);
            }
        }
        ChartNavigation.IntervalView interval=null;
        if(nav.periodSeconds>0&&safe&&practice&&context&&!otherMenu&&(!chartMenu||"VELAS".equals(selected)))
            interval=ChartDisplayAction.intervalView(root,f.rootWindow,f.rootBounds,nav.periodSeconds,chartMenu);
        // Independent diagnostic: never changes command eligibility or
        // interprets a scale label as the candle period.
        if(nav.periodSeconds>0&&selector&&nav.scaleReadings.size()<40){
            try{nav.recordScale(now,ChartDisplayAction.scaleReadout(root,f.rootWindow,f.rootBounds));}
            catch(RuntimeException diagnosticError){nav.recordScale(now,"LEITURA_ESCALA_INDISPONIVEL");}
        }
        int beforePhase=nav.phase;
        int command=nav.step(now,f.rootWindow,practice,safe,context,chartMenu,otherMenu,selector,selected,clickable,closeOverlay,interval);
        if(beforePhase!=ChartNavigation.WAIT_SCALE&&nav.phase==ChartNavigation.WAIT_SCALE&&!nav.done){
            try{android.widget.Toast.makeText(this,"DT: reduza somente a escala do gráfico para 1H ou 2H. Aguarde a conferência.",android.widget.Toast.LENGTH_LONG).show();}
            catch(RuntimeException ignored){}
        }
        if(command==ChartNavigation.END){State.finishChartNavigation(nav);return;}
        if(command!=ChartNavigation.WAIT){
            // Fixed chart selector/style, or strictly validated chart popup dismissal only.
            boolean accepted=ChartDisplayAction.execute(nav,command,root,f.rootWindow,f.rootBounds);
            nav.acknowledge(command,accepted,android.os.SystemClock.elapsedRealtime());
            if(nav.done){State.finishChartNavigation(nav);return;}
        }
        State.status=nav.phase==ChartNavigation.WAIT_SCALE?"Reduza manualmente a escala do gráfico para 1H ou 2H; DT aguardando mudança estável":"Comando visual: "+nav.desired+" | "+nav.accepted+" ações aceitas; conferindo interface";
    }
    private boolean visibleKnown(AccessibilityNodeInfo root,int window,String name){
        List<AccessibilityNodeInfo> nodes=root.findAccessibilityNodeInfosByViewId(State.target+":id/"+name);
        if(nodes==null)return false;
        try{for(AccessibilityNodeInfo n:nodes)if(n!=null&&State.target.equals(str(n.getPackageName()))&&n.getWindowId()==window&&n.isVisibleToUser())return true;return false;}
        finally{for(AccessibilityNodeInfo n:nodes)if(n!=null)n.recycle();}
    }
    private boolean menuNode(AccessibilityNodeInfo n,int window){
        return n!=null&&State.target.equals(str(n.getPackageName()))&&n.getWindowId()==window&&n.isVisibleToUser()&&!n.isPassword()&&!n.isEditable();
    }
    private MenuReadout.Options readChartTypes(AccessibilityNodeInfo root,int window){
        String[] ids={"zoneChart","linerChart","candleChart","barChart"},names={"AREA","LINHA","VELAS","BARRAS"};
        MenuReadout.Options o=new MenuReadout.Options();
        for(int i=0;i<ids.length;i++){
            List<AccessibilityNodeInfo> nodes=root.findAccessibilityNodeInfosByViewId(State.target+":id/"+ids[i]);
            if(nodes==null)continue;
            try{int count=0;for(AccessibilityNodeInfo n:nodes)if(menuNode(n,window)){count++;o.add(names[i],n.isSelected()||n.isCheckable()&&n.isChecked(),n.isEnabled());}if(count>1)o.invalid=true;}
            finally{for(AccessibilityNodeInfo n:nodes)if(n!=null)n.recycle();}
        }
        return o;
    }
    private MenuReadout.Options readMenu(AccessibilityNodeInfo root,int window,String container,String item,int role){
        List<AccessibilityNodeInfo> nodes=root.findAccessibilityNodeInfosByViewId(State.target+":id/"+container);
        if(nodes==null)return null;
        MenuReadout.Options o=new MenuReadout.Options();int count=0;
        try{
            for(AccessibilityNodeInfo n:nodes)if(menuNode(n,window)){
                count++;int[] visited={0};
                for(int k=0;k<n.getChildCount();k++){
                    AccessibilityNodeInfo child=n.getChild(k);if(child==null){o.invalid=true;continue;}
                    try{readMenuChildren(child,window,item,role,0,false,n.isEnabled(),visited,o);}finally{child.recycle();}
                    if(o.invalid)break;
                }
            }
            if(count>1)o.invalid=true;
            return count==0?null:o;
        }finally{for(AccessibilityNodeInfo n:nodes)if(n!=null)n.recycle();}
    }
    private void readMenuChildren(AccessibilityNodeInfo n,int window,String item,int role,int depth,boolean parentSelected,boolean parentEnabled,int[] visited,MenuReadout.Options o){
        if(o.invalid)return;
        if(depth>6||++visited[0]>120){o.invalid=true;return;}
        if(!n.isVisibleToUser())return;
        if(!menuNode(n,window)){o.invalid=true;return;}
        String id=Labels.safeId(n.getViewIdResourceName(),State.target);
        if(Vision.OMIT.equals(Vision.role(id,State.target))||Vision.ACCOUNT.equals(Vision.role(id,State.target))||Vision.BALANCE.equals(Vision.role(id,State.target))){o.invalid=true;return;}
        // No arbitrary text extraction: only the known label leaf within the exact list.
        boolean selected=parentSelected||n.isSelected()||n.isCheckable()&&n.isChecked(),enabled=parentEnabled&&n.isEnabled();
        if(id.equals(State.target+":id/"+item)&&"android.widget.TextView".equals(str(n.getClassName()))&&n.getChildCount()==0){
            o.add(ControlReadout.consistent(role,n.getText(),n.getContentDescription()),selected,enabled);return;
        }
        for(int i=0;i<n.getChildCount();i++){
            AccessibilityNodeInfo child=n.getChild(i);if(child==null){o.invalid=true;return;}
            try{readMenuChildren(child,window,item,role,depth+1,selected,enabled,visited,o);}finally{child.recycle();}
            if(o.invalid)return;
        }
    }
    // Passive structural inventory. No external action path exists.
    private static void recordProbe(ChartClickProbe p,Frame f){
        if(f.password)f.probeBlocks.add("CAMPO_SENHA");
        if(f.truncated)f.probeBlocks.add("ARVORE_INCOMPLETA");
        if(f.editableVisible)f.probeBlocks.add("EDITAVEL_VISIVEL");
        if(f.otherReal)f.probeBlocks.add("INDICIO_REAL_FORA_ROTULO");
        if(f.assetMenu)f.probeBlocks.add("LISTA_ATIVOS_ABERTA");
        p.recordStructure(f.chartSelectors,f.selectorActions,f.upLabels,f.downLabels,f.upActions,f.downActions,f.probeBlocks);
    }
    private void probeChart(AccessibilityNodeInfo root,Frame f,String account){
        ChartClickProbe p=State.chartProbe;
        if(p==null||p.done||!State.active())return;
        boolean target=ChartClickProbe.PKG.equals(State.target)&&ChartClickProbe.PKG.equals(str(root.getPackageName()))&&root.isVisibleToUser();
        boolean context=f.chart&&f.up&&f.down&&f.accountSeen&&f.balanceSeen;
        boolean noMarket=!f.accountSeen&&!f.balanceSeen&&!f.chart&&!f.up&&!f.down&&!f.assetMenu&&!f.projectionMenu&&f.chartSelectors==0&&!f.chartMenuTitle&&Vision.UNKNOWN.equals(account)&&f.demo==0&&f.real==0&&f.conflict==0;
        boolean hardUnsafe=f.password||f.truncated||f.editableVisible||f.otherReal||f.foreignVisible||f.fundsMentioned||!f.privateCategories.isEmpty();
        if(target&&ChartClickProbe.knownLoading(f.loadingBrand,f.loadingProgress,f.visible,noMarket,hardUnsafe)){
            if(p.waitLoading(android.os.SystemClock.elapsedRealtime())==ChartClickProbe.END)State.stop(p.result);
            else State.status="Aguardando carregamento (somente leitura)";
            return;
        }
        recordProbe(p,f);
        boolean unsafe=hardUnsafe||f.probeUnsafe||f.assetMenu||Vision.REAL.equals(account)||Vision.CONFLICT.equals(account);
        if(!f.chart)p.note("GRAFICO_AUSENTE");
        if(!f.up||!f.down)p.note("ROTULOS_DIRECAO_INCOMPLETOS");
        if(!f.accountSeen||!f.balanceSeen)p.note("ROTULOS_CONTA_INCOMPLETOS");
        int decision=p.step(android.os.SystemClock.elapsedRealtime(),root.getWindowId(),target,Vision.DEMO.equals(account),unsafe,context,f.chartSelectors==1&&f.selectorActions==1,f.projectionMenu,f.chartMenuTitle);
        if(decision==ChartClickProbe.END)State.stop(p.result);
        else{State.until=p.deadline();State.status="Diagnóstico somente leitura: "+p.result;}
    }
    private String captureBlock(LiveVision.Session s,AccessibilityNodeInfo root,Frame f,String account,int windowId){
        boolean target=root!=null&&root.getWindowId()==windowId&&windowId>=0&&root.isVisibleToUser()&&State.target.equals(str(root.getPackageName()))&&Labels.allowed(State.target);
        if(!target)return "JANELA_ALVO_AUSENTE";
        if(!Vision.DEMO.equals(account))return "PRATICA_NAO_IDENTIFICADA";
        if(f.password||f.editableVisible||f.otherReal||f.privateOther){String why=ChartPixels.sensitiveBlock(f.password,f.editableVisible,f.privateResource,f.otherReal);return why.isEmpty()?"TELA_SENSIVEL_OU_EDITAVEL":why;}
        if(f.truncated)return "ARVORE_INCOMPLETA";
        if(f.assetMenu)return "LISTA_ATIVOS_ABERTA";
        Set<String> assets=new HashSet<>(),modes=new HashSet<>(),visibleAssets=new HashSet<>(),visibleModes=new HashSet<>();
        for(JSONObject v:f.values.values()){
            String role=v.optString("campo"),value=v.optString("valor_exibido");
            if("ATIVO".equals(role)){visibleAssets.add(value);if(v.optBoolean("selecionado"))assets.add(value);}
            if("MODALIDADE".equals(role)){visibleModes.add(value);if(v.optBoolean("selecionado"))modes.add(value);}
        }
        String wanted=Selection.mode(s.mode);
        boolean contradiction=assets.size()>1||modes.size()>1||
            (!assets.isEmpty()&&!assets.contains(s.asset))||
            (!visibleAssets.isEmpty()&&!visibleAssets.contains(s.asset)&&assets.isEmpty())||
            (!modes.isEmpty()&&!wanted.equals(Selection.mode(Selection.unique(modes))))||
            "DIVERGENTE".equals(Selection.status(s.mode,assets,modes,visibleModes,false));
        if(contradiction)return "ATIVO_OU_MODALIDADE_DIVERGENTE";
        if(f.privateSurface){
            boolean matching=visibleAssets.contains(s.asset)&&visibleModes.size()==1&&wanted.equals(Selection.mode(Selection.unique(visibleModes)));
            boolean contextual=VisualContext.allowProjectionNavigation(s.contextConsent,true,!f.truncated&&!f.assetMenu,f.chart,f.up&&f.down,matching,f.privateOther||f.editableVisible||f.password||f.otherReal,f.accountBounds&&f.accountSeen&&f.balanceSeen,f.depositNodes,f.safeDepositNodes);
            if(!contextual)return "RECURSO_SENSIVEL_VISIVEL";
        }
        return "";
    }
    static final class ProjectionGate {
        final boolean ok,fatal;final String reason;final int width,height,window,left,top;
        ProjectionGate(boolean ok,boolean fatal,String reason,int width,int height,int window){this(ok,fatal,reason,width,height,window,0,0);}
        ProjectionGate(boolean ok,boolean fatal,String reason,int width,int height,int window,int left,int top){this.ok=ok;this.fatal=fatal;this.reason=reason;this.width=width;this.height=height;this.window=window;this.left=left;this.top=top;}
        static ProjectionGate block(String reason,boolean fatal){return new ProjectionGate(false,fatal,reason,0,0,-1);}
    }
    static boolean scaleTapAvailable(){
        if(instance==null)return false;
        android.accessibilityservice.AccessibilityServiceInfo info=instance.getServiceInfo();
        return info!=null&&(info.getCapabilities()&android.accessibilityservice.AccessibilityServiceInfo.CAPABILITY_CAN_PERFORM_GESTURES)!=0&&
            (info.flags&android.accessibilityservice.AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS)!=0;
    }
    static void attemptScaleTap(LiveVision.Session s,ProjectionGate gate,ScaleTapPlan.Target target){
        if(s==null||s.scaleTap==null||target==null)return;
        if(!scaleTapAvailable()){s.scaleTap.blocked("CAPACIDADE_GESTO_INDISPONIVEL");return;}
        ScaleTapAction.attempt(instance,s,gate,target);
    }
    static ProjectionGate checkProjection(LiveVision.Session s){
        if(instance==null||s==null||!s.projection||s!=LiveVision.active())return ProjectionGate.block("SESSAO_OU_SERVICO_ENCERRADO",true);
        return instance.projectionGate(s);
    }
    private ProjectionGate projectionGate(LiveVision.Session s){
        AccessibilityNodeInfo root=null;
        try{
            root=getRootInActiveWindow();
            if(root==null||!State.target.equals(str(root.getPackageName()))||!root.isVisibleToUser()||root.getWindowId()<0)return ProjectionGate.block("JANELA_ALVO_AUSENTE",false);
            Frame f=new Frame();f.rootWindow=root.getWindowId();root.getBoundsInScreen(f.rootBounds);walk(root,0,f);
            resolveAccountChrome(f);
            String account=Vision.combineAccount(f.demo,f.real,f.conflict,f.unknown,f.otherReal);
            if(f.password||Vision.REAL.equals(account)||Vision.CONFLICT.equals(account)||f.otherReal)return ProjectionGate.block("CONTA_OU_TELA_INCOMPATIVEL",true);
            if(s!=LiveVision.active())return ProjectionGate.block("SESSAO_ENCERRADA",true);
            if(!Vision.DEMO.equals(account))return ProjectionGate.block("PRATICA_NAO_IDENTIFICADA",false);
            if(f.projectionMenu||f.assetMenu)return ProjectionGate.block("MENU_ABERTO",false);
            if(f.standardDeposit>0)s.chromeChecks.put("DEPOSITO_PADRAO_RECONHECIDO",s.chromeChecks.getOrDefault("DEPOSITO_PADRAO_RECONHECIDO",0)+1);
            if(f.standardAccount>0)s.chromeChecks.put("SELETOR_CONTA_PADRAO_RECONHECIDO",s.chromeChecks.getOrDefault("SELETOR_CONTA_PADRAO_RECONHECIDO",0)+1);
            if(f.accountChromeInvalid)s.chromeChecks.put("SELETOR_CONTA_NAO_VALIDADO",s.chromeChecks.getOrDefault("SELETOR_CONTA_NAO_VALIDADO",0)+1);
            if(f.truncated||f.editableVisible||f.privateOther){
                LiveVision.resourceDetails(s,f.privateCategories);LiveVision.privacyDetails(s,f.privacyDetails);
                if(f.depositNodes>0)s.contextDiagnostics(f.depositNodes,f.safeDepositNodes,f.chart,f.up&&f.down,f.accountBounds&&f.accountSeen&&f.balanceSeen,f.privateOther);
                return ProjectionGate.block(f.truncated?"ARVORE_INCOMPLETA":f.editableVisible?"EDITAVEL_VISIVEL":"OUTRO_BLOQUEIO_PRIVACIDADE",false);
            }
            if(!f.chart||!f.up||!f.down||!f.accountBounds||!f.accountSeen||!f.balanceSeen)return ProjectionGate.block("CONTEXTO_GRAFICO_OU_LIMITES_INDEFINIDOS",false);
            Set<String> assets=new HashSet<>(),modes=new HashSet<>();
            for(JSONObject v:f.values.values()){
                if("ATIVO".equals(v.optString("campo")))assets.add(v.optString("valor_exibido"));
                if("MODALIDADE".equals(v.optString("campo")))modes.add(Selection.mode(v.optString("valor_exibido")));
            }
            if(!ProjectionChecks.oneMarket(assets,modes,s.asset,Selection.mode(s.mode)))return ProjectionGate.block("MERCADO_UNICO_NAO_CONFIRMADO",false);
            String blocked=captureBlock(s,root,f,account,root.getWindowId());
            if(!blocked.isEmpty()){
                LiveVision.resourceDetails(s,f.privateCategories);LiveVision.privacyDetails(s,f.privacyDetails);
                if(f.depositNodes>0)s.contextDiagnostics(f.depositNodes,f.safeDepositNodes,f.chart,f.up&&f.down,f.accountBounds&&f.accountSeen&&f.balanceSeen,f.privateOther);
                return ProjectionGate.block(blocked,false);
            }
            android.graphics.Point screen=new android.graphics.Point();
            android.view.WindowManager wm=getSystemService(android.view.WindowManager.class);
            if(wm==null)return ProjectionGate.block("DIMENSOES_TELA_INDEFINIDAS",false);
            wm.getDefaultDisplay().getRealSize(screen);
            android.graphics.Rect w=f.rootBounds;
            // No multi-window / small floating app. Reject rather than infer the shared app.
            if(screen.x<=0||screen.y<=0||w.left<0||w.top<0||w.right>screen.x||w.bottom>screen.y||w.width()<screen.x*.85||w.height()<screen.y*.85||!ProjectionChecks.dimensions(w.width(),w.height()))return ProjectionGate.block("JANELA_NAO_OCUPA_TELA",false);
            if(s.scaleOnly){
                if(!ScaleStripProjection.authorized(State.target,s.projectionLimitMs,new int[]{s.left,s.top,s.right,s.bottom})||
                    f.foreignVisible||f.fundsMentioned||f.chartSelectors!=1||f.selectorActions!=1||
                    visibleKnown(root,f.rootWindow,"expirations")||
                    !ScaleStripProjection.anchors(w.width(),w.height(),scaleAnchor(root,w,f.rootWindow,ChartNavigation.SELECTOR,true),scaleAnchor(root,w,f.rootWindow,"currentTime",false)))
                    return ProjectionGate.block("LIMITES_FAIXA_ESCALA_NAO_VALIDADOS",false);
            }
            if(s.iqStudy!=null){
                if(!IqM1Readback.authorized(State.target,s.asset,s.mode,s.interval,s.projectionLimitMs,new int[]{s.left,s.top,s.right,s.bottom})||
                    f.foreignVisible||f.fundsMentioned||f.chartMenuTitle||f.chartSelectors!=1||f.selectorActions!=1||
                    visibleKnown(root,f.rootWindow,"expirations")||
                    !ScaleStripProjection.anchors(w.width(),w.height(),scaleAnchor(root,w,f.rootWindow,ChartNavigation.SELECTOR,true),scaleAnchor(root,w,f.rootWindow,"currentTime",false)))
                    return ProjectionGate.block("CONTEXTO_IQ_M1_NAO_VALIDADO",false);
                ChartNavigation.IntervalView interval=ChartDisplayAction.intervalView(root,f.rootWindow,w,60,false);
                if(interval==null||interval.header!=60)return ProjectionGate.block("PERIODO_NATIVO_M1_NAO_VALIDADO",false);
                if(s.iqStudy.window>=0&&(s.iqStudy.window!=f.rootWindow||s.iqStudy.width!=w.width()||s.iqStudy.height!=w.height()))
                    return ProjectionGate.block("JANELA_IQ_M1_ALTERADA",true);
            }
            if(s.integratedPreparation&&s.preparationPhase==2){
                ChartNavigation nav=State.chartNavigation;
                if(nav==null||!nav.confirmedPeriod()||!nav.asset.equals(s.asset)||nav.window!=f.rootWindow||!nav.sameHandoffBounds(w.left,w.top,w.width(),w.height())||f.navUnsafe||f.chartMenuTitle)
                    return ProjectionGate.block("CONTEXTO_FINAL_PERIODO_NAO_VALIDADO",true);
                ChartNavigation.IntervalView interval=ChartDisplayAction.intervalView(root,f.rootWindow,w,s.preparationPeriod,false);
                if(interval==null||interval.header!=s.preparationPeriod)
                    return ProjectionGate.block("PERIODO_MUDOU_APOS_AJUSTE_DE_ESCALA",true);
            }
            return new ProjectionGate(true,false,"CONTEXTO_CANDIDATO",w.width(),w.height(),root.getWindowId(),w.left,w.top);
        }catch(RuntimeException|JSONException e){return ProjectionGate.block("ERRO_VALIDACAO_JANELA",true);}
        finally{if(root!=null)root.recycle();}
    }
    // Read-only boundary anchors for the explicitly consented scale strip.
    private int[] scaleAnchor(AccessibilityNodeInfo root,android.graphics.Rect window,int win,String id,boolean selector){
        List<AccessibilityNodeInfo> nodes=root.findAccessibilityNodeInfosByViewId(ChartNavigation.PACKAGE+":id/"+id);
        if(nodes==null)return null;
        try{
            int[] out=null;
            for(AccessibilityNodeInfo n:nodes){
                if(n==null||!n.isVisibleToUser())continue;
                if(out!=null||!ChartNavigation.PACKAGE.equals(str(n.getPackageName()))||n.getWindowId()!=win||
                    !n.isEnabled()||n.isPassword()||n.isEditable()||n.isSelected()||n.isClickable()!=selector)return null;
                if(!selector&&(!"android.widget.TextView".equals(str(n.getClassName()))||n.getChildCount()!=0))return null;
                android.graphics.Rect b=new android.graphics.Rect();n.getBoundsInScreen(b);
                if(b.isEmpty()||!window.contains(b))return null;
                out=new int[]{b.left-window.left,b.top-window.top,b.right-window.left,b.bottom-window.top};
            }
            return out;
        }finally{for(AccessibilityNodeInfo n:nodes)if(n!=null)n.recycle();}
    }
    // Only a precisely identified sidebar navigation container is considered.
    // Never classify a form by its clickable property alone.
    private boolean projectionNavigation(AccessibilityNodeInfo n,String name){
        if(!"left_panel_deposit".equals(name)||n.getChildCount()!=1)return false;
        AccessibilityNodeInfo parent=null,child=null;
        try{
            parent=n.getParent();child=n.getChild(0);
            if(parent==null||child==null||!State.target.equals(str(parent.getPackageName()))||!State.target.equals(str(child.getPackageName())))return false;
            String parentId=Labels.safeId(parent.getViewIdResourceName(),State.target),childId=Labels.safeId(child.getViewIdResourceName(),State.target);
            boolean safeChild=childId.equals(State.target+":id/leftPanelIcon")&&VisualContext.icon(str(child.getClassName()))&&!child.isEditable()&&!child.isPassword()&&!child.isCheckable()&&!child.isLongClickable()&&!child.isSelected()&&child.getChildCount()==0&&VisualContext.navigationLabel(child.getText(),child.getContentDescription());
            String pn=parentId.equals(State.target+":id/leftPanelList")?"leftPanelList":"";
            return ProjectionChecks.navigationContainer(name,pn,str(n.getClassName()),n.getChildCount(),safeChild);
        }finally{if(child!=null)child.recycle();if(parent!=null)parent.recycle();}
    }
    private static boolean outsideVisualCrops(LiveVision.Session s,android.graphics.Rect w,android.graphics.Rect b){
        return s!=null&&VisualContext.outsideCrop(w.left,w.top,w.right,w.bottom,b.left,b.top,b.right,b.bottom,s.left,s.top,s.right,s.bottom)&&
            (s.iqStudy==null||VisualContext.outsideCrop(w.left,w.top,w.right,w.bottom,b.left,b.top,b.right,b.bottom,31,93,83,100));
    }
    private static final class ChromeShape{
        int nodes,labels,balance,practice,selector;
    }
    private boolean inspectChrome(AccessibilityNodeInfo n,Frame f,LiveVision.Session s,boolean deposit,int depth,ChromeShape shape){
        if(n==null||depth>2||++shape.nodes>(deposit?5:7)||!State.target.equals(str(n.getPackageName()))||n.getWindowId()!=f.rootWindow||!n.isVisibleToUser()||
            !HeaderChrome.headerClass(str(n.getClassName()))||!HeaderChrome.staticState(n.isEnabled(),n.isSelected(),n.isCheckable(),n.isLongClickable(),n.isEditable(),n.isPassword(),n.isScrollable())||
            n.getChildCount()>3||(deposit&&depth>0&&n.isClickable()))return false;
        android.graphics.Rect b=new android.graphics.Rect();n.getBoundsInScreen(b);android.graphics.Rect w=f.rootBounds;
        if(!HeaderChrome.headerBounds(deposit,w.width(),w.height(),b.left-w.left,b.top-w.top,b.right-w.left,b.bottom-w.top)||
            (s!=null&&!outsideVisualCrops(s,w,b)))return false;
        String rawId=n.getViewIdResourceName(),id=Labels.safeId(rawId,State.target),name=id.isEmpty()?"":id.substring(id.indexOf(":id/")+4),role=Vision.role(id,State.target);
        if(rawId!=null&&!rawId.isEmpty()&&id.isEmpty())return false;
        if(!HeaderChrome.benignName(name))return false;
        Set<String> categories=ChartPixels.sensitiveResourceCategories(name,n.isClickable());
        if(deposit){
            if(Vision.ACCOUNT.equals(role)||Vision.BALANCE.equals(role))return false;
            for(String category:categories)if(!category.startsWith("DEPOSITO_"))return false;
            if(Vision.OMIT.equals(role)&&!HeaderChrome.depositName(name))return false;
            if(!HeaderChrome.depositLabels(n.getText(),n.getContentDescription()))return false;
            if(HeaderChrome.depositLabel(n.getText())||HeaderChrome.depositLabel(n.getContentDescription()))shape.labels++;
        }else{
            if(!categories.isEmpty()||name.toLowerCase(Locale.ROOT).contains("deposit"))return false;
            if(Vision.BALANCE.equals(role)){
                if(n.getChildCount()!=0||n.isClickable())return false;
                shape.balance++; // Do not read the balance's text or description.
            }else if(Vision.ACCOUNT.equals(role)){
                if(n.getChildCount()!=0||n.isClickable()||!Vision.DEMO.equals(Vision.account(n.getText(),n.getContentDescription())))return false;
                shape.practice++;
            }else{
                if(Vision.OMIT.equals(role)&&!HeaderChrome.accountName(name))return false;
                if(!HeaderChrome.selectorLabels(n.getText(),n.getContentDescription()))return false;
                if(HeaderChrome.selectorLabel(n.getText())||HeaderChrome.selectorLabel(n.getContentDescription()))shape.selector++;
                if(depth>0&&n.isClickable()&&!HeaderChrome.selectorName(name)&&!HeaderChrome.selectorLabel(n.getContentDescription())&&!HeaderChrome.selectorLabel(n.getText()))return false;
            }
        }
        for(int i=0;i<n.getChildCount();i++){
            AccessibilityNodeInfo child=n.getChild(i);
            if(child==null)return false;
            try{android.graphics.Rect cb=new android.graphics.Rect();child.getBoundsInScreen(cb);
                if(!b.contains(cb)||!inspectChrome(child,f,s,deposit,depth+1,shape))return false;
            }finally{child.recycle();}
        }
        return true;
    }
    private void resolveAccountChrome(Frame f){
        if(f.accountChrome.isEmpty())return;
        android.graphics.Rect w=f.rootBounds,a=f.knownAccountHeader;
        if(f.accountChrome.size()>2||!f.accountSeen||!f.balanceSeen||!f.accountBounds||a.isEmpty()){
            f.accountChromeInvalid=true;
        }else for(android.graphics.Rect b:f.accountChrome){
            if(!HeaderChrome.adjacentAccount(w.width(),w.height(),b.left-w.left,b.top-w.top,b.right-w.left,b.bottom-w.top,a.left-w.left,a.top-w.top,a.right-w.left,a.bottom-w.top)){f.accountChromeInvalid=true;break;}
        }
        if(f.accountChromeInvalid){f.privateOther=true;f.privacyDetails.add("SELETOR_CONTA_NAO_VALIDADO");}
        else{f.standardAccount=f.accountChrome.size();f.privacyDetails.add("SELETOR_CONTA_PADRAO_FORA_RECORTE");}
    }
    private void walk(AccessibilityNodeInfo n,int depth,Frame f) throws JSONException{
        walk(n,depth,f,false,false);
    }
    private void walk(AccessibilityNodeInfo n,int depth,Frame f,boolean insideAssets,boolean insideCategories) throws JSONException{
        if(f.password||!State.active())return;
        boolean withinAssets=insideAssets,withinCategories=insideCategories;
        if(depth>35||f.visited>=600){f.truncated=true;return;}
        f.visited++;
        if(!State.target.equals(str(n.getPackageName()))){if(n.isVisibleToUser()){f.privateOther=true;f.privacyDetails.add("NO_VISIVEL_OUTRO_PACOTE");f.probeBlock("NO_VISIVEL_OUTRO_PACOTE");f.foreignVisible=true;}return;}
        if(n.isPassword()){f.sensitive++;f.password=true;return;}
        if(n.isEditable()){f.sensitive++;if(n.isVisibleToUser()){f.privateSurface=true;f.editableVisible=true;if(State.controlSurvey!=null)f.controls.add(ControlReadout.role(n.getViewIdResourceName(),State.target),true,false,"");}return;}
        if(n.isVisibleToUser()){
            f.visible++;
            String id=Labels.safeId(n.getViewIdResourceName(),State.target);
            String role=Vision.role(id,State.target);
            if((State.chartProbe!=null||State.chartNavigation!=null)&&!n.isClickable()&&!n.isEditable()){
                if((ChartClickProbe.PKG+":id/mclarenPartner").equals(id))f.loadingBrand=true;
                if((ChartClickProbe.PKG+":id/mclarenProgress").equals(id))f.loadingProgress=true;
            }
            if(!id.isEmpty()){
                Set<String> categories=ChartPixels.sensitiveResourceCategories(id.substring(id.indexOf(":id/")+4),n.isClickable());
                if(!categories.isEmpty()){
                    if(State.chartNavigation!=null){
                        String name=id.substring(id.indexOf(":id/")+4);
                        boolean staticDeposit=false;
                        if(categories.size()==1&&categories.contains("DEPOSITO_CLICAVEL")){
                            ChromeShape shape=new ChromeShape();
                            staticDeposit=HeaderChrome.depositName(name)&&HeaderChrome.depositAccepted(name,inspectChrome(n,f,null,true,0,shape),shape.labels,shape.nodes);
                            if(staticDeposit){
                                f.sensitive+=shape.nodes;f.visited+=shape.nodes-1;f.visible+=shape.nodes-1;
                                if(f.visited>600)f.truncated=true;
                                return; // Ignore compact verified deposit header. Never click or export it.
                            }
                        }
                        f.navUnsafe=true;f.navReasons.add("RECURSO_SENSIVEL_FORA_CABECALHO_VALIDADO");
                    }
                    if(State.chartProbe!=null||!(categories.size()==1&&categories.contains("DEPOSITO_CLICAVEL")))for(String category:categories)f.probeBlock("CATEGORIA_"+category);
                    f.privateSurface=true;f.privateResource=true;f.privateCategories.addAll(categories);
                    if(categories.size()==1&&categories.contains("DEPOSITO_CLICAVEL")){
                        f.depositNodes++;
                        LiveVision.Session s=LiveVision.active();
                        android.graphics.Rect bounds=new android.graphics.Rect();n.getBoundsInScreen(bounds);
                        android.graphics.Rect window=f.rootBounds;
                        String name=id.substring(id.indexOf(":id/")+4);
                        boolean icon=VisualContext.navigationId(name)&&VisualContext.icon(str(n.getClassName()))&&n.getChildCount()==0;
                        boolean container=s!=null&&s.projection&&projectionNavigation(n,name);
                        boolean header=s!=null&&s.projection&&n.getChildCount()==0&&VisualContext.headerNavigation(name,str(n.getClassName()),n.getText(),n.getContentDescription(),window.width(),window.height(),bounds.left-window.left,bounds.top-window.top,bounds.right-window.left,bounds.bottom-window.top);
                        boolean staticNavigation=(icon||container)&&VisualContext.navigationLabel(n.getText(),n.getContentDescription())&&VisualContext.smallIcon(window.width(),window.height(),bounds.width(),bounds.height());
                        boolean consent=s!=null&&s.projection&&s.contextConsent;
                        boolean recognized=staticNavigation||header;
                        boolean stateSafe=n.isEnabled()&&!n.isSelected()&&!n.isCheckable()&&!n.isLongClickable();
                        boolean outside=outsideVisualCrops(s,window,bounds);
                        boolean safe=consent&&recognized&&stateSafe&&outside;
                        // Semantic fallback for a version-specific deposit resource name:
                        // exact deposit label, compact upper-right geometry, and an entirely static subtree.
                        if(consent&&stateSafe&&outside&&HeaderChrome.depositName(name)&&State.chartProbe==null&&depth<=33){
                            ChromeShape shape=new ChromeShape();
                            if(HeaderChrome.depositAccepted(name,inspectChrome(n,f,s,true,0,shape),shape.labels,shape.nodes)){
                                f.safeDepositNodes++;f.standardDeposit++;f.sensitive+=shape.nodes;f.visited+=shape.nodes-1;f.visible+=shape.nodes-1;
                                if(f.visited>600)f.truncated=true;
                                // Every descendant was inspected and is outside the crop. Do not export it or reclassify its fixed label as a funds screen.
                                f.privacyDetails.add("DEPOSITO_PADRAO_FORA_RECORTE");return;
                            }
                        }
                        if(safe){f.safeDepositNodes++;f.standardDeposit++;}
                        else{
                            f.privateOther=true;
                            f.privacyDetails.add("DEPOSITO_NAO_VALIDADO");
                            f.privacyDetails.addAll(VisualContext.navigationFailures(consent,recognized,stateSafe,outside));
                            if(!recognized){
                                if(!VisualContext.navigationId(name))f.privacyDetails.add("ID_NAVEGACAO_NAO_RECONHECIDO");
                                if(!icon)f.privacyDetails.add("ICONE_NAO_COMPATIVEL");
                                if(!container)f.privacyDetails.add("CONTAINER_NAO_COMPATIVEL");
                                if(!header)f.privacyDetails.add("CABECALHO_NAO_COMPATIVEL");
                                if(!VisualContext.navigationLabel(n.getText(),n.getContentDescription()))f.privacyDetails.add("ROTULO_ICONE_NAO_COMPATIVEL");
                                if(!VisualContext.smallIcon(window.width(),window.height(),bounds.width(),bounds.height()))f.privacyDetails.add("TAMANHO_ICONE_NAO_COMPATIVEL");
                            }
                        }
                    }else{f.privateOther=true;f.privacyDetails.add("OUTRO_RECURSO_PRIVADO");}
                }else if(Vision.OMIT.equals(role)){
                    if(State.chartNavigation!=null){
                        String name=id.substring(id.indexOf(":id/")+4);
                        ChromeShape shape=new ChromeShape();
                        boolean header=HeaderChrome.accountName(name)&&HeaderChrome.accountAccepted(name,inspectChrome(n,f,null,false,0,shape),shape.nodes,shape.balance,shape.practice,shape.selector,n.isClickable());
                        if(!header){f.navUnsafe=true;f.navReasons.add("RECURSO_PRIVADO_NAO_CLASSIFICADO");f.navReasons.add(ChartClickProbe.omissionFamily(id));}
                    }
                    LiveVision.Session live=LiveVision.active();
                    boolean standard=false;
                    String name=id.substring(id.indexOf(":id/")+4);
                    if(live!=null&&live.projection&&live.contextConsent&&State.chartProbe==null&&HeaderChrome.accountName(name)){
                        ChromeShape shape=new ChromeShape();
                        if(HeaderChrome.accountAccepted(name,inspectChrome(n,f,live,false,0,shape),shape.nodes,shape.balance,shape.practice,shape.selector,n.isClickable())){
                            android.graphics.Rect bounds=new android.graphics.Rect();n.getBoundsInScreen(bounds);
                            if(f.accountChrome.size()<3){f.accountChrome.add(bounds);standard=true;}
                        }
                    }
                    if(!standard){
                    if(live!=null&&live.projection&&HeaderChrome.accountName(name))f.accountChromeInvalid=true;
                    f.privateOther=true;
                    f.privacyDetails.add("RECURSO_OMITIDO_NAO_CLASSIFICADO");f.probeBlock("RECURSO_OMITIDO_NAO_CLASSIFICADO");
                    // Fixed category only; never record omitted resource names, text or coordinates.
                    String family=ChartClickProbe.omissionFamily(id);
                    f.privacyDetails.add(family);
                    LiveVision.Session visual=LiveVision.active();
                    if(visual!=null&&visual.projection){
                        android.graphics.Rect bounds=new android.graphics.Rect();n.getBoundsInScreen(bounds);
                        android.graphics.Rect w=f.rootBounds;
                        f.privacyDetails.add(VisualContext.outsideCrop(w.left,w.top,w.right,w.bottom,bounds.left,bounds.top,bounds.right,bounds.bottom,visual.left,visual.top,visual.right,visual.bottom)?"RECURSO_OMITIDO_FORA_RECORTE":"RECURSO_OMITIDO_POSICAO_NAO_VALIDADA");
                    }
                    if(State.chartProbe!=null)f.probeBlock(family);
                    }
                }
            }
            if("LISTA_ATIVOS".equals(role)){
                f.assetMenu=true;
                if(State.marketInventory!=null){
                    if((IqMarketInventory.PREFIX+"assetsList").equals(id))withinAssets=true;
                    if((IqMarketInventory.PREFIX+"categoriesList").equals(id))withinCategories=true;
                }
            }
            if(ChartClickProbe.BUTTON.equals(id)){f.chartSelectors++;if(ChartClickProbe.exactControl(str(n.getPackageName()),id,f.rootWindow,n.getWindowId(),true,n.isEnabled(),n.isClickable(),n.isSelected(),n.isEditable(),n.isPassword(),n.isCheckable(),n.getActionList().contains(AccessibilityNodeInfo.AccessibilityAction.ACTION_CLICK)))f.selectorActions++;}
            if(ChartClickProbe.TITLE.equals(id))f.chartMenuTitle=true;
            if(id.equals(State.target+":id/chartTypeTitle")||id.equals(State.target+":id/timerIntervalList")||id.equals(State.target+":id/timerIntervalListWhite")||id.equals(State.target+":id/buttonChartType")&&n.isSelected())f.projectionMenu=true;
            if("GRAFICO".equals(role))f.chart=true;
            if(Vision.ACCOUNT.equals(role)||Vision.BALANCE.equals(role)){
                if(Vision.ACCOUNT.equals(role))f.accountSeen=true;else f.balanceSeen=true;
                LiveVision.Session s=LiveVision.active();
                if(s!=null){
                    android.graphics.Rect b=new android.graphics.Rect();n.getBoundsInScreen(b);android.graphics.Rect w=f.rootBounds;
                    f.knownAccountHeader.union(b);
                    if(!outsideVisualCrops(s,w,b))f.accountBounds=false;
                }
            }
            String kind=Vision.classKind(n.getClassName());
            if(!Vision.OMIT.equals(role)){
                JSONObject item=new JSONObject();
                item.put("id_recurso",id);item.put("classe",kind);item.put("campo_candidato",role);
                item.put("clicavel",n.isClickable());item.put("habilitado",n.isEnabled());
                item.put("selecionado",n.isSelected());item.put("marcavel",n.isCheckable());
                item.put("marcado",n.isCheckable()&&n.isChecked());
                String key=item.toString();
                f.inventory.put(key,item);
                if(!Vision.BALANCE.equals(role)){
                    CharSequence t=n.getText(),d=n.getContentDescription();
                    if(Vision.ACCOUNT.equals(role)){
                        String a=Vision.account(t,d);
                        if(Vision.DEMO.equals(a))f.demo++;
                        else if(Vision.REAL.equals(a))f.real++;
                        else if(Vision.CONFLICT.equals(a))f.conflict++;
                        else f.unknown++;
                    }
                    Set<String> tags=Labels.tags(t);tags.addAll(Labels.tags(d));
                    if(tags.contains("REAL_MENCIONADA")&&!Vision.ACCOUNT.equals(role))f.otherReal=true;
                    if(tags.contains("COMPRA_OU_ALTA")||"CONTROLE_ALTA".equals(role))f.up=true;
                    if(tags.contains("VENDA_OU_BAIXA")||"CONTROLE_BAIXA".equals(role))f.down=true;
                    if(tags.contains("FUNDS_MENCIONADOS")){f.privateOther=true;f.privacyDetails.add("ROTULO_FUNDOS");f.probeBlock("ROTULO_FUNDOS");f.fundsMentioned=true;}
                    if(State.controlSurvey!=null&&!Vision.ACCOUNT.equals(role)){
                        int field=ControlReadout.role(id,State.target);
                        if(field<0)field=ControlReadout.direction(t,d);
                        if(field>=0){
                            boolean action=n.isEnabled()&&n.isClickable()&&n.getWindowId()==f.rootWindow&&n.getActionList().contains(AccessibilityNodeInfo.AccessibilityAction.ACTION_CLICK);
                            f.controls.add(field,false,action,ControlReadout.consistent(field,t,d));
                        }
                    }
                    if(State.chartProbe!=null){
                        boolean upLabel=tags.contains("COMPRA_OU_ALTA")||"CONTROLE_ALTA".equals(role),downLabel=tags.contains("VENDA_OU_BAIXA")||"CONTROLE_BAIXA".equals(role);
                        if(upLabel)f.upLabels++;if(downLabel)f.downLabels++;
                        // Count only direct node affordances, not clickable ancestors. No node or coordinate is exported or acted on.
                        if(ChartClickProbe.labelAction(true,n.isEnabled(),n.isClickable(),n.getActionList().contains(AccessibilityNodeInfo.AccessibilityAction.ACTION_CLICK),n.isEditable(),n.isPassword(),upLabel,downLabel)){
                            if(upLabel)f.upActions++;else f.downActions++;
                        }
                    }
                    if(!tags.isEmpty()||!Vision.OTHER.equals(role)||"SUPERFICIE".equals(kind)||"WEBVIEW".equals(kind)){
                        JSONObject c=new JSONObject(item.toString());
                        c.put("rotulos",new JSONArray(tags));f.candidates.put(c.toString(),c);
                    }
                    if(State.marketInventory!=null&&n.getWindowId()==f.rootWindow){
                        String category=IqMarketInventory.selectedCategory(id,withinCategories,n.isSelected());
                        if(!category.isEmpty())f.menuCategories.add(category);
                        int nameField=IqMarketInventory.nameField(id,withinAssets,
                            "TEXTO".equals(kind)&&n.getChildCount()==0&&!n.isClickable());
                        if(nameField!=IqMarketInventory.NONE){
                            String label=Vision.consistentValue("ATIVO",t,d);
                            if(label.isEmpty())f.unknownMenuAsset=true;
                            else{
                                f.menuAssets.add(label);
                                if(nameField==IqMarketInventory.ORDINARY_ROW)f.menuOrdinaryRows.add(label);
                                else f.menuClosedRows.add(label);
                            }
                        }else if(withinAssets&&((IqMarketInventory.PREFIX+"optionItemName").equals(id)||
                            (IqMarketInventory.PREFIX+"optionClosedItemName").equals(id)))f.unknownMenuAsset=true;
                    }
                    if(Vision.valueRole(role)){
                        String value=Vision.consistentValue(role,t,d);
                        if(State.marketInventory!=null&&withinAssets){
                            if("ATIVO".equals(role)){
                                if(!value.isEmpty())f.menuAssets.add(value);
                                else f.unknownMenuAsset=true;
                            }
                            if("MODALIDADE".equals(role)&&!value.isEmpty())f.menuModes.add(value);
                        }
                        if(!value.isEmpty()){
                            JSONObject v=new JSONObject();v.put("campo",role);v.put("id_recurso",id);
                            v.put("valor_exibido",value);v.put("selecionado",n.isSelected());v.put("verificado",false);
                            f.values.put(v.toString(),v);
                        }
                    }
                }
            }else f.sensitive++;
        }
        for(int k=0;k<n.getChildCount();k++){
            if(f.password||!State.active())break;
            if(f.visited>=600){f.truncated=true;break;}
            AccessibilityNodeInfo child=n.getChild(k);if(child==null)continue;
            try{walk(child,depth+1,f,withinAssets,withinCategories);}finally{child.recycle();}
        }
    }
}
