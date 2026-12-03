package br.dt.iqdemo;

import android.graphics.Rect;
import android.view.accessibility.AccessibilityNodeInfo;
import java.util.List;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import java.util.TreeMap;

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
    static int headerPeriod(AccessibilityNodeInfo root,int win){
        AccessibilityNodeInfo selector=unique(root,ChartNavigation.SELECTOR,win);
        if(selector==null)return 0;
        try{
            AccessibilityNodeInfo n=unique(selector,"text",win);
            if(n==null)return 0;
            try{
                if(n.isEditable()||n.isPassword()||n.isClickable()||n.getChildCount()!=0||
                    !"android.widget.TextView".equals(String.valueOf(n.getClassName()))||!bounds(selector).contains(bounds(n)))return 0;
                return ChartNavigation.consistentSeconds(n.getText(),n.getContentDescription());
            }finally{n.recycle();}
        }finally{selector.recycle();}
    }
    // Read-only scale discovery. Inspect small nodes AND containers,
    // with strict duration tokens only; no arbitrary text is exported.
    private static final class ScaleStrip{
        int visited,leaves,bandNodes,bandUnlabeled,roleSkipped,privateSkipped,
            geometryRejected,strictLabels,containerLabels;
        boolean truncated;
        final ArrayList<String> labels=new ArrayList<>(),structure=new ArrayList<>();
    }
    private static String scaleBox(Rect b,Rect screen){
        return ((long)(b.left-screen.left)*100/screen.width())+","+
            ((long)(b.top-screen.top)*100/screen.height())+","+
            ((long)(b.right-screen.left)*100/screen.width())+","+
            ((long)(b.bottom-screen.top)*100/screen.height());
    }
    private static void scanScale(AccessibilityNodeInfo n,int win,Rect screen,Rect anchor,int depth,ScaleStrip out){
        if(out.truncated||!sameWindow(n,win)||!n.isVisibleToUser()||n.isEditable()||n.isPassword())return;
        if(depth>35||++out.visited>600){out.truncated=true;return;}
        String rawId=n.getViewIdResourceName(),id=Labels.safeId(rawId,ChartNavigation.PACKAGE);
        String role=Vision.role(id,ChartNavigation.PACKAGE);
        if(!Vision.OTHER.equals(role)&&!"GRAFICO".equals(role)){out.roleSkipped++;return;}
        if(!id.isEmpty()&&!ChartPixels.sensitiveResourceCategories(id.substring(PREFIX.length()),n.isClickable()).isEmpty()){
            out.privateSkipped++;return;
        }
        int children=n.getChildCount();
        if(children==0)out.leaves++;
        Rect b=bounds(n);
        // Unnamed native nodes are eligible for read-only classification;
        // reject a resource identifier that cannot be sanitized.
        if((rawId==null||rawId.isEmpty()||!id.isEmpty())&&!b.isEmpty()&&screen.contains(b)){
            boolean strict=ChartNavigation.scaleStripBounds(screen.width(),screen.height(),
                anchor.left-screen.left,anchor.top-screen.top,anchor.right-screen.left,anchor.bottom-screen.top,
                b.left-screen.left,b.top-screen.top,b.right-screen.left,b.bottom-screen.top);
            boolean band=strict||ChartNavigation.scaleBandCandidate(screen.width(),screen.height(),
                anchor.left-screen.left,anchor.top-screen.top,anchor.right-screen.left,anchor.bottom-screen.top,
                b.left-screen.left,b.top-screen.top,b.right-screen.left,b.bottom-screen.top);
            if(band){
                out.bandNodes++;
                String shape="id="+(id.isEmpty()?"SEM_ID":id.substring(PREFIX.length()))+
                    ",classe="+Vision.classKind(String.valueOf(n.getClassName()))+
                    ",retangulo_pct="+scaleBox(b,screen)+",filhos="+children+
                    ",habilitado="+n.isEnabled()+",clicavel="+n.isClickable()+
                    ",rolavel="+n.isScrollable()+",selecionado="+n.isSelected()+
                    ",marcado="+(n.isCheckable()&&n.isChecked());
                String token=ChartNavigation.scaleToken(n.getText(),n.getContentDescription());
                if(token.isEmpty()){
                    out.bandUnlabeled++;
                    if(out.structure.size()<24)out.structure.add(shape);
                }else{
                    if(strict)out.strictLabels++;
                    if(children>0)out.containerLabels++;
                    if(out.labels.size()<24)out.labels.add("rotulo="+token+",faixa="+(strict?"ESTRITA":"AMPLIADA")+","+shape);
                }
            }else if(!ChartNavigation.scaleToken(n.getText(),n.getContentDescription()).isEmpty()){
                out.geometryRejected++;
            }
        }
        for(int i=0;i<children&&!out.truncated;i++){
            AccessibilityNodeInfo child=n.getChild(i);
            if(child==null){out.truncated=true;break;}
            try{scanScale(child,win,screen,anchor,depth+1,out);}finally{child.recycle();}
        }
    }
    static String scaleReadout(AccessibilityNodeInfo root,int win,Rect screen){
        AccessibilityNodeInfo selector=unique(root,ChartNavigation.SELECTOR,win);
        if(selector==null)return "SELETOR_NAO_UNICO";
        try{
            Rect anchor=bounds(selector);
            if(anchor.isEmpty()||!screen.contains(anchor)||((long)anchor.top-screen.top)*100<65L*screen.height())return "FAIXA_NAO_VALIDADA";
            ScaleStrip out=new ScaleStrip();
            scanScale(root,win,screen,anchor,0,out);
            if(out.truncated)return "LEITURA_INCOMPLETA";
            String result=out.labels.isEmpty()?"SEM_ROTULOS_NATIVOS_NA_FAIXA":"ROTULOS_CANDIDATOS="+out.labels;
            return result+";seletor_pct="+scaleBox(anchor,screen)+";nos_visitados="+out.visited+
                ";folhas="+out.leaves+";nos_na_faixa="+out.bandNodes+
                ";nos_sem_rotulo="+out.bandUnlabeled+";rotulos_estritos="+out.strictLabels+
                ";rotulos_em_containers="+out.containerLabels+";duracoes_fora_da_faixa="+out.geometryRejected+
                ";ramos_por_papel_omitidos="+out.roleSkipped+";ramos_privados_omitidos="+out.privateSkipped+
                ";estrutura_candidata="+out.structure;
        }finally{selector.recycle();}
    }
    private static final class IntervalScan{
        boolean valid=true;
        int selected;
        final TreeMap<Integer,Boolean> options=new TreeMap<>(),labelsEnabled=new TreeMap<>();
        final TreeMap<Integer,Integer> centers=new TreeMap<>();
        final ArrayList<String> durationLabels=new ArrayList<>();
        AccessibilityNodeInfo row;
        void release(){if(row!=null){row.recycle();row=null;}}
    }
    private static boolean empty(CharSequence s){return s==null||s.toString().trim().isEmpty();}
    private static boolean rowState(AccessibilityNodeInfo n,int win){
        return sameWindow(n,win)&&n.isVisibleToUser()&&n.isEnabled()&&n.isClickable()&&!n.isSelected()&&!n.isCheckable()&&
            !n.isEditable()&&!n.isPassword()&&!n.isScrollable()&&!n.isLongClickable()&&
            empty(n.getViewIdResourceName())&&"WIDGET_ANDROID".equals(Vision.classKind(String.valueOf(n.getClassName())))&&
            n.getChildCount()==1&&n.getActionList().contains(AccessibilityNodeInfo.AccessibilityAction.ACTION_CLICK);
    }
    private static boolean exactRow(AccessibilityNodeInfo row,AccessibilityNodeInfo label,int win,int target){
        if(!rowState(row,win)||!sameWindow(label,win)||!label.isVisibleToUser()||
            label.isSelected()||label.isCheckable()||label.isClickable()||label.isPassword()||label.isEditable()||
            !(PREFIX+"name").equals(label.getViewIdResourceName())||!"android.widget.TextView".equals(String.valueOf(label.getClassName()))||
            label.getChildCount()!=0||ChartNavigation.consistentSeconds(label.getText(),label.getContentDescription())!=target||
            bounds(label).isEmpty()||!bounds(row).contains(bounds(label)))return false;
        if((!empty(row.getText())||!empty(row.getContentDescription()))&&ChartNavigation.consistentSeconds(row.getText(),row.getContentDescription())!=target)return false;
        AccessibilityNodeInfo child=row.getChild(0);
        if(child==null)return false;
        try{return child.equals(label);}finally{child.recycle();}
    }
    private static IntervalScan scanIntervals(AccessibilityNodeInfo panel,String listName,int win,int target,boolean actionList){
        IntervalScan out=new IntervalScan();
        AccessibilityNodeInfo list=unique(panel,listName,win);
        if(list==null){out.valid=false;return out;}
        List<AccessibilityNodeInfo> labels=null;
        try{
            if(list.isEditable()||list.isPassword()||list.isClickable()||!bounds(panel).contains(bounds(list))){out.valid=false;return out;}
            labels=list.findAccessibilityNodeInfosByViewId(PREFIX+"name");
            if(labels==null||labels.isEmpty()||labels.size()>48){out.valid=false;return out;}
            for(AccessibilityNodeInfo n:labels){
                if(n==null){out.valid=false;break;}
                // Inspect only fixed duration-label nodes, also report those
                // the accessibility tree marks invisible. No invisible node
                // can contribute to options, selection or action eligibility.
                if(sameWindow(n,win)&&!n.isEditable()&&!n.isPassword()&&
                    "android.widget.TextView".equals(String.valueOf(n.getClassName()))&&
                    (PREFIX+"name").equals(n.getViewIdResourceName())&&out.durationLabels.size()<48){
                    CharSequence text=n.getText(),description=n.getContentDescription();
                    out.durationLabels.add((n.isVisibleToUser()?"V":"I")+":t="+
                        ChartNavigation.durationToken(text)+":d="+ChartNavigation.durationToken(description)+
                        ":s="+ChartNavigation.consistentSeconds(text,description));
                }
                if(!n.isVisibleToUser())continue;
                if(!sameWindow(n,win)||n.isEditable()||n.isPassword()||n.isClickable()||n.getChildCount()!=0||
                    !"android.widget.TextView".equals(String.valueOf(n.getClassName()))){out.valid=false;break;}
                int v=ChartNavigation.consistentSeconds(n.getText(),n.getContentDescription());
                if(v==0||out.options.containsKey(v)){out.valid=false;break;}
                AccessibilityNodeInfo row=n.getParent();
                if(row==null){out.valid=false;break;}
                try{
                    if(!sameWindow(row,win)||!row.isVisibleToUser()||row.isEditable()||row.isPassword()||!Rect.intersects(bounds(list),bounds(row))||
                        !bounds(row).contains(bounds(n))){out.valid=false;break;}
                    boolean enabled=list.isEnabled()&&row.isEnabled();
                    boolean selected=n.isSelected()||row.isSelected()||n.isCheckable()&&n.isChecked()||row.isCheckable()&&row.isChecked();
                    out.options.put(v,enabled);out.labelsEnabled.put(v,n.isEnabled());out.centers.put(v,bounds(n).centerX()-bounds(list).left);
                    if(selected){if(out.selected!=0){out.valid=false;break;}out.selected=v;}
                    if(actionList&&enabled&&!selected&&v==target&&bounds(list).contains(bounds(row))&&exactRow(row,n,win,target)){
                        if(out.row!=null){out.valid=false;break;}
                        out.row=AccessibilityNodeInfo.obtain(row);
                    }
                }finally{row.recycle();}
            }
            if(out.options.isEmpty())out.valid=false;
            if(!out.valid)out.release();
            return out;
        }catch(RuntimeException e){out.release();throw e;}
        finally{if(labels!=null)for(AccessibilityNodeInfo n:labels)if(n!=null)n.recycle();list.recycle();}
    }
    private static final class IntervalCheck{
        final ChartNavigation.IntervalView view;
        AccessibilityNodeInfo row;
        IntervalCheck(ChartNavigation.IntervalView view,AccessibilityNodeInfo row){this.view=view;this.row=row;}
        void release(){if(row!=null){row.recycle();row=null;}}
    }
    // Native scrolling only on a known horizontal duration list in the
    // already validated chart popup. Never dispatch a screen gesture.
    // Relative centers in four-pixel bins, to distinguish a partial
    // horizontal movement from an unchanged set of duration labels.
    // Geometry is readback only; never used as a click coordinate.
    private static TreeMap<Integer,Integer> positionSignature(IntervalScan scan){
        TreeMap<Integer,Integer> result=new TreeMap<>();
        for(Integer v:scan.centers.keySet())result.put(v,Math.floorDiv(scan.centers.get(v),4));
        return result;
    }
    private static int nativeScroll(AccessibilityNodeInfo list,AccessibilityNodeInfo panel,int win,int direction){
        if(!sameWindow(list,win)||!list.isVisibleToUser()||!list.isEnabled()||!list.isScrollable()||list.isClickable()||
            list.isEditable()||list.isPassword()||list.isCheckable()||list.isLongClickable())return 0;
        String id=list.getViewIdResourceName();
        if(!(PREFIX+"timerIntervalList").equals(id)&&!(PREFIX+"timerIntervalListWhite").equals(id))return 0;
        Rect b=bounds(list);if(b.isEmpty()||!bounds(panel).contains(b)||b.width()<2L*b.height())return 0;
        boolean next=direction==ChartNavigation.SCROLL_NEXT;
        if(!ChartNavigation.isScroll(direction))return 0;
        AccessibilityNodeInfo.AccessibilityAction horizontal=next?AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_RIGHT:AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_LEFT;
        AccessibilityNodeInfo.AccessibilityAction logical=next?AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_FORWARD:AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_BACKWARD;
        if(list.getActionList().contains(horizontal))return horizontal.getId();
        if(list.getActionList().contains(logical))return logical.getId();
        return 0;
    }
    private static int listScroll(AccessibilityNodeInfo panel,String name,int win,int direction){
        AccessibilityNodeInfo n=unique(panel,name,win);
        if(n==null)return 0;
        try{return nativeScroll(n,panel,win,direction);}finally{n.recycle();}
    }
    private static IntervalCheck inspectInterval(AccessibilityNodeInfo root,int win,Rect screen,int target){
        int header=headerPeriod(root,win);
        ChartNavigation.IntervalView unavailable=new ChartNavigation.IntervalView(header,0,0,false,false,"PAINEL_NAO_VALIDADO");
        if(!ChartNavigation.periodAllowed(target)||!uniqueDismiss(root,win,screen,"VELAS"))return new IntervalCheck(unavailable,null);
        AccessibilityNodeInfo panel=unique(root,"contentLayout",win);
        if(panel==null)return new IntervalCheck(unavailable,null);
        IntervalScan main=null,white=null;
        try{
            main=scanIntervals(panel,"timerIntervalList",win,target,true);
            white=scanIntervals(panel,"timerIntervalListWhite",win,target,false);
            boolean valid=main.valid&&white.valid&&header>0&&(main.selected==0||main.selected==header)&&(white.selected==0||white.selected==header);
            boolean headerListed=main.options.containsKey(header)&&white.options.containsKey(header);
            boolean targetListed=main.options.containsKey(target)||white.options.containsKey(target);
            boolean row=valid&&main.row!=null&&Boolean.TRUE.equals(main.options.get(target))&&white.options.containsKey(target);
            String viewport=main.options.keySet()+"|"+white.options.keySet()+"|x4="+positionSignature(main)+"|"+positionSignature(white);
            int candidate=valid&&!targetListed?ChartNavigation.scrollDirection(main.centers,white.centers,target):ChartNavigation.WAIT;
            int direction=candidate, mainAction=0, whiteAction=0;
            String list="";
            if(ChartNavigation.isScroll(candidate)){
                mainAction=listScroll(panel,"timerIntervalList",win,candidate);
                whiteAction=listScroll(panel,"timerIntervalListWhite",win,candidate);
                if(mainAction!=0)list="timerIntervalList";
                else if(whiteAction!=0)list="timerIntervalListWhite";
                else direction=ChartNavigation.WAIT;
            }
            String detail="principal_pais="+main.options+";principal_rotulos="+main.labelsEnabled+";espelho_pais="+white.options+";espelho_rotulos="+white.labelsEnabled+
                ";principal_x4="+positionSignature(main)+";espelho_x4="+positionSignature(white)+
                ";principal_duracoes="+main.durationLabels+";espelho_duracoes="+white.durationLabels+
                ";direcao_candidata="+candidate+";acao_nativa_principal="+mainAction+";acao_nativa_espelho="+whiteAction;
            ChartNavigation.IntervalView view=new ChartNavigation.IntervalView(header,main.selected,white.selected,valid,row,detail,headerListed,targetListed,direction,viewport,list);
            AccessibilityNodeInfo chosen=row?main.row:null;if(row)main.row=null;
            return new IntervalCheck(view,chosen);
        }finally{if(main!=null)main.release();if(white!=null)white.release();panel.recycle();}
    }
    static ChartNavigation.IntervalView intervalView(AccessibilityNodeInfo root,int win,Rect screen,int target,boolean menu){
        if(!menu)return new ChartNavigation.IntervalView(headerPeriod(root,win),0,0,false,false,"MENU_FECHADO");
        IntervalCheck c=inspectInterval(root,win,screen,target);
        try{return c.view;}finally{c.release();}
    }
    private static boolean allowedName(String name){
        return ChartNavigation.SELECTOR.equals(name)||ChartNavigation.LINE.equals(name)||ChartNavigation.CANDLES.equals(name);
    }
    static boolean execute(ChartNavigation nav,int action,AccessibilityNodeInfo root,int win,Rect screen){
        if(!State.active()||State.chartNavigation!=nav||!nav.matchesMarket(State.lastVisibleAsset,Selection.mode(State.lastVisibleMode))||!nav.awaiting||nav.lastRequest!=action||nav.window!=win||
            !ChartNavigation.PACKAGE.equals(State.target)||root==null||!root.isVisibleToUser()||
            root.getWindowId()!=win||!ChartNavigation.PACKAGE.equals(String.valueOf(root.getPackageName())))return false;
        if(action==ChartNavigation.CLOSE&&!nav.typeConfirmed)return false;
        if(action==ChartNavigation.PERIOD&&(!nav.typeConfirmed||nav.periodRequests!=1||nav.periodFrom<=0||nav.periodFrom==nav.periodSeconds))return false;
        if(ChartNavigation.isScroll(action)){
            if(!nav.typeConfirmed||!nav.periodAnchor||nav.periodRequests!=0||nav.scrollRequests<1||
                nav.scrollRequests>ChartNavigation.MAX_SCROLLS||nav.periodFrom<=0||nav.periodFrom==nav.periodSeconds)return false;
            IntervalCheck check=inspectInterval(root,win,screen,nav.periodSeconds);
            try{
                ChartNavigation.IntervalView v=check.view;
                if(!v.consistent()||v.header!=nav.periodFrom||v.targetListed||v.scroll!=action||
                    !nav.scrollViewport.equals(v.viewport)||!nav.scrollList.equals(v.list))return false;
                AccessibilityNodeInfo panel=unique(root,"contentLayout",win);
                if(panel==null)return false;
                try{
                    AccessibilityNodeInfo n=unique(panel,v.list,win);
                    if(n==null)return false;
                    try{
                        if(!n.refresh()||!State.active()||State.chartNavigation!=nav)return false;
                        int scrollAction=nativeScroll(n,panel,win,action);
                        if(scrollAction!=AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_RIGHT.getId()&&
                            scrollAction!=AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_LEFT.getId()&&
                            scrollAction!=AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_FORWARD.getId()&&
                            scrollAction!=AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_BACKWARD.getId())return false;
                        nav.note("ROLAGEM_NATIVA_ID_"+scrollAction);
                        return n.performAction(scrollAction);
                    }finally{n.recycle();}
                }finally{panel.recycle();}
            }finally{check.release();}
        }
        String name=nav.nameFor(action);
        if(action!=ChartNavigation.PERIOD&&(action==ChartNavigation.CLOSE?!ChartNavigation.DISMISS.equals(name):!allowedName(name)))return false;
        List<AccessibilityNodeInfo> nodes=null;IntervalCheck interval=null;
        try{
            AccessibilityNodeInfo n;
            boolean eligible;
            if(action==ChartNavigation.PERIOD){
                interval=inspectInterval(root,win,screen,nav.periodSeconds);
                if(!nav.periodAnchor||!interval.view.consistent()||!interval.view.row||!interval.view.targetListed||interval.view.header!=nav.periodFrom||interval.row==null)return false;
                n=interval.row;
                if(!n.refresh()||!rowState(n,win))return false;
                AccessibilityNodeInfo label=n.getChild(0);
                if(label==null)return false;
                try{eligible=exactRow(n,label,win,nav.periodSeconds);}
                finally{label.recycle();}
            }else{
                String id=PREFIX+name;nodes=root.findAccessibilityNodeInfosByViewId(id);
                if(nodes==null||nodes.size()!=1)return false;
                n=nodes.get(0);
                if(n==null||!n.refresh())return false;
                eligible=action==ChartNavigation.CLOSE?allowedDismiss(root,n,win,screen,nav.desired):allowedNode(n,id,win,screen,false);
            }
            if(!eligible||!State.active()||State.chartNavigation!=nav)return false;
            return n.performAction(AccessibilityNodeInfo.ACTION_CLICK);
        }finally{if(interval!=null)interval.release();if(nodes!=null)for(AccessibilityNodeInfo n:nodes)if(n!=null)n.recycle();}
    }
}
