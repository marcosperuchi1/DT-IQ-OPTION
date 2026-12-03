package br.dt.iqdemo;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.Region;
import android.os.SystemClock;
import android.view.Display;
import android.view.accessibility.AccessibilityManager;
import android.view.accessibility.AccessibilityWindowInfo;
import android.content.Context;
import android.app.NotificationManager;
import java.util.List;

// Single chart-scale action, with no API for general coordinates or trades.
final class ScaleTapAction {
    static void attempt(AccessibilityService service,LiveVision.Session s,ObserveService.ProjectionGate captured,ScaleTapPlan.Target target){
        ScaleTapPlan plan=s==null?null:s.scaleTap;
        if(plan==null||target==null||plan.terminal)return;
        try{
            if(s!=LiveVision.active()||!s.scaleOnly||!s.projectionConsent||!s.projectionVisibleNow||!s.projectionResize||
                !ChartNavigation.PACKAGE.equals(State.target)||State.chartProbe!=null||
                !plan.permitsLabel(target.label,s.integratedPreparation?s.preparationPeriod:60,
                    s.integratedPreparation&&s.preparationPhase==2,s.integratedPreparation)||
                (State.chartNavigation!=null&&!(s.integratedPreparation&&s.preparationPhase==2&&State.chartNavigation.confirmedPeriod()))||
                (s.integratedPreparation&&(s.preparationPhase==1||s.initialScaleTap==null||
                    s.initialScaleTap.requests+(s.preparationPhase==2?plan.requests:0)>=2))||
                !ScaleStripProjection.authorized(State.target,s.projectionLimitMs,new int[]{s.left,s.top,s.right,s.bottom})){
                plan.blocked("AUTORIZACAO_OU_CONTEXTO_PERDIDO");return;
            }
            NotificationManager nm=service.getSystemService(NotificationManager.class);
            AccessibilityManager am=(AccessibilityManager)service.getSystemService(Context.ACCESSIBILITY_SERVICE);
            if(nm==null||!nm.areNotificationsEnabled()||am==null||am.isTouchExplorationEnabled()||
                service.getMagnificationController().getScale()!=1.0f||
                (service.getServiceInfo().getCapabilities()&AccessibilityServiceInfo.CAPABILITY_CAN_PERFORM_GESTURES)==0){
                plan.blocked("GESTO_OU_CONTEXTO_ANDROID_INDISPONIVEL");return;
            }
            ObserveService.ProjectionGate current=ObserveService.checkProjection(s);
            if(!current.ok||!captured.ok||current.window!=captured.window||current.window!=target.window||
                current.width!=captured.width||current.height!=captured.height||current.left!=captured.left||current.top!=captured.top||
                target.w!=current.width*ScaleStripProjection.R/100-current.width*ScaleStripProjection.L/100||
                target.h!=current.height*ScaleStripProjection.B/100-current.height*ScaleStripProjection.T/100||
                target.x<8||target.y<4||target.x>=target.w-8||target.y>=target.h-4){
                plan.blocked("JANELA_OU_ALVO_ALTERADO");return;
            }
            int x=current.left+current.width*ScaleStripProjection.L/100+target.x;
            int y=current.top+current.height*ScaleStripProjection.T/100+target.y;
            Rect box=new Rect(x-3,y-3,x+4,y+4);
            if(!windowClear(service,current,box)){plan.blocked("JANELA_INTERATIVA_NAO_VALIDADA");return;}
            if(s!=LiveVision.active()||!plan.reserve(target,SystemClock.elapsedRealtime())){
                plan.blocked("ALVO_EXPIRADO_OU_JA_UTILIZADO");return;
            }
            Path path=new Path();path.moveTo(x,y);
            GestureDescription gesture=new GestureDescription.Builder().setDisplayId(Display.DEFAULT_DISPLAY)
                .addStroke(new GestureDescription.StrokeDescription(path,0,65)).build();
            boolean accepted=service.dispatchGesture(gesture,new AccessibilityService.GestureResultCallback(){
                @Override public void onCompleted(GestureDescription g){if(s==LiveVision.active())plan.callback(true);}
                @Override public void onCancelled(GestureDescription g){if(s==LiveVision.active())plan.callback(false);}
            },null);
            plan.dispatchResult(accepted);
        }catch(RuntimeException e){plan.blocked("GESTO_INTERROMPIDO_ANDROID");}
    }
    private static boolean windowClear(AccessibilityService service,ObserveService.ProjectionGate gate,Rect box){
        List<AccessibilityWindowInfo> windows=service.getWindows();
        if(windows==null||windows.isEmpty())return false;
        AccessibilityWindowInfo target=null;
        Rect expected=new Rect(gate.left,gate.top,gate.left+gate.width,gate.top+gate.height);
        try{
            for(AccessibilityWindowInfo w:windows){
                if(w==null)return false;
                if(w.getId()==gate.window){if(target!=null)return false;target=w;}
            }
            if(target==null||target.getDisplayId()!=Display.DEFAULT_DISPLAY||target.getType()!=AccessibilityWindowInfo.TYPE_APPLICATION||
                !target.isActive()||!target.isFocused()||target.isInPictureInPictureMode())return false;
            Rect bounds=new Rect();target.getBoundsInScreen(bounds);
            if(!bounds.equals(expected)||!bounds.contains(box))return false;
            Region touchable=new Region();target.getRegionInScreen(touchable);
            Region missing=new Region(box);missing.op(touchable,Region.Op.DIFFERENCE);
            if(!missing.isEmpty())return false;
            for(AccessibilityWindowInfo w:windows){
                if(w==target||w.getDisplayId()!=Display.DEFAULT_DISPLAY||w.getLayer()<target.getLayer())continue;
                Region other=new Region();w.getRegionInScreen(other);
                if(other.op(new Region(box),Region.Op.INTERSECT))return false;
            }
            return true;
        }finally{for(AccessibilityWindowInfo w:windows)if(w!=null)w.recycle();}
    }
}
