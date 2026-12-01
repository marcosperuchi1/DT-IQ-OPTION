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
    private final Runnable pulse=new Runnable(){public void run(){if(State.active())inspect();if(notices!=null)notices.tick();h.postDelayed(this,750);}};
    @Override protected void onServiceConnected(){super.onServiceConnected();State.connected=true;notices=new ProgressNotice(this);h.removeCallbacks(pulse);h.post(pulse);}
    @Override public void onAccessibilityEvent(AccessibilityEvent e){/* No actions. Explicitly authorized polling only. */}
    @Override public void onInterrupt(){State.stopIfActive("Serviço interrompido");if(notices!=null)notices.tick();}
    @Override public boolean onUnbind(android.content.Intent i){State.stopIfActive("Serviço desconectado");State.connected=false;if(notices!=null)notices.tick();h.removeCallbacks(pulse);return super.onUnbind(i);}
    @Override public void onDestroy(){State.stopIfActive("Serviço encerrado");State.connected=false;if(notices!=null)notices.tick();h.removeCallbacks(pulse);super.onDestroy();}
    private static String str(CharSequence s){return s==null?"":s.toString();}
    private static final class Frame {
        int visited,visible,sensitive,demo,real,conflict,unknown,depositNodes,safeDepositNodes;
        boolean chart,up,down,privateOther,accountBounds=true,accountSeen,balanceSeen;
        final android.graphics.Rect rootBounds=new android.graphics.Rect();
        boolean password,truncated,otherReal,assetMenu,privateSurface,editableVisible,privateResource;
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
            if(root==null||!State.target.equals(str(root.getPackageName()))||!Labels.allowed(str(root.getPackageName()))){State.missing++;LiveVision.Session s=LiveVision.active();if(s!=null)LiveVision.blocked(s,"JANELA_ALVO_AUSENTE");return;}
            Frame f=new Frame();root.getBoundsInScreen(f.rootBounds);walk(root,0,f);
            if(f.password){LiveVision.Session s=LiveVision.active();if(s!=null)LiveVision.blocked(s,"CAMPO_SENHA");State.privateScreens++;State.ignoredSensitive+=f.sensitive;State.stop("Tela sensível: observação interrompida");return;}
            String account=Vision.combineAccount(f.demo,f.real,f.conflict,f.unknown,f.otherReal);
            if(Vision.REAL.equals(account)||Vision.CONFLICT.equals(account)){
                LiveVision.Session s=LiveVision.active();if(s!=null)LiveVision.blocked(s,Vision.REAL.equals(account)?"INDICIO_REAL":"INDICIOS_CONFLITANTES");
            }
            State.frame(account,f.visible,f.sensitive,f.truncated,f.inventory,f.candidates,f.values,f.assetMenu);
            maybeCapture(root,f,account);
        }catch(RuntimeException|JSONException e){State.stop("Leitura interrompida por erro de compatibilidade");}
        finally{if(root!=null)root.recycle();}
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
        if(s==null||capturePending||!LiveVision.due(s))return;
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
    private void walk(AccessibilityNodeInfo n,int depth,Frame f) throws JSONException{
        if(f.password||!State.active())return;
        if(depth>35||f.visited>=600){f.truncated=true;return;}
        f.visited++;
        if(!State.target.equals(str(n.getPackageName()))){if(n.isVisibleToUser())f.privateOther=true;return;}
        if(n.isPassword()){f.sensitive++;f.password=true;return;}
        if(n.isEditable()){f.sensitive++;if(n.isVisibleToUser()){f.privateSurface=true;f.editableVisible=true;}return;}
        if(n.isVisibleToUser()){
            f.visible++;
            String id=Labels.safeId(n.getViewIdResourceName(),State.target);
            String role=Vision.role(id,State.target);
            if(!id.isEmpty()){
                Set<String> categories=ChartPixels.sensitiveResourceCategories(id.substring(id.indexOf(":id/")+4),n.isClickable());
                if(!categories.isEmpty()){
                    f.privateSurface=true;f.privateResource=true;f.privateCategories.addAll(categories);
                    if(categories.size()==1&&categories.contains("DEPOSITO_CLICAVEL")){
                        f.depositNodes++;
                        LiveVision.Session s=LiveVision.active();
                        android.graphics.Rect bounds=new android.graphics.Rect();n.getBoundsInScreen(bounds);
                        android.graphics.Rect window=f.rootBounds;
                        String name=id.substring(id.indexOf(":id/")+4);
                        boolean safe=s!=null&&s.contextConsent&&VisualContext.navigationId(name)&&VisualContext.icon(str(n.getClassName()))&&n.isEnabled()&&n.getChildCount()==0&&!n.isSelected()&&!n.isCheckable()&&!n.isLongClickable()&&VisualContext.navigationLabel(n.getText(),n.getContentDescription())&&VisualContext.smallIcon(window.width(),window.height(),bounds.width(),bounds.height())&&VisualContext.outsideCrop(window.left,window.top,window.right,window.bottom,bounds.left,bounds.top,bounds.right,bounds.bottom,s.left,s.top,s.right,s.bottom);
                        if(safe)f.safeDepositNodes++;else f.privateOther=true;
                    }else f.privateOther=true;
                }else if(Vision.OMIT.equals(role))f.privateOther=true;
            }
            if("LISTA_ATIVOS".equals(role))f.assetMenu=true;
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
                    if(tags.contains("FUNDS_MENCIONADOS"))f.privateOther=true;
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
