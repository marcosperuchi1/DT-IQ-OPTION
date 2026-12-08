package br.dt.iqdemo;
import java.util.*;

// Read-only recognition inside a local image or an authorized live crop.
// Bounds are relative to the crop; this class cannot perform actions.
final class ScaleStripPixels {
    static final String VERSION="scale-strip-local-v2";
    static final String[] LABELS={"1M","1W","7D","3D","2D","1D","20H","18H","12H","10H","8H","6H","5H","4H","3H","2H","1H","30m","15m","10m","5m","2m","1m"};
    static final int NW=20,NH=12;
    static final class Shape{
        final float[] map;final double aspect;
        final Shape[] parts;
        Shape(float[] m,double a){this(m,a,null);}
        Shape(float[] m,double a,Shape[] parts){map=m;aspect=a;this.parts=parts;}
    }
    static final class Template{
        final String label;final Shape shape;
        Template(String l,Shape s){label=l;shape=s;}
    }
    static final class Candidate{
        final String label;final int score,margin,brightness,left,top,right,bottom;
        final String wholeBest,wholeSecond,partBest;
        final int wholeScore,wholeMargin,partScore,partMargin;
        final boolean refined;
        Candidate(String l,int s,int m,int b){this(l,s,m,b,-1,-1,-1,-1);}
        Candidate(String l,int s,int m,int b,int x1,int y1,int x2,int y2){
            this(l,s,m,b,x1,y1,x2,y2,l,"",s,m,"",-1,-1,false);
        }
        Candidate(String l,int s,int m,int b,int x1,int y1,int x2,int y2,
                  String first,String second,int ws,int wm,String pb,int ps,int pm,boolean refined){
            label=l;score=s;margin=m;brightness=b;left=x1;top=y1;right=x2;bottom=y2;
            wholeBest=first;wholeSecond=second;wholeScore=ws;wholeMargin=wm;
            partBest=pb;partScore=ps;partMargin=pm;this.refined=refined;
        }
        Candidate withBounds(int l,int t,int r,int b){
            return new Candidate(label,score,margin,brightness,l,t,r,b,wholeBest,wholeSecond,wholeScore,wholeMargin,
                partBest,partScore,partMargin,refined);
        }
        String method(){return refined?"FORMA_INTEGRAL_E_PARTES":"FORMA_INTEGRAL";}
    }
    static final class Result{
        final String state;final List<Candidate> candidates;
        Result(String s,List<Candidate> c){state=s;candidates=Collections.unmodifiableList(new ArrayList<>(c));}
    }
    static boolean cropSize(int w,int h){
        return w>=120&&w<=4096&&h>=16&&h<=240&&w>=5L*h&&w<=50L*h&&w*(long)h<=1000000;
    }
    // Contrast is a candidate highlight, never proof of selected scale.
    // Require a fully recognized, strictly ordered strip and a clear gap.
    static String highlightCandidate(Result result){
        if(result==null||!"ROTULOS_VISUAIS_CANDIDATOS".equals(result.state)||result.candidates.size()<3)return "";
        int prior=-1,peak=0,second=0;String label="";
        List<String> order=Arrays.asList(LABELS);
        for(Candidate c:result.candidates){
            int index=order.indexOf(c.label);
            if(index<0||index<=prior||c.score>240||c.margin<28||c.brightness<30||c.brightness>255)return "";
            prior=index;
            if(c.brightness>peak){second=peak;peak=c.brightness;label=c.label;}
            else second=Math.max(second,c.brightness);
        }
        return peak>=170&&peak-second>=40&&peak*100L>=135L*second?label:"";
    }
    private static float at(float[] a,int w,int h,double x,double y){
        x=Math.max(0,Math.min(w-1,x));y=Math.max(0,Math.min(h-1,y));
        int l=(int)x,t=(int)y,r=Math.min(w-1,l+1),b=Math.min(h-1,t+1);
        double fx=x-l,fy=y-t;
        return (float)((1-fy)*((1-fx)*a[t*w+l]+fx*a[t*w+r])+fy*((1-fx)*a[b*w+l]+fx*a[b*w+r]));
    }
    static Shape shape(float[] a,int w,int h){return shape(a,w,h,true);}
    private static Shape shape(float[] a,int w,int h,boolean split){
        if(w<1||h<1||a.length!=w*h)return null;
        float max=0;for(float v:a)max=Math.max(max,v);
        if(max<1)return null;
        int l=w,t=h,r=-1,b=-1;
        for(int y=0;y<h;y++)for(int x=0;x<w;x++)if(a[y*w+x]>max*.18f){
            l=Math.min(l,x);r=Math.max(r,x);t=Math.min(t,y);b=Math.max(b,y);
        }
        if(r<l||b<t||r-l<2||b-t<3)return null;
        int sw=r-l+1,sh=b-t+1;
        float[] cropped=new float[sw*sh];
        for(int y=0;y<sh;y++)for(int x=0;x<sw;x++)cropped[y*sw+x]=a[(t+y)*w+l+x]/max;
        float[] normalized=new float[NW*NH];
        for(int y=0;y<NH;y++)for(int x=0;x<NW;x++)
            normalized[y*NW+x]=at(cropped,sw,sh,(x+.5)*sw/NW-.5,(y+.5)*sh/NH-.5);
        Shape[] parts=split?separatedParts(cropped,sw,sh):null;
        Arrays.fill(cropped,0);
        return new Shape(normalized,(double)sw/sh,parts);
    }
    // Use only a clearly separated pair of glyphs, never guess a cut.
    // Raw pixel data stays inside the authorized crop and is not exported.
    private static Shape[] separatedParts(float[] ink,int w,int h){
        boolean[] occupied=new boolean[w];
        for(int x=0;x<w;x++)for(int y=0;y<h;y++)if(ink[y*w+x]>.18f){occupied[x]=true;break;}
        List<int[]> columns=runs(occupied,0);
        if(columns.size()!=2)return null;
        int gap=columns.get(1)[0]-columns.get(0)[1]-1;
        if(gap<1||gap>Math.max(2,(int)Math.ceil(h*.6)))return null;
        Shape[] parts=new Shape[2];
        for(int i=0;i<2;i++){
            int[] r=columns.get(i);int width=r[1]-r[0]+1;
            float[] glyph=new float[width*h];
            for(int y=0;y<h;y++)System.arraycopy(ink,y*w+r[0],glyph,y*width,width);
            parts[i]=shape(glyph,width,h,false);Arrays.fill(glyph,0);
            if(parts[i]==null)return null;
        }
        return parts;
    }
    private static List<int[]> runs(boolean[] a,int gap){
        ArrayList<int[]> out=new ArrayList<>();
        for(int i=0;i<a.length;i++)if(a[i]){
            if(!out.isEmpty()&&i-out.get(out.size()-1)[1]<=gap+1)out.get(out.size()-1)[1]=i;
            else out.add(new int[]{i,i});
        }
        return out;
    }
    private static boolean known(String label){
        for(String l:LABELS)if(l.equals(label))return true;
        return false;
    }
    private static double distance(Shape q,Shape t){
        double sum=0;for(int i=0;i<q.map.length;i++)sum+=Math.abs(q.map[i]-t.map[i]);
        return sum/q.map.length+.10*Math.abs(Math.log(q.aspect/t.aspect));
    }
    private static int scaled(double d){return (int)Math.round(d*1000);}
    private static final class Ranking{
        String best="",second="";
        double firstScore=Double.POSITIVE_INFINITY,secondScore=Double.POSITIVE_INFINITY;
        Ranking(Map<String,Double> scores){
            for(Map.Entry<String,Double> e:scores.entrySet()){
                double v=e.getValue();
                if(v<firstScore){secondScore=firstScore;second=best;firstScore=v;best=e.getKey();}
                else if(v<secondScore){secondScore=v;second=e.getKey();}
            }
        }
        boolean complete(){return Double.isFinite(firstScore)&&Double.isFinite(secondScore);}
    }
    private static void keepBest(Map<String,Double> scores,String label,double score){
        if(!scores.containsKey(label)||score<scores.get(label))scores.put(label,score);
    }
    private static boolean focusHour(String label){
        return "3H".equals(label)||"4H".equals(label)||"5H".equals(label);
    }
    static Candidate compare(Shape q,List<Template> templates,int brightness){
        if(q==null)return new Candidate("INDEFINIDO",1000,0,brightness);
        TreeMap<String,Double> scores=new TreeMap<>();
        for(Template t:templates)if(t!=null&&t.shape!=null&&known(t.label))
            keepBest(scores,t.label,distance(q,t.shape));
        Ranking whole=new Ranking(scores);
        if(!whole.complete())return new Candidate("INDEFINIDO",1000,0,brightness);
        int ws=scaled(whole.firstScore),wm=scaled(whole.secondScore-whole.firstScore);
        String label=ws<=240&&wm>=28?whole.best:"INDEFINIDO";
        int score=ws,margin=wm,ps=-1,pm=-1;String pb="";
        boolean refined=false;
        // Only reconsider an otherwise ambiguous 3H/4H/5H. The entire
        // label must agree with the separate digit+suffix comparison.
        // A clear ordinary result is unchanged. No guessed durations.
        if("INDEFINIDO".equals(label)&&focusHour(whole.best)&&ws<=160&&wm>0&&q.parts!=null){
            TreeMap<String,Double> parts=new TreeMap<>();
            TreeMap<String,Double> worstPart=new TreeMap<>();
            for(Template t:templates)if(t!=null&&t.shape!=null&&known(t.label)&&
                    t.label.length()==2&&t.shape.parts!=null){
                double digit=distance(q.parts[0],t.shape.parts[0]),suffix=distance(q.parts[1],t.shape.parts[1]);
                double value=.75*digit+.25*suffix;
                if(!parts.containsKey(t.label)||value<parts.get(t.label)){
                    parts.put(t.label,value);worstPart.put(t.label,Math.max(digit,suffix));
                }
            }
            Ranking segmented=new Ranking(parts);
            if(segmented.complete()){
                pb=segmented.best;ps=scaled(segmented.firstScore);pm=scaled(segmented.secondScore-segmented.firstScore);
                // A nearby competitor without a usable split cannot be
                // silently excluded. All three focus labels need templates.
                boolean covered=parts.keySet().containsAll(Arrays.asList("3H","4H","5H"));
                for(Map.Entry<String,Double> e:scores.entrySet())
                    if(scaled(e.getValue()-whole.firstScore)<28&&!parts.containsKey(e.getKey()))covered=false;
                if(covered&&whole.best.equals(pb)&&ps<=160&&pm>=75&&scaled(worstPart.get(pb))<=160){
                    label=pb;score=Math.max(ws,ps);margin=pm;refined=true;
                }
            }
        }
        return new Candidate(label,score,margin,brightness,-1,-1,-1,-1,whole.best,whole.second,ws,wm,pb,ps,pm,refined);
    }
    static Result analyze(int[] pixels,int w,int h,List<Template> templates){
        if(!cropSize(w,h)||pixels==null||pixels.length!=w*h||templates==null||templates.size()>2048)
            return new Result("RECORTE_INCOMPATIVEL",Collections.emptyList());
        int[] histogram=new int[256];int opaque=0;
        for(int p:pixels)if((p>>>24)>=240){
            int r=(p>>>16)&255,g=(p>>>8)&255,b=p&255;histogram[(r+g+b)/3]++;opaque++;
        }
        if(opaque<pixels.length*.98)return new Result("TRANSPARENCIA_EXCESSIVA",Collections.emptyList());
        int total=0,bg=0;for(;bg<255;bg++){total+=histogram[bg];if(total>=opaque/2)break;}
        if(bg>100)return new Result("FUNDO_CLARO_OU_INCOMPATIVEL",Collections.emptyList());
        float[] ink=new float[pixels.length];int[] rowCount=new int[h];
        for(int y=0;y<h;y++)for(int x=0;x<w;x++){
            int p=pixels[y*w+x],r=(p>>>16)&255,g=(p>>>8)&255,b=p&255;
            if(Math.max(r,Math.max(g,b))-Math.min(r,Math.min(g,b))>70)continue;
            float v=Math.max(0,(r+g+b)/3f-bg);ink[y*w+x]=v;if(v>18)rowCount[y]++;
        }
        boolean[] rows=new boolean[h];for(int y=0;y<h;y++)rows[y]=rowCount[y]>=Math.max(5,w*.012);
        int[] best=null;int count=0,runner=0;
        for(int[] row:runs(rows,1)){
            int n=0;for(int y=row[0];y<=row[1];y++)n+=rowCount[y];
            if(n>count){runner=count;count=n;best=row;}else runner=Math.max(runner,n);
        }
        if(best==null||best[1]-best[0]+1<5||best[1]-best[0]+1>h*.8||runner>count*.45)
            return new Result("FAIXA_DE_TEXTO_NAO_UNICA",Collections.emptyList());
        int top=Math.max(0,best[0]-1),bottom=Math.min(h-1,best[1]+1),rh=bottom-top+1;
        boolean[] cols=new boolean[w];for(int x=0;x<w;x++){
            int n=0;for(int y=top;y<=bottom;y++)if(ink[y*w+x]>15)n++;
            cols[x]=n>=2;
        }
        ArrayList<Candidate> out=new ArrayList<>();
        for(int[] col:runs(cols,Math.max(2,(int)(rh*.4)))){
            int cw=col[1]-col[0]+1;if(cw<4)continue;
            if(cw>5*rh||out.size()>=12)return new Result("ROTULOS_NAO_ISOLADOS",Collections.emptyList());
            float[] glyph=new float[cw*rh];int bright=0;
            for(int y=0;y<rh;y++)for(int x=0;x<cw;x++){float v=ink[(top+y)*w+col[0]+x];glyph[y*cw+x]=v;bright=Math.max(bright,(int)v);}
            out.add(compare(shape(glyph,cw,rh),templates,bright).withBounds(col[0],top,col[1]+1,bottom+1));
        }
        Arrays.fill(ink,0);
        if(out.size()<3)return new Result("FAIXA_INSUFICIENTE",Collections.emptyList());
        return new Result("ROTULOS_VISUAIS_CANDIDATOS",out);
    }
}
