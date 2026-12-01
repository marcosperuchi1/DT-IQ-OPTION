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
    private boolean capturePending;
    private static ObserveService instance;
    private final Runnable pulse=new Runnable(){public void run(){if(State.active())inspect();if(notices!=null)notices.tick();h.postDelayed(this,750);}};
    @Override protected void onServiceConnected(){super.onServiceConnected();instance=this;State.connected=true;notices=new ProgressNotice(this);h.removeCallbacks(pulse);h.post(pulse);}
    @Override public void onAccessibilityEvent(AccessibilityEvent e){/* No actions. Explicitly authorized polling only. */}
    @Override public void onInterrupt(){State.stopIfActive("Serviço interrompido");if(notices!=null)notices.tick();}
    @Override public boolean onUnbind(android.content.Intent i){State.stopIfActive("Serviço desconectado");State.connected=false;if(instance==this)instance=null;if(notices!=null)notices.tick();h.removeCallbacks(pulse);return super.onUnbind(i);}
    @Override public void onDestroy(){State.stopIfActive("Serviço encerrado");State.connected=false;if(instance==this)instance=null;if(notices!=null)notices.tick();h.removeCallbacks(pulse);super.onDestroy();}
    // Local trading simulator action path. IDs and package are constants belonging to DT.
    // The only action path is in DT's own app. No external click is exposed.
    static boolean clickLocalDemo(int direction){
        ObserveService service=instance;
        if(service==null||!ShortDemoActivity.expectedLocalClick(direction)||State.active())return false;
        AccessibilityNodeInfo root=null;
        List<AccessibilityNodeInfo> markers=Collections.emptyList(),buttons=Collections.emptyList();
        final String pkg="br.dt.iqdemo";
        final String id=pkg+":id/"+(direction==1?"dt_local_demo_buy":"dt_local_demo_sell");
        try{
            root=service.getRootInActiveWindow();
            if(root==null||!pkg.equals(str(root.getPackageName()))||!root.isVisibleToUser()||root.getWindowId()<0)return false;
            markers=root.findAccessibilityNodeInfosByViewId(pkg+":id/dt_local_demo_marker");
            buttons=root.findAccessibilityNodeInfosByViewId(id);
            boolean marker=markers!=null&&markers.size()==1&&pkg.equals(str(markers.get(0).getPackageName()))&&markers.get(0).getWindowId()==root.getWindowId()&&markers.get(0).isVisibleToUser();
            boolean unique=buttons!=null&&buttons.size()==1;if(!unique)return false;
            AccessibilityNodeInfo b=buttons.get(0);
            boolean valid=pkg.equals(str(b.getPackageName()))&&id.equals(b.getViewIdResourceName())&&b.getWindowId()==root.getWindowId()&&b.isVisibleToUser()&&b.isEnabled()&&b.isClickable()&&!b.isEditable()&&!b.isPassword()&&"android.widget.Button".equals(str(b.getClassName()))&&b.getActionList().contains(AccessibilityNodeInfo.AccessibilityAction.ACTION_CLICK);
            if(!ShortDemo.clickAllowed(true,ShortDemoActivity.expectedLocalClick(direction),true,marker,unique,valid,direction,direction))return false;
            return b.performAction(AccessibilityNodeInfo.ACTION_CLICK);
        }catch(RuntimeException e){return false;}
        finally{if(markers!=null)for(AccessibilityNodeInfo n:markers)n.recycle();if(buttons!=null)for(AccessibilityNodeInfo n:buttons)n.recycle();if(root!=null)root.recycle();}
    }
    private static String str(CharSequence s){return s==null?"":s.toString();}
    private static final class Frame {
        int visited,visible,sensitive,demo,real,conflict,unknown,depositNodes,safeDepositNodes;
        boolean chart,up,down,privateOther,accountBounds=true,accountSeen,balanceSeen,projectionMenu;
        final android.graphics.Rect rootBounds=new android.graphics.Rect();
        boolean password,truncated,otherReal,assetMenu,privateSurface,editableVisible,privateResource,probeUnsafe,chartMenuTitle;
        int chartSelectors,selectorActions,upLabels,downLabels,upActions,downActions;
        int rootWindow=-1;
        final Set<String> probeBlocks=new TreeSet<>();
        void probeBlock(String reason){probeUnsafe=true;probeBlocks.add(reason);}
        boolean loadingBrand,loadingProgress,foreignVisible,fundsMentioned;
        final Set<String> privateCategories=new TreeSet<>();
        final LinkedHashMap<String,JSONObject> inventory=new LinkedHashMap<>();
        final LinkedHashMap<String,JSONObject> candidates=new LinkedHashMap<>();
        final LinkedHashMap<String,JSONObject> values=new LinkedHashMap<>();
    }
    private void inspect(){
        if(!State.active())return;
        AccessibilityNodeInfo root=null;
        try{
            root=getRootInActiveWindow();
            if(root==null||!State.target.equals(str(root.getPackageName()))||!Labels.allowed(str(root.getPackageName()))){State.missing++;LiveVision.Session s=LiveVision.active();if(s!=null)LiveVision.blocked(s,"JANELA_ALVO_AUSENTE");ChartClickProbe p=State.chartProbe;if(p!=null&&p.step(android.os.SystemClock.elapsedRealtime(),-1,false,false,false,false,false,false,false)==ChartClickProbe.END)State.stop(p.result);return;}
            Frame f=new Frame();f.rootWindow=root.getWindowId();root.getBoundsInScreen(f.rootBounds);walk(root,0,f);
            if(f.password){if(State.chartProbe!=null){recordProbe(State.chartProbe,f);State.chartProbe.finish("CAMPO_SENHA");}LiveVision.Session s=LiveVision.active();if(s!=null)LiveVision.blocked(s,"CAMPO_SENHA");State.privateScreens++;State.ignoredSensitive+=f.sensitive;State.stop("Tela sensível: observação interrompida");return;}
            String account=Vision.combineAccount(f.demo,f.real,f.conflict,f.unknown,f.otherReal);
            if(Vision.REAL.equals(account)||Vision.CONFLICT.equals(account)){
                if(State.chartProbe!=null){f.probeBlocks.add(Vision.REAL.equals(account)?"INDICIO_REAL":"INDICIOS_CONFLITANTES");recordProbe(State.chartProbe,f);State.chartProbe.finish(Vision.REAL.equals(account)?"INDICIO_REAL":"INDICIOS_CONFLITANTES");}
                LiveVision.Session s=LiveVision.active();if(s!=null)LiveVision.blocked(s,Vision.REAL.equals(account)?"INDICIO_REAL":"INDICIOS_CONFLITANTES");
            }
            State.frame(account,f.visible,f.sensitive,f.truncated,f.inventory,f.candidates,f.values,f.assetMenu);
            if(State.chartProbe!=null){if(State.active())probeChart(root,f,account);}else maybeCapture(root,f,account);
        }catch(RuntimeException|JSONException e){State.stop("Leitura interrompida por erro de compatibilidade");}
        finally{if(root!=null)root.recycle();}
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
            boolean contextual=VisualContext.allowNavigation(s.contextConsent,true,!f.truncated&&!f.assetMenu,f.chart,f.up&&f.down,matching,f.privateOther||f.editableVisible||f.password||f.otherReal,f.accountBounds&&f.accountSeen&&f.balanceSeen,f.depositNodes,f.safeDepositNodes);
            if(!contextual)return "RECURSO_SENSIVEL_VISIVEL";
        }
        return "";
    }
    private void maybeCapture(AccessibilityNodeInfo root,Frame f,String account){
        LiveVision.Session s=LiveVision.active();
        if(s==null||s.projection||capturePending||!LiveVision.due(s))return;
        if(android.os.Build.VERSION.SDK_INT<34){LiveVision.failure(s,-1);return;}
        final int id=root.getWindowId();
        String blocked=captureBlock(s,root,f,account,id);
        if(!blocked.isEmpty()){LiveVision.blocked(s,blocked);LiveVision.resourceDetails(s,f.privateCategories);if(f.depositNodes>0)s.contextDiagnostics(f.depositNodes,f.safeDepositNodes,f.chart,f.up&&f.down,f.accountBounds&&f.accountSeen&&f.balanceSeen,f.privateOther);return;}
        final android.graphics.Rect originalBounds=new android.graphics.Rect(f.rootBounds);
        final boolean contextual=f.privateSurface;
        if(contextual)s.contextRequests++;
        LiveVision.attempted(s);capturePending=true;
        try{
            takeScreenshotOfWindow(id,getMainExecutor(),new TakeScreenshotCallback(){
                @Override public void onSuccess(ScreenshotResult result){
                    capturePending=false;
                    android.hardware.HardwareBuffer buffer=result.getHardwareBuffer();
                    android.graphics.Bitmap hardware=null,software=null;
                    AccessibilityNodeInfo fresh=null;
                    try{
                        if(s!=LiveVision.active()){LiveVision.discarded(s,"SESSAO_ENCERRADA");return;}
                        fresh=getRootInActiveWindow();
                        if(fresh==null||fresh.getWindowId()!=id||!State.target.equals(str(fresh.getPackageName()))){LiveVision.discarded(s,"JANELA_ALTERADA");return;}
                        Frame now=new Frame();fresh.getBoundsInScreen(now.rootBounds);walk(fresh,0,now);
                        String acc=Vision.combineAccount(now.demo,now.real,now.conflict,now.unknown,now.otherReal);
                        String block=captureBlock(s,fresh,now,acc,id);
                        if(!block.isEmpty()){
                            LiveVision.discarded(s,block);
                            if(now.password||Vision.REAL.equals(acc)||Vision.CONFLICT.equals(acc))State.stop("Tela sensível ou conta incompatível; teste encerrado");
                            return;
                        }
                        if(contextual||now.privateSurface){
                            if(!contextual||!now.privateSurface||!originalBounds.equals(now.rootBounds)||buffer.getWidth()!=now.rootBounds.width()||buffer.getHeight()!=now.rootBounds.height()){
                                LiveVision.discarded(s,"CONTEXTO_OU_DIMENSOES_ALTERADOS");return;
                            }
                        }
                        if(buffer.getWidth()<96||buffer.getHeight()<80||(long)buffer.getWidth()*buffer.getHeight()>16000000L){LiveVision.discarded(s,"DIMENSOES_INCOMPATIVEIS");return;}
                        hardware=android.graphics.Bitmap.wrapHardwareBuffer(buffer,result.getColorSpace());
                        if(hardware==null){LiveVision.discarded(s,"IMAGEM_INDISPONIVEL");return;}
                        software=hardware.copy(android.graphics.Bitmap.Config.ARGB_8888,false);
                        if(software==null){LiveVision.discarded(s,"IMAGEM_INDISPONIVEL");return;}
                        int width=software.getWidth(),height=software.getHeight();
                        int x0=width*s.left/100,y0=height*s.top/100,cw=width*s.right/100-x0,ch=height*s.bottom/100-y0;
                        double scale=Math.min(1,Math.min((double)ChartPixels.MAX_W/cw,(double)ChartPixels.MAX_H/ch));
                        int w=(int)(cw*scale),h=(int)(ch*scale);
                        if(w<96||h<80){LiveVision.discarded(s,"REGIAO_PEQUENA");return;}
                        int[] pixels=new int[w*h],row=new int[cw];
                        for(int y=0;y<h;y++){
                            software.getPixels(row,0,cw,x0,y0+y*ch/h,cw,1);
                            for(int x=0;x<w;x++)pixels[y*w+x]=row[x*cw/w];
                        }
                        ChartPixels.Result geometry=ChartPixels.analyze(pixels,w,h);
                        Arrays.fill(pixels,0);Arrays.fill(row,0);
                        if(s==LiveVision.active())LiveVision.record(s,geometry,acc,State.lastSelection,java.time.Instant.now().toString());
                    }catch(RuntimeException|JSONException|OutOfMemoryError e){
                        LiveVision.discarded(s,"ERRO_PROCESSAMENTO_VISUAL");
                        if(s==LiveVision.active())State.stop("Processamento visual interrompido");
                    }finally{
                        if(fresh!=null)fresh.recycle();
                        if(software!=null)software.recycle();if(hardware!=null)hardware.recycle();
                        buffer.close();
                    }
                }
                @Override public void onFailure(int code){
                    capturePending=false;
                    if(s==LiveVision.active())LiveVision.failure(s,code);
                    else LiveVision.discarded(s,"SESSAO_ENCERRADA");
                }
            });
        }catch(RuntimeException e){
            capturePending=false;LiveVision.failure(s,-2);
        }
    }
    static final class ProjectionGate {
        final boolean ok,fatal;final String reason;final int width,height,window;
        ProjectionGate(boolean ok,boolean fatal,String reason,int width,int height,int window){this.ok=ok;this.fatal=fatal;this.reason=reason;this.width=width;this.height=height;this.window=window;}
        static ProjectionGate block(String reason,boolean fatal){return new ProjectionGate(false,fatal,reason,0,0,-1);}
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
            Frame f=new Frame();root.getBoundsInScreen(f.rootBounds);walk(root,0,f);
            String account=Vision.combineAccount(f.demo,f.real,f.conflict,f.unknown,f.otherReal);
            if(f.password||Vision.REAL.equals(account)||Vision.CONFLICT.equals(account)||f.otherReal)return ProjectionGate.block("CONTA_OU_TELA_INCOMPATIVEL",true);
            if(s!=LiveVision.active())return ProjectionGate.block("SESSAO_ENCERRADA",true);
            if(!Vision.DEMO.equals(account))return ProjectionGate.block("PRATICA_NAO_IDENTIFICADA",false);
            if(f.projectionMenu||f.assetMenu)return ProjectionGate.block("MENU_ABERTO",false);
            if(f.truncated||f.editableVisible||f.privateOther){
                LiveVision.resourceDetails(s,f.privateCategories);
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
                LiveVision.resourceDetails(s,f.privateCategories);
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
            return new ProjectionGate(true,false,"CONTEXTO_CANDIDATO",w.width(),w.height(),root.getWindowId());
        }catch(RuntimeException|JSONException e){return ProjectionGate.block("ERRO_VALIDACAO_JANELA",true);}
        finally{if(root!=null)root.recycle();}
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
    private void walk(AccessibilityNodeInfo n,int depth,Frame f) throws JSONException{
        if(f.password||!State.active())return;
        if(depth>35||f.visited>=600){f.truncated=true;return;}
        f.visited++;
        if(!State.target.equals(str(n.getPackageName()))){if(n.isVisibleToUser()){f.privateOther=true;f.probeBlock("NO_VISIVEL_OUTRO_PACOTE");f.foreignVisible=true;}return;}
        if(n.isPassword()){f.sensitive++;f.password=true;return;}
        if(n.isEditable()){f.sensitive++;if(n.isVisibleToUser()){f.privateSurface=true;f.editableVisible=true;}return;}
        if(n.isVisibleToUser()){
            f.visible++;
            String id=Labels.safeId(n.getViewIdResourceName(),State.target);
            String role=Vision.role(id,State.target);
            if(State.chartProbe!=null&&!n.isClickable()&&!n.isEditable()){
                if((ChartClickProbe.PKG+":id/mclarenPartner").equals(id))f.loadingBrand=true;
                if((ChartClickProbe.PKG+":id/mclarenProgress").equals(id))f.loadingProgress=true;
            }
            if(!id.isEmpty()){
                Set<String> categories=ChartPixels.sensitiveResourceCategories(id.substring(id.indexOf(":id/")+4),n.isClickable());
                if(!categories.isEmpty()){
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
                        boolean safe=s!=null&&s.contextConsent&&(icon||container)&&n.isEnabled()&&!n.isSelected()&&!n.isCheckable()&&!n.isLongClickable()&&VisualContext.navigationLabel(n.getText(),n.getContentDescription())&&VisualContext.smallIcon(window.width(),window.height(),bounds.width(),bounds.height())&&VisualContext.outsideCrop(window.left,window.top,window.right,window.bottom,bounds.left,bounds.top,bounds.right,bounds.bottom,s.left,s.top,s.right,s.bottom);
                        if(safe)f.safeDepositNodes++;else f.privateOther=true;
                    }else f.privateOther=true;
                }else if(Vision.OMIT.equals(role)){
                    f.privateOther=true;
                    f.probeBlock("RECURSO_OMITIDO_NAO_CLASSIFICADO");
                    if(State.chartProbe!=null)f.probeBlock(ChartClickProbe.omissionFamily(id));
                }
            }
            if("LISTA_ATIVOS".equals(role))f.assetMenu=true;
            if(ChartClickProbe.BUTTON.equals(id)){f.chartSelectors++;if(ChartClickProbe.exactControl(str(n.getPackageName()),id,f.rootWindow,n.getWindowId(),true,n.isEnabled(),n.isClickable(),n.isSelected(),n.isEditable(),n.isPassword(),n.isCheckable(),n.getActionList().contains(AccessibilityNodeInfo.AccessibilityAction.ACTION_CLICK)))f.selectorActions++;}
            if(ChartClickProbe.TITLE.equals(id))f.chartMenuTitle=true;
            if(id.equals(State.target+":id/chartTypeTitle")||id.equals(State.target+":id/timerIntervalList")||id.equals(State.target+":id/timerIntervalListWhite")||id.equals(State.target+":id/buttonChartType")&&n.isSelected())f.projectionMenu=true;
            if("GRAFICO".equals(role))f.chart=true;
            if(Vision.ACCOUNT.equals(role)||Vision.BALANCE.equals(role)){
                if(Vision.ACCOUNT.equals(role))f.accountSeen=true;else f.balanceSeen=true;
                LiveVision.Session s=LiveVision.active();
                if(s!=null){
                    android.graphics.Rect b=new android.graphics.Rect();n.getBoundsInScreen(b);android.graphics.Rect w=f.rootBounds;
                    if(!VisualContext.outsideCrop(w.left,w.top,w.right,w.bottom,b.left,b.top,b.right,b.bottom,s.left,s.top,s.right,s.bottom))f.accountBounds=false;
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
                    if(tags.contains("FUNDS_MENCIONADOS")){f.privateOther=true;f.probeBlock("ROTULO_FUNDOS");f.fundsMentioned=true;}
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
                    if(Vision.valueRole(role)){
                        String value=Vision.consistentValue(role,t,d);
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
            try{walk(child,depth+1,f);}finally{child.recycle();}
        }
    }
}
