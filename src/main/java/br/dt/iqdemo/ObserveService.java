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
    private final Runnable pulse=new Runnable(){public void run(){if(State.active())inspect();if(notices!=null)notices.tick();h.postDelayed(this,750);}};
    @Override protected void onServiceConnected(){super.onServiceConnected();State.connected=true;notices=new ProgressNotice(this);h.removeCallbacks(pulse);h.post(pulse);}
    @Override public void onAccessibilityEvent(AccessibilityEvent e){/* No actions. Explicitly authorized polling only. */}
    @Override public void onInterrupt(){State.stopIfActive("Serviço interrompido");if(notices!=null)notices.tick();}
    @Override public boolean onUnbind(android.content.Intent i){State.stopIfActive("Serviço desconectado");State.connected=false;if(notices!=null)notices.tick();h.removeCallbacks(pulse);return super.onUnbind(i);}
    @Override public void onDestroy(){State.stopIfActive("Serviço encerrado");State.connected=false;if(notices!=null)notices.tick();h.removeCallbacks(pulse);super.onDestroy();}
    private static String str(CharSequence s){return s==null?"":s.toString();}
    private static final class Frame {
        int visited,visible,sensitive,demo,real,conflict,unknown;
        boolean password,truncated,otherReal,assetMenu;
        final LinkedHashMap<String,JSONObject> inventory=new LinkedHashMap<>();
        final LinkedHashMap<String,JSONObject> candidates=new LinkedHashMap<>();
        final LinkedHashMap<String,JSONObject> values=new LinkedHashMap<>();
    }
    private void inspect(){
        if(!State.active())return;
        AccessibilityNodeInfo root=null;
        try{
            root=getRootInActiveWindow();
            if(root==null||!State.target.equals(str(root.getPackageName()))||!Labels.allowed(str(root.getPackageName()))){State.missing++;return;}
            Frame f=new Frame();walk(root,0,f);
            if(f.password){State.privateScreens++;State.ignoredSensitive+=f.sensitive;State.stop("Tela sensível: observação interrompida");return;}
            String account=Vision.combineAccount(f.demo,f.real,f.conflict,f.unknown,f.otherReal);
            State.frame(account,f.visible,f.sensitive,f.truncated,f.inventory,f.candidates,f.values,f.assetMenu);
        }catch(RuntimeException|JSONException e){State.stop("Leitura interrompida por erro de compatibilidade");}
        finally{if(root!=null)root.recycle();}
    }
    private void walk(AccessibilityNodeInfo n,int depth,Frame f) throws JSONException{
        if(f.password||!State.active())return;
        if(depth>35||f.visited>=600){f.truncated=true;return;}
        f.visited++;
        if(!State.target.equals(str(n.getPackageName())))return;
        if(n.isPassword()){f.sensitive++;f.password=true;return;}
        if(n.isEditable()){f.sensitive++;return;}
        if(n.isVisibleToUser()){
            f.visible++;
            String id=Labels.safeId(n.getViewIdResourceName(),State.target);
            String role=Vision.role(id,State.target);
            if("LISTA_ATIVOS".equals(role))f.assetMenu=true;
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
