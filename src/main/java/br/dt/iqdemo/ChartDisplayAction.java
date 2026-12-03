package br.dt.iqdemo;

import android.graphics.Rect;
import android.view.accessibility.AccessibilityNodeInfo;
import java.util.List;

/** The only external action site. Fixed chart-display IDs only. No coordinates for actions. */
final class ChartDisplayAction {
    private ChartDisplayAction(){}
    static boolean allowedNode(AccessibilityNodeInfo n,String id,int win,Rect screen,boolean selected){
        if(n==null||!ChartNavigation.PACKAGE.equals(String.valueOf(n.getPackageName()))||
            !id.equals(n.getViewIdResourceName())||n.getWindowId()!=win||
            !n.isVisibleToUser()||!n.isEnabled()||!n.isClickable()||n.isSelected()!=selected||
            n.isEditable()||n.isPassword()||n.isCheckable()||n.isLongClickable()||n.isScrollable()||
            !n.getActionList().contains(AccessibilityNodeInfo.AccessibilityAction.ACTION_CLICK))return false;
        String kind=String.valueOf(n.getClassName());
        String name=id.substring(id.lastIndexOf('/')+1);
        if(selected&&!ChartNavigation.SELECTOR.equals(name))return false;
        if(ChartNavigation.SELECTOR.equals(name)){
            if(!"WIDGET_ANDROID".equals(Vision.classKind(kind)))return false;
        }else if(!"android.widget.ImageView".equals(kind))return false;
        Rect b=new Rect();n.getBoundsInScreen(b);int w=screen.width(),h=screen.height();
        return w>h&&w>=320&&h>=180&&!b.isEmpty()&&screen.contains(b)&&
            b.left>=screen.left+w*.06&&b.right<=screen.left+w*.85&&b.top>=screen.top+h*.12&&
            b.width()<=w*.25&&b.height()<=h*.22;
    }
    static boolean uniqueClickable(AccessibilityNodeInfo root,String name,int win,Rect screen){
        return uniqueClickable(root,name,win,screen,false);
    }
    static boolean uniqueClickable(AccessibilityNodeInfo root,String name,int win,Rect screen,boolean selected){
        if(!allowedName(name)||selected&&!ChartNavigation.SELECTOR.equals(name))return false;
        String id=ChartNavigation.PACKAGE+":id/"+name;List<AccessibilityNodeInfo> nodes=root.findAccessibilityNodeInfosByViewId(id);
        if(nodes==null)return false;
        try{return nodes.size()==1&&allowedNode(nodes.get(0),id,win,screen,selected);}
        finally{for(AccessibilityNodeInfo n:nodes)if(n!=null)n.recycle();}
    }
    private static boolean allowedName(String name){
        return ChartNavigation.SELECTOR.equals(name)||ChartNavigation.LINE.equals(name)||ChartNavigation.CANDLES.equals(name);
    }
    static boolean execute(ChartNavigation nav,int action,AccessibilityNodeInfo root,int win,Rect screen){
        if(!State.active()||State.chartNavigation!=nav||!nav.awaiting||nav.lastRequest!=action||nav.window!=win||
            !ChartNavigation.PACKAGE.equals(State.target)||root==null||!root.isVisibleToUser()||
            root.getWindowId()!=win||!ChartNavigation.PACKAGE.equals(String.valueOf(root.getPackageName())))return false;
        if(action==ChartNavigation.CLOSE&&!nav.typeConfirmed)return false;
        String name=nav.nameFor(action);if(!allowedName(name))return false;
        String id=ChartNavigation.PACKAGE+":id/"+name;
        List<AccessibilityNodeInfo> nodes=root.findAccessibilityNodeInfosByViewId(id);
        if(nodes==null)return false;
        try{
            if(nodes.size()!=1)return false;
            AccessibilityNodeInfo n=nodes.get(0);
            if(n==null||!n.refresh()||!allowedNode(n,id,win,screen,action==ChartNavigation.CLOSE)||!State.active()||State.chartNavigation!=nav)return false;
            return n.performAction(AccessibilityNodeInfo.ACTION_CLICK);
        }finally{for(AccessibilityNodeInfo n:nodes)if(n!=null)n.recycle();}
    }
}
