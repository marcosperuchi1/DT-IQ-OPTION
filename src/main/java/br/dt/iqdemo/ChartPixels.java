package br.dt.iqdemo;
import java.util.*;

// Visual geometry only. No OCR, prices, timestamps, or trading signals.
final class ChartPixels {
    static final int MAX_W=640,MAX_H=480,MIN_BARS=8,MAX_BARS=120;
    static final class Body {
        final int color,left,right,top,bottom,bodyTop,bodyBottom;final boolean small;
        Body(int color,int l,int r,int t,int b,int bt,int bb){this(color,l,r,t,b,bt,bb,false);}
        Body(int color,int l,int r,int t,int b,int bt,int bb,boolean small){this.color=color;left=l;right=r;top=t;bottom=b;bodyTop=bt;bodyBottom=bb;this.small=small;}
        double center(){return (left+right)/2.0;}
    }
    static final class Result {
        final int width,height,green,red,components;final boolean pattern;final String reason;final List<Body> bodies;
        Result(int w,int h,int g,int r,int c,boolean p,String reason,List<Body> b){
            width=w;height=h;green=g;red=r;components=c;pattern=p;this.reason=reason;bodies=Collections.unmodifiableList(new ArrayList<>(b));
        }
    }
    static boolean validCrop(int l,int t,int r,int b){
        // Keep outside edges out; require an explicit inner rectangle.
        return l>=1&&t>=10&&r<=95&&b<=85&&r-l>=25&&b-t>=20;
    }
    static boolean validImportedCrop(int l,int t,int r,int b){
        // User-selected local image, not a live window. No access to other applications.
        return l>=0&&t>=0&&r<=100&&b<=100&&r-l>=10&&b-t>=10;
    }
    // Same conservative match terms as V0.8.1. Only predetermined categories are returned.
    static Set<String> sensitiveResourceCategories(String name,boolean clickable){
        String n=name.toLowerCase(Locale.ROOT);
        String[][] terms={{"LOGIN","login","signin"},{"SENHA","password","passwd"},{"CREDENCIAL","credential","token"},{"CONTATO","email","phone"},{"PERFIL","profile"},{"CARTEIRA","wallet"},{"RETIRADA","withdraw"},{"DEPOSITO","deposit"},{"PAGAMENTO","payment"},{"VERIFICACAO","verification","kyc"},{"DADOS_PESSOAIS","personal"},{"DOCUMENTO","document"},{"CODIGO_OTP","otp"}};
        Set<String> found=new TreeSet<>();
        for(String[] group:terms)for(int i=1;i<group.length;i++)if(n.contains(group[i]))found.add(group[0]+(clickable?"_CLICAVEL":"_NAO_CLICAVEL"));
        return found;
    }
    static String sensitiveBlock(boolean password,boolean editable,boolean resource,boolean otherReal){
        if(password)return "CAMPO_SENHA";
        if(otherReal)return "INDICIO_REAL";
        if(editable&&resource)return "EDITAVEL_E_RECURSO_SENSIVEL";
        if(editable)return "EDITAVEL_VISIVEL";
        if(resource)return "RECURSO_SENSIVEL_VISIVEL";
        return "";
    }
    static int color(int pixel){
        int a=(pixel>>>24)&255,r=(pixel>>>16)&255,g=(pixel>>>8)&255,b=pixel&255;
        if(a<240)return 0;
        if(r>=90&&r-g>=40&&r-b>=25)return 1;
        if(g>=90&&g-r>=35&&g-b>=8)return 2;
        return 0;
    }
    static Result analyze(int[] pixels,int w,int h){
        if(w<96||h<80||w>MAX_W||h>MAX_H||pixels.length!=w*h)throw new IllegalArgumentException("Dimensões visuais inválidas");
        byte[] mask=new byte[pixels.length];int colored=0;
        for(int i=0;i<pixels.length;i++){mask[i]=(byte)color(pixels[i]);if(mask[i]!=0)colored++;}
        List<Body> out=new ArrayList<>(),small=new ArrayList<>();boolean excessSmall=false;
        if(colored==0||colored>pixels.length/3)return new Result(w,h,0,0,0,false,colored==0?"SEM_CORES_CANDIDATAS":"CORES_EXCESSIVAS",out);
        int[] queue=new int[pixels.length],rows=new int[h];int components=0,green=0,red=0;
        for(int i=0;i<mask.length;i++){
            int c=mask[i];if(c==0)continue;
            components++;if(components>5000)return new Result(w,h,green,red,components,false,"MUITOS_COMPONENTES",Collections.emptyList());
            int head=0,tail=1,l=w,r=0,t=h,b=0;queue[0]=i;mask[i]=0;
            while(head<tail){
                int pos=queue[head++],x=pos%w,y=pos/w;
                l=Math.min(l,x);r=Math.max(r,x);t=Math.min(t,y);b=Math.max(b,y);rows[y]++;
                if(x>0&&mask[pos-1]==c){mask[pos-1]=0;queue[tail++]=pos-1;}
                if(x<w-1&&mask[pos+1]==c){mask[pos+1]=0;queue[tail++]=pos+1;}
                if(y>0&&mask[pos-w]==c){mask[pos-w]=0;queue[tail++]=pos-w;}
                if(y<h-1&&mask[pos+w]==c){mask[pos+w]=0;queue[tail++]=pos+w;}
            }
            int width=r-l+1,height=b-t+1,max=0;
            for(int y=t;y<=b;y++)max=Math.max(max,rows[y]);
            int threshold=Math.max(2,(max*2+2)/3),run=0,best=0,bestTop=0;
            for(int y=t;y<=b;y++){
                if(rows[y]>=threshold){run++;if(run>best){best=run;bestTop=y-run+1;}}else run=0;
                rows[y]=0;
            }
            // Exclude components clipped by the user-selected region.
            if(l==0||r==w-1||t==0||b==h-1)continue;
            if(best==1&&max>=3&&width>=3&&height>=2&&height<=h/4&&tail>=5&&tail>=width*height*.15){
                if(small.size()<240)small.add(new Body(c,l,r,t,b,bestTop,bestTop,true));else excessSmall=true;
                continue;
            }
            if(width<2||width>Math.max(3,w/12)||height<3||height>h*3/4||tail<6||tail<width*height*.15||best<2||max<2)continue;
            out.add(new Body(c,l,r,t,b,bestTop,bestTop+best-1));if(c==2)green++;else red++;
            if(out.size()>MAX_BARS)return new Result(w,h,green,red,components,false,"MUITOS_CORPOS",Collections.emptyList());
        }
        if(out.size()<MIN_BARS||green<2||red<2)return new Result(w,h,green,red,components,false,"AMOSTRA_VISUAL_INSUFICIENTE",Collections.emptyList());
        out.sort(Comparator.comparingDouble(Body::center));
        double[] gaps=new double[out.size()-1];boolean overlap=false;
        for(int i=1;i<out.size();i++){
            gaps[i-1]=out.get(i).center()-out.get(i-1).center();
            if(out.get(i).left<=out.get(i-1).right)overlap=true;
        }
        double[] sorted=gaps.clone();Arrays.sort(sorted);double median=sorted[sorted.length/2];
        int regular=0;for(double gap:gaps)if(gap>=median*.55&&gap<=median*1.55)regular++;
        if(overlap||median<3||regular*10<gaps.length*7)
            return new Result(w,h,green,red,components,false,"ESPACAMENTO_INCONSISTENTE",Collections.emptyList());
        Result base=new Result(w,h,green,red,components,true,"PADRAO_GEOMETRICO_CANDIDATO",out);
        List<Body> recovered=excessSmall?Collections.emptyList():SmallCandleRecovery.recover(base,small);
        for(Body b:recovered){out.add(b);if(b.color==2)green++;else red++;}
        out.sort(Comparator.comparingDouble(Body::center));
        return new Result(w,h,green,red,components,true,base.reason,out);
    }
    static boolean allow(boolean practice,boolean sameTarget,boolean truncated,boolean menu,boolean sensitive,boolean contradiction){
        return practice&&sameTarget&&!truncated&&!menu&&!sensitive&&!contradiction;
    }
}
