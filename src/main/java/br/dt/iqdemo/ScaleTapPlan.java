package br.dt.iqdemo;

import java.util.*;

// One specifically authorized chart-scale experiment. No generic gesture API.
// All coordinates come from a freshly classified, bounded visual crop.
final class ScaleTapPlan {
    static final String TARGET="1H";
    static final long LAST_TAP_MS=22000L,MIN_READ_GAP_MS=9000L;
    static final long FAST_INTERVAL_MS=3000L,FAST_READ_GAP_MS=2500L;
    private final boolean integrated,finalStage;
    private final int period;
    final String preferred;
    String observedScale="",requestedScale="";
    private String postKey="";
    private int[] postGeometry;
    ScaleTapPlan(){this(false);}
    ScaleTapPlan(boolean integrated){this(integrated,60,false);}
    ScaleTapPlan(boolean integrated,int period,boolean finalStage){
        if(period!=60&&period!=300&&period!=600||!integrated&&(period!=60||finalStage))
            throw new IllegalArgumentException("Perfil visual invalido");
        this.integrated=integrated;this.period=period;this.finalStage=finalStage;
        preferred=preferredScale(period);
    }
    static String preferredScale(int period){return period==600?"3H":period==300?"2H":"1H";}
    private static boolean longHourScale(String label){
        return Arrays.asList("3H","4H","5H","6H","8H","10H","12H","18H","20H").contains(label);
    }
    private boolean compatibleObservation(String label){
        if(period==600)return longHourScale(label);
        // M5 prefers 2H (user-tested). 1H was already observed during
        // preparation; preserve it or a recognized larger hourly alternative
        // only if the preferred label is unavailable or cannot be retained.
        if(period==300)return TARGET.equals(label)||"2H".equals(label)||longHourScale(label);
        return TARGET.equals(label)||longHourScale(label)||"2H".equals(label)||"30m".equals(label);
    }
    boolean permitsLabel(String label,int selectedPeriod,boolean finalPhase,boolean integratedSession){
        return integrated==integratedSession&&period==selectedPeriod&&finalStage==finalPhase&&
            (period==600?longHourScale(label):preferred.equals(label));
    }
    private boolean fallbackAllowed(){return integrated&&(period==300||period==600||finalStage);}
    String finalStatus(){
        return preferred.equals(observedScale)?"PERIODO_E_ESCALA_FINAL_"+preferred+"_OBSERVADOS":
            "PERIODO_E_ESCALA_ALTERNATIVA_OBSERVADOS";
    }
    private long readGap(){return integrated?FAST_READ_GAP_MS:MIN_READ_GAP_MS;}
    static final class Target {
        final int x,y,w,h,window;
        final long observedAt;
        final String label;
        private Target(int x,int y,int w,int h,int window,long now,String label){
            this.x=x;this.y=y;this.w=w;this.h=h;this.window=window;observedAt=now;this.label=label;
        }
    }
    private String priorKey="";
    private long priorMs=-1;
    private int priorWindow=-1;
    private int[] priorGeometry;
    private Target issued;
    int stableBefore,afterReads,requests;
    boolean accepted,completed,terminal;
    String result="AGUARDANDO_LEITURAS",before="",after="";
    private static boolean validBox(ScaleStripPixels.Candidate c,int w,int h){
        return c.left>=2&&c.top>=1&&c.right<=w-2&&c.bottom<=h-1&&c.right-c.left>=4&&c.bottom-c.top>=5&&
            c.right-c.left<=5L*(c.bottom-c.top)&&c.bottom-c.top<=h*.85;
    }
    private static boolean stripProfile(ScaleStripPixels.Result r,int w,int h){
        if(!ScaleStripPixels.cropSize(w,h)||r==null||r.candidates.size()!=7||ScaleStripPixels.highlightCandidate(r).isEmpty())return false;
        List<ScaleStripPixels.Candidate> c=r.candidates;
        if(!"1M".equals(c.get(0).label)||!TARGET.equals(c.get(3).label)||!"30m".equals(c.get(4).label)||
            !"15m".equals(c.get(5).label)||!"5m".equals(c.get(6).label))return false;
        int[] spacing=new int[6];int prevCenter=0;
        for(int i=0;i<c.size();i++){
            ScaleStripPixels.Candidate v=c.get(i);
            if(!validBox(v,w,h)||v.score>200||v.margin<28)return false;
            int center=(v.left+v.right)/2;
            if(i>0){
                ScaleStripPixels.Candidate prev=c.get(i-1);
                if(v.left-prev.right<Math.max(3,v.bottom-v.top)||Math.abs(v.top-prev.top)>2||Math.abs(v.bottom-prev.bottom)>2)return false;
                spacing[i-1]=center-prevCenter;
            }
            prevCenter=center;
        }
        int min=Arrays.stream(spacing).min().orElse(0),max=Arrays.stream(spacing).max().orElse(0);
        if(min<=0||max>min*1.45)return false;
        return true;
    }
    private static boolean confidentTarget(ScaleStripPixels.Candidate c){
        // Segment-assisted observations remain experimental. Do not use
        // their margin as authorization to touch that label.
        return !c.refined&&c.score<=160&&c.margin>=75;
    }
    private boolean profile(ScaleStripPixels.Result r,int w,int h){
        return stripProfile(r,w,h)&&(fallbackAllowed()||confidentTarget(r.candidates.get(3)));
    }
    private static String key(ScaleStripPixels.Result r){
        StringBuilder b=new StringBuilder(ScaleStripPixels.highlightCandidate(r));
        for(ScaleStripPixels.Candidate c:r.candidates)b.append('|').append(c.label);
        return b.toString();
    }
    private static int[] geometry(ScaleStripPixels.Result r,int w,int h){
        int[] a=new int[2+r.candidates.size()*4];a[0]=w;a[1]=h;int i=2;
        for(ScaleStripPixels.Candidate c:r.candidates){a[i++]=c.left;a[i++]=c.top;a[i++]=c.right;a[i++]=c.bottom;}
        return a;
    }
    private static boolean near(int[] a,int[] b){
        if(a==null||b==null||a.length!=b.length||a[0]!=b[0]||a[1]!=b[1])return false;
        for(int i=2;i<a.length;i++)if(Math.abs(a[i]-b[i])>3)return false;
        return true;
    }
    void resetReadback(){
        if(terminal)return;
        if(requests>0){afterReads=0;finish("CONTEXTO_PERDIDO_APOS_TOQUE");}
        else {priorKey="";priorGeometry=null;priorMs=-1;priorWindow=-1;stableBefore=0;issued=null;}
    }
    private void finish(String value){terminal=true;result=value;issued=null;}
    void blocked(String value){if(!terminal)finish(value);}
    Target observe(ScaleStripPixels.Result r,int w,int h,int window,long now,long elapsed){
        if(terminal)return null;
        String highlight=ScaleStripPixels.highlightCandidate(r);
        if(requests>0){
            if(!completed){finish("TOQUE_SEM_CALLBACK_CONFIRMADO");return null;}
            after=highlight;
            boolean exact=requestedScale.equals(highlight);
            boolean alternative=fallbackAllowed()&&compatibleObservation(highlight);
            if((exact||alternative)&&window==priorWindow&&r!=null&&r.candidates.size()>=3&&(!integrated||profile(r,w,h))){
                String k=key(r);int[] g=geometry(r,w,h);
                if(!k.equals(postKey)||!near(g,postGeometry)){
                    afterReads=0;postKey=k;postGeometry=g;
                }
                if(priorMs>=0&&now-priorMs>=readGap())afterReads++;
                priorMs=now;
                if(afterReads>=2){
                    observedScale=highlight;
                    finish(exact?"MUDANCA_VISUAL_PARA_"+requestedScale+"_OBSERVADA":"ESCALA_ALTERNATIVA_APOS_TOQUE_ESTAVEL");
                }
            }else{afterReads=0;priorMs=now;postKey="";postGeometry=null;result="AGUARDANDO_CONFIRMACAO_"+requestedScale;}
            return null;
        }
        if(elapsed>(integrated?12000L:LAST_TAP_MS)){
            // Distinguish persistent recognition failure from a valid target
            // arriving too late. Keep the exact same time and action limits.
            finish("FAIXA_OU_ALVO_NAO_VALIDADO".equals(result)&&stableBefore==0?
                "FAIXA_OU_ALVO_NAO_VALIDADO_NO_PRAZO":"TEMPO_INSUFICIENTE_PARA_RELER");
            return null;
        }
        if(window<0||!profile(r,w,h)){resetReadback();result="FAIXA_OU_ALVO_NAO_VALIDADO";return null;}
        String k=key(r);int[] g=geometry(r,w,h);
        boolean matches=k.equals(priorKey)&&window==priorWindow&&near(g,priorGeometry);
        if(!matches){stableBefore=1;priorKey=k;priorGeometry=g;priorWindow=window;priorMs=now;result="PRIMEIRA_LEITURA_VALIDA";return null;}
        if(now-priorMs<readGap())return null;
        stableBefore++;
        priorMs=now;before=highlight;
        if(preferred.equals(highlight)){
            observedScale=highlight;finish("JA_EM_"+preferred+"_CANDIDATO");return null;
        }
        // M10 must never be forced to 1H. Keep an already observed compatible
        // hourly scale rather than move a dynamic scale button unnecessarily.
        if(period==600&&compatibleObservation(highlight)){
            observedScale=highlight;finish("ESCALA_ALTERNATIVA_ESTAVEL");return null;
        }
        List<ScaleStripPixels.Candidate> labels=r.candidates;
        // Only the known hour-scale slot or the original exact 1H slot.
        // For M5 the eligible gesture is exactly 2H, never another label.
        ScaleStripPixels.Candidate c=labels.get(period==60?3:2);
        boolean allowed=period==600?longHourScale(c.label):preferred.equals(c.label);
        if(!allowed||!confidentTarget(c)){
            if(fallbackAllowed()&&compatibleObservation(highlight)){
                observedScale=highlight;finish("ESCALA_ALTERNATIVA_ESTAVEL");
            }else finish("ESCALA_COMPATIVEL_NAO_DISPONIVEL_COM_CONFIANCA");
            return null;
        }
        if(period==60&&!highlight.equals(labels.get(0).label)&&!highlight.equals(labels.get(1).label)&&!highlight.equals(labels.get(2).label)&&
            !(integrated&&("30m".equals(highlight)||"15m".equals(highlight)||"5m".equals(highlight)))){
            finish("ESCALA_ATUAL_NAO_MAIOR_QUE_1H");return null;
        }
        requestedScale=c.label;
        issued=new Target((c.left+c.right)/2,(c.top+c.bottom)/2,w,h,window,now,c.label);
        result="ALVO_"+requestedScale+"_ESTAVEL";
        return issued;
    }
    boolean reserve(Target t,long now){
        if(terminal||requests!=0||t==null||t!=issued||!requestedScale.equals(t.label)||
            !permitsLabel(t.label,period,finalStage,integrated)||stableBefore<2||now<t.observedAt||now-t.observedAt>900)return false;
        issued=null;requests=1;priorMs=now;result="TOQUE_SOLICITADO";return true;
    }
    void dispatchResult(boolean ok){if(requests!=1||terminal)return;accepted=ok;if(!ok)finish("TOQUE_RECUSADO_ANDROID");}
    void callback(boolean ok){if(requests!=1||terminal)return;completed=ok;if(!ok)finish("TOQUE_CANCELADO_ANDROID");else result="TOQUE_CONCLUIDO_AGUARDANDO_RELEITURA";}
    // A fresh, same-window, successful visual result may permit a separately
    // authorized chart-only second stage. No coordinates leave this plan.
    boolean readyForChart(int window,long now){
        if(!terminal||window<0||priorWindow!=window||priorMs<0||now<priorMs||now-priorMs>2000L||stableBefore<2)return false;
        if(!compatibleObservation(observedScale))return false;
        if(requests==0)return observedScale.equals(before)&&
            (("JA_EM_"+preferred+"_CANDIDATO").equals(result)&&preferred.equals(before)||
            fallbackAllowed()&&"ESCALA_ALTERNATIVA_ESTAVEL".equals(result));
        return requests==1&&accepted&&completed&&afterReads>=2&&observedScale.equals(after)&&!before.isEmpty()&&
            (("MUDANCA_VISUAL_PARA_"+requestedScale+"_OBSERVADA").equals(result)&&requestedScale.equals(after)&&!requestedScale.equals(before)||
            fallbackAllowed()&&"ESCALA_ALTERNATIVA_APOS_TOQUE_ESTAVEL".equals(result));
    }
    void ended(){if(!terminal)finish(requests>0?"ALTERACAO_NAO_CONFIRMADA":"SEM_TOQUE_VALIDADO");}
}
