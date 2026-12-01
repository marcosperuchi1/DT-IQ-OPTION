package br.dt.iqdemo;
import java.util.*;
// Experimental recognition of a static navigation icon, never a form or payment action.
final class VisualContext {
    static boolean navigationId(String name){
        String x=name.toLowerCase(Locale.ROOT).replace("_","");
        return Arrays.asList("buttondeposit","depositbutton","depositicon","deposit","leftpaneldeposit","depositnavigation","navigationdeposit","depositnavbutton").contains(x);
    }
    static boolean icon(String cls){return "android.widget.ImageButton".equals(cls)||"android.widget.ImageView".equals(cls);}
    static boolean navigationLabel(CharSequence text,CharSequence description){
        if(text!=null&&text.length()!=0)return false;
        if(description==null||description.length()==0)return true;
        if(description.length()>40)return false;
        return Arrays.asList("deposit","depositar","depósito","deposito","fazer depósito","fazer deposito","make a deposit").contains(description.toString().trim().toLowerCase(Locale.ROOT));
    }
    static boolean outsideCrop(int wl,int wt,int wr,int wb,int l,int t,int r,int b,int cl,int ct,int cr,int cb){
        int w=wr-wl,h=wb-wt;
        if(w<96||h<80||r<=l||b<=t||l<wl||t<wt||r>wr||b>wb)return false;
        int x0=wl+w*cl/100,y0=wt+h*ct/100,x1=wl+w*cr/100,y1=wt+h*cb/100;
        int pad=Math.max(4,Math.min(w,h)/100);
        return r+pad<=x0||l-pad>=x1||b+pad<=y0||t-pad>=y1;
    }
    static boolean smallIcon(int w,int h,int iw,int ih){
        return w>=96&&h>=80&&iw>0&&ih>0&&iw<=w*.18&&ih<=h*.18;
    }
    // Only a known, exact static deposit-navigation label in the upper right header.
    // A form, payment resource, unknown label, or control inside the crop is never accepted.
    private static boolean headerLabel(CharSequence s){
        if(s==null||s.length()==0||s.length()>40)return false;
        String x=s.toString().trim().toLowerCase(Locale.ROOT).replaceFirst("^\\+\\s*","");
        return Arrays.asList("depositar","deposit","depósito","deposito").contains(x);
    }
    static boolean headerNavigation(String name,String cls,CharSequence text,CharSequence description,int w,int h,int l,int t,int r,int b){
        if(!navigationId(name)||!(cls.equals("android.widget.Button")||cls.equals("android.widget.TextView")||cls.equals("android.widget.ImageButton")))return false;
        boolean hasText=text!=null&&text.length()>0,hasDescription=description!=null&&description.length()>0;
        if(!hasText&&!hasDescription||hasText&&!headerLabel(text)||hasDescription&&!headerLabel(description))return false;
        return w>=96&&h>=80&&l>=w*.70&&t>=0&&r<=w&&b<=h*.14&&r>l&&b>t&&(r-l)<=w*.23;
    }
    // Fixed categories only; diagnostic evidence never changes a capture decision.
    static Set<String> navigationFailures(boolean consent,boolean recognized,boolean stateSafe,boolean outside){
        Set<String> reasons=new TreeSet<>();
        if(!consent)reasons.add("CONSENTIMENTO_CONTEXTUAL_AUSENTE");
        if(!recognized)reasons.add("FORMATO_NAVEGACAO_NAO_RECONHECIDO");
        if(!stateSafe)reasons.add("ESTADO_CONTROLE_INCOMPATIVEL");
        if(!outside)reasons.add("FORA_DO_RECORTE_NAO_CONFIRMADO");
        return reasons;
    }
    static boolean allowProjectionNavigation(boolean consent,boolean practice,boolean complete,boolean chart,boolean directions,boolean matchingLabels,boolean privateOther,boolean safeAccountBounds,int depositNodes,int safeDepositNodes){
        return consent&&practice&&complete&&chart&&directions&&matchingLabels&&!privateOther&&safeAccountBounds&&depositNodes>=1&&depositNodes<=2&&depositNodes==safeDepositNodes;
    }
    static boolean allowNavigation(boolean consent,boolean practice,boolean complete,boolean chart,boolean directions,boolean matchingLabels,boolean privateOther,boolean safeAccountBounds,int depositNodes,int safeDepositNodes){
        return consent&&practice&&complete&&chart&&directions&&matchingLabels&&!privateOther&&safeAccountBounds&&depositNodes==1&&safeDepositNodes==1;
    }
}
