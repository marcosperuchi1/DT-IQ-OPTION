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
    private final Runnable pulse=new Runnable(){ public void run(){ if(State.active()) inspect(); h.postDelayed(this,750); }};
    @Override protected void onServiceConnected(){ super.onServiceConnected(); State.connected=true; h.removeCallbacks(pulse); h.post(pulse); }
    @Override public void onAccessibilityEvent(AccessibilityEvent e) { /* No actions. Poll only during explicit consent. */ }
    @Override public void onInterrupt(){ State.stop("Serviço interrompido"); }
    @Override public boolean onUnbind(android.content.Intent i){ State.connected=false; State.stop("Serviço desconectado"); h.removeCallbacks(pulse); return super.onUnbind(i); }
    @Override public void onDestroy(){ State.connected=false; State.stop("Serviço encerrado"); h.removeCallbacks(pulse); super.onDestroy(); }
    private static String str(CharSequence s){return s==null?"":s.toString();}
    private void inspect(){
        if(!State.active()) return;
        AccessibilityNodeInfo root=null;
        try {
            root=getRootInActiveWindow();
            if(root==null || !State.target.equals(str(root.getPackageName())) || !Labels.allowed(str(root.getPackageName()))){State.missing++; return;}
            State.snapshots++;
            int[] seen={0,0}; walk(root,0,seen);
            State.visibleNodes=Math.max(State.visibleNodes,seen[1]);
        } catch(RuntimeException e){ State.stop("Leitura interrompida por erro de compatibilidade"); }
        finally { if(root!=null)root.recycle(); }
    }
    private void walk(AccessibilityNodeInfo n,int depth,int[] seen){
        if(depth>35 || seen[0]++>=600 || !State.active())return;
        if(!State.target.equals(str(n.getPackageName())))return;
        if(n.isPassword() || n.isEditable()){ State.ignoredSensitive++; return; }
        if(n.isVisibleToUser()) {
            seen[1]++;
            Set<String> tags=Labels.tags(n.getText()); tags.addAll(Labels.tags(n.getContentDescription()));
            if(!tags.isEmpty()){
                JSONObject j=new JSONObject();
                try{
                    j.put("rotulos",new JSONArray(tags));
                    j.put("id_recurso",Labels.safeId(n.getViewIdResourceName(),State.target));
                    j.put("clicavel",n.isClickable()); j.put("habilitado",n.isEnabled());
                    j.put("selecionado",n.isSelected()); j.put("marcavel",n.isCheckable()); j.put("marcado",n.isCheckable()&&n.isChecked());
                    State.add(j);
                }catch(JSONException e){/* No raw data retained. */}
            }
        }
        for(int k=0;k<n.getChildCount() && seen[0]<600;k++){
            AccessibilityNodeInfo child=n.getChild(k); if(child==null)continue;
            try{walk(child,depth+1,seen);}finally{child.recycle();}
        }
    }
}
