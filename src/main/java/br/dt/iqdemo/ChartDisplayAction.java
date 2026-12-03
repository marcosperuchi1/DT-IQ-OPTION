package br.dt.iqdemo;

import android.graphics.Rect;
import android.view.accessibility.AccessibilityNodeInfo;
import java.util.List;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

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
    // Candidate dismissal surface from the observed chart popup inventory.
    // Generic resource name alone never authorizes a click. It must be a
    // unique visible container of the recognized, smaller chart-only panel.
    private static final String PREFIX=ChartNavigation.PACKAGE+":id/";
    private static final String[] STYLE_IDS={"zoneChart","linerChart","candleChart","barChart"};
    private static boolean sameWindow(AccessibilityNodeInfo n,int win){
        return n!=null&&ChartNavigation.PACKAGE.equals(String.valueOf(n.getPackageName()))&&n.getWindowId()==win;
    }
    private static AccessibilityNodeInfo unique(AccessibilityNodeInfo root,String name,int win){
        List<AccessibilityNodeInfo> nodes=root.findAccessibilityNodeInfosByViewId(PREFIX+name);
        if(nodes==null)return null;
        AccessibilityNodeInfo result=null;
        if(nodes.size()==1&&sameWindow(nodes.get(0),win)&&nodes.get(0).isVisibleToUser())result=nodes.get(0);
        for(AccessibilityNodeInfo n:nodes)if(n!=null&&n!=result)n.recycle();
        return result;
    }
    private static Rect bounds(AccessibilityNodeInfo n){Rect b=new Rect();n.getBoundsInScreen(b);return b;}
    private static final class PopupShape{
        int visited,titles,panels;
        final Set<String> styles=new HashSet<>();
        String selected="";
    }
    private static boolean inspectPopup(AccessibilityNodeInfo n,int win,boolean insidePanel,int depth,PopupShape s){
        if(!sameWindow(n,win)||depth>16||++s.visited>220||n.isEditable()||n.isPassword())return false;
        if(!n.isVisibleToUser())return true;
        String id=n.getViewIdResourceName(),name=id==null?"":id.startsWith(PREFIX)?id.substring(PREFIX.length()):"!";
        if("!".equals(name))return false;
        if("contentLayout".equals(name)){
            if(insidePanel||++s.panels!=1)return false;
            insidePanel=true;
        }
        String role=Vision.role(id,ChartNavigation.PACKAGE);
        if(Vision.OMIT.equals(role)||Vision.ACCOUNT.equals(role)||Vision.BALANCE.equals(role)||"ATIVO".equals(role)||"MODALIDADE".equals(role)||"EXPIRACAO".equals(role)||"VALOR_CONTROLE".equals(role)||"CONTROLE_ALTA".equals(role)||"CONTROLE_BAIXA".equals(role)||"LISTA_ATIVOS".equals(role)||"RETORNO".equals(role))return false;
        Set<String> tags=new HashSet<>(Labels.tags(n.getText()));tags.addAll(Labels.tags(n.getContentDescription()));
        for(String forbidden:Arrays.asList("COMPRA_OU_ALTA","VENDA_OU_BAIXA","FUNDS_MENCIONADOS","REAL_MENCIONADA","DEMO_MENCIONADA","SALDO_MENCIONADO","VALOR","RETORNO","HISTORICO_OU_POSICOES"))if(tags.contains(forbidden))return false;
        if(!insidePanel&&depth>0&&(n.isClickable()||n.isCheckable()||n.isScrollable()||!name.isEmpty()||!tags.isEmpty()))return false;
        if("chartTypeTitle".equals(name)){
            if(!insidePanel||n.isClickable()||++s.titles!=1)return false;
        }
        for(String style:STYLE_IDS)if(style.equals(name)){
            if(!insidePanel||!s.styles.add(style))return false;
            if(n.isSelected()){if(!s.selected.isEmpty())return false;s.selected=style;}
        }
        for(int i=0;i<n.getChildCount();i++){
            AccessibilityNodeInfo child=n.getChild(i);
            if(child==null)return false;
            try{if(!inspectPopup(child,win,insidePanel,depth+1,s))return false;}
            finally{child.recycle();}
        }
        return true;
    }
    private static boolean allowedDismiss(AccessibilityNodeInfo root,AccessibilityNodeInfo overlay,int win,Rect screen,String desired){
        if(!sameWindow(overlay,win)||!overlay.isVisibleToUser()||!overlay.isEnabled()||!overlay.isClickable()||overlay.isSelected()||
            overlay.isEditable()||overlay.isPassword()||overlay.isCheckable()||overlay.isLongClickable()||overlay.isScrollable()||
            !(PREFIX+ChartNavigation.DISMISS).equals(overlay.getViewIdResourceName())||
            !"WIDGET_ANDROID".equals(Vision.classKind(String.valueOf(overlay.getClassName())))||
            !overlay.getActionList().contains(AccessibilityNodeInfo.AccessibilityAction.ACTION_CLICK))return false;
        AccessibilityNodeInfo panel=unique(root,"contentLayout",win);
        if(panel==null)return false;
        try{
            Rect outer=bounds(overlay),inner=bounds(panel);
            if(screen.width()<320||screen.height()<180||screen.width()<=screen.height()||
                outer.isEmpty()||inner.isEmpty()||!screen.contains(outer)||!outer.contains(inner)||
                ((long)inner.width()*inner.height())*5>=((long)outer.width()*outer.height())*4)return false;
            AccessibilityNodeInfo parent=panel.getParent();
            if(parent==null)return false;
            try{if(!parent.equals(overlay))return false;}finally{parent.recycle();}
            PopupShape s=new PopupShape();
            String expected="LINHA".equals(desired)?ChartNavigation.LINE:"VELAS".equals(desired)?ChartNavigation.CANDLES:"";
            return !expected.isEmpty()&&inspectPopup(overlay,win,false,0,s)&&s.panels==1&&s.titles==1&&s.styles.size()==4&&expected.equals(s.selected);
        }finally{panel.recycle();}
    }
    static boolean uniqueDismiss(AccessibilityNodeInfo root,int win,Rect screen,String desired){
        AccessibilityNodeInfo n=unique(root,ChartNavigation.DISMISS,win);
        if(n==null)return false;
        try{return allowedDismiss(root,n,win,screen,desired);}finally{n.recycle();}
    }
    private static boolean allowedName(String name){
        return ChartNavigation.SELECTOR.equals(name)||ChartNavigation.LINE.equals(name)||ChartNavigation.CANDLES.equals(name);
    }
    static boolean execute(ChartNavigation nav,int action,AccessibilityNodeInfo root,int win,Rect screen){
        if(!State.active()||State.chartNavigation!=nav||!nav.awaiting||nav.lastRequest!=action||nav.window!=win||
            !ChartNavigation.PACKAGE.equals(State.target)||root==null||!root.isVisibleToUser()||
            root.getWindowId()!=win||!ChartNavigation.PACKAGE.equals(String.valueOf(root.getPackageName())))return false;
        if(action==ChartNavigation.CLOSE&&!nav.typeConfirmed)return false;
        String name=nav.nameFor(action);if(action==ChartNavigation.CLOSE?!ChartNavigation.DISMISS.equals(name):!allowedName(name))return false;
        String id=ChartNavigation.PACKAGE+":id/"+name;
        List<AccessibilityNodeInfo> nodes=root.findAccessibilityNodeInfosByViewId(id);
        if(nodes==null)return false;
        try{
            if(nodes.size()!=1)return false;
            AccessibilityNodeInfo n=nodes.get(0);
            if(n==null||!n.refresh())return false;
            boolean eligible=action==ChartNavigation.CLOSE?allowedDismiss(root,n,win,screen,nav.desired):allowedNode(n,id,win,screen,false);
            if(!eligible||!State.active()||State.chartNavigation!=nav)return false;
            return n.performAction(AccessibilityNodeInfo.ACTION_CLICK);
        }finally{for(AccessibilityNodeInfo n:nodes)if(n!=null)n.recycle();}
    }
}
