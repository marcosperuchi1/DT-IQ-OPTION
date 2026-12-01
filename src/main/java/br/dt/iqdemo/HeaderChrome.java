package br.dt.iqdemo;
import java.util.Locale;

// Read-only classification of compact header controls. No click or capture authorization.
// Recognition uses fixed labels, bounded geometry and a small inspected subtree.
final class HeaderChrome {
    private HeaderChrome(){}
    static String name(String raw){return raw==null?"":raw.toLowerCase(Locale.ROOT).replace("_","");}
    static boolean benignName(String raw){
        String n=name(raw);
        return !n.matches(".*(?:form|field|edit|input|password|passwd|senha|login|signin|logout|credential|token|secret|email|phone|mobile|cpf|profile|user|wallet|withdraw|payment|fund|bank|address|customer|personal|birth|document|verification|sessionid|pin|otp|kyc|amount|card|checkout|confirm|submit|dialog|popup|menu|list|history|details|transaction|transfer|bonus|splash).*");
    }
    static boolean depositName(String raw){String n=name(raw);return n.contains("deposit")&&benignName(n);}
    static boolean accountName(String raw){String n=name(raw);return (n.contains("account")||n.contains("balance"))&&benignName(n)&&!n.contains("deposit");}
    static boolean selectorName(String raw){
        String n=name(raw);
        return accountName(n)&&n.matches("(?:account|balance)(?:arrow|arrowbutton|button|btn|icon|chevron|caret|dropdown|dropbutton|selector|switch|switcher|toggle|expand|expandbutton)|(?:button|btn|select|switch|toggle|expand)(?:account|balance)");
    }
    static boolean headerClass(String c){
        return "android.widget.Button".equals(c)||"android.widget.ImageButton".equals(c)||"android.widget.TextView".equals(c)||"android.widget.ImageView".equals(c)||
            "android.view.View".equals(c)||"android.view.ViewGroup".equals(c)||"android.widget.LinearLayout".equals(c)||
            "android.widget.FrameLayout".equals(c)||"android.widget.RelativeLayout".equals(c)||"androidx.constraintlayout.widget.ConstraintLayout".equals(c);
    }
    static boolean empty(CharSequence x){return x==null||x.length()==0;}
    private static String label(CharSequence s){
        if(s==null||s.length()>40)return "";
        return s.toString().trim().toLowerCase(Locale.ROOT).replaceFirst("^\\+\\s*","");
    }
    static boolean depositLabel(CharSequence s){
        String x=label(s);return x.equals("depositar")||x.equals("deposit")||x.equals("depósito")||x.equals("deposito")||x.equals("fazer depósito")||x.equals("fazer deposito")||x.equals("make a deposit");
    }
    static boolean selectorLabel(CharSequence s){
        String x=label(s);return x.equals("selecionar conta")||x.equals("alterar conta")||x.equals("trocar conta")||x.equals("select account")||x.equals("switch account")||x.equals("change account");
    }
    static boolean depositLabels(CharSequence text,CharSequence desc){return (empty(text)||depositLabel(text))&&(empty(desc)||depositLabel(desc));}
    static boolean selectorLabels(CharSequence text,CharSequence desc){return (empty(text)||selectorLabel(text))&&(empty(desc)||selectorLabel(desc));}
    // Coordinates are relative to a landscape root; all controls must be outside the crop separately.
    static boolean headerBounds(boolean deposit,int w,int h,int l,int t,int r,int b){
        return w>=96&&h>=80&&w>h&&l>=w*(deposit?.78:.60)&&t>=0&&r<=w*(deposit?1:.88)&&b<=h*.14&&r>l&&b>t&&r-l<=w*(deposit?.23:.28);
    }
    static boolean staticState(boolean enabled,boolean selected,boolean checkable,boolean longClick,boolean editable,boolean password,boolean scrollable){
        return enabled&&!selected&&!checkable&&!longClick&&!editable&&!password&&!scrollable;
    }
    static boolean depositAccepted(String id,boolean validTree,int labelCount,int nodes){
        return depositName(id)&&validTree&&labelCount>=1&&labelCount<=2&&nodes>=1&&nodes<=5;
    }
    static boolean accountAccepted(String id,boolean validTree,int nodes,int balance,int practice,int explicitSelector,boolean clickable){
        if(!accountName(id)||!validTree||nodes<1||nodes>7)return false;
        // A closed header group must expose the two established roles, not arbitrary account fields.
        if(nodes>1&&balance==1&&practice==1)return true;
        // A separate closed arrow/button may have a fixed selector name or exact selector label.
        return clickable&&balance==0&&practice==0&&nodes<=2&&(selectorName(id)||explicitSelector==1);
    }
    static boolean adjacentAccount(int w,int h,int l,int t,int r,int b,int al,int at,int ar,int ab){
        if(!headerBounds(false,w,h,l,t,r,b)||!headerBounds(false,w,h,al,at,ar,ab))return false;
        // The candidate contains the observed account header or is a small neighbouring selector.
        boolean contains=l<=al&&t<=at&&r>=ar&&b>=ab;
        int gap=Math.max(0,Math.max(l-ar,al-r));
        boolean neighbour=r-l<=w*.09&&b-t<=h*.14&&gap<=w*.035&&t<=ab+h*.025&&b>=at-h*.025;
        return contains||neighbour;
    }
}
