package br.dt.iqdemo;

import java.util.*;

final class ScaleTapPlanTest {
    static int n;
    static void ok(boolean x){if(!x)throw new AssertionError("Scale tap check "+(++n));n++;}
    static ScaleStripPixels.Result frame(String highlight,int shift,boolean uncertain){
        // Recognition scores from report 13; synthetic bounded geometry only.
        String[] labels={"1M","1D","2H","1H","30m","15m","5m"};
        int[] scores={90,141,94,111,113,116,147},margins={112,80,57,114,91,35,48};
        List<ScaleStripPixels.Candidate> list=new ArrayList<>();
        for(int i=0;i<7;i++){
            int l=35+i*160+shift;
            list.add(new ScaleStripPixels.Candidate(labels[i],scores[i],uncertain&&i==3?29:margins[i],labels[i].equals(highlight)?220:115,l,23,l+30,40));
        }
        return new ScaleStripPixels.Result("ROTULOS_VISUAIS_CANDIDATOS",list);
    }
    static ScaleStripPixels.Result hourFrame(String hour,String highlight,int hourMargin,int oneMargin){
        List<ScaleStripPixels.Candidate> list=new ArrayList<>(frame(highlight,0,false).candidates);
        ScaleStripPixels.Candidate h=list.get(2),o=list.get(3);
        list.set(2,new ScaleStripPixels.Candidate(hour,100,hourMargin,hour.equals(highlight)?220:115,h.left,h.top,h.right,h.bottom));
        list.set(3,new ScaleStripPixels.Candidate("1H",111,oneMargin,"1H".equals(highlight)?220:115,o.left,o.top,o.right,o.bottom));
        return new ScaleStripPixels.Result("ROTULOS_VISUAIS_CANDIDATOS",list);
    }
    static ScaleTapPlan.Target ready(ScaleTapPlan p){
        ok(p.observe(frame("2H",0,false),1232,81,7,5000,5000)==null);
        ScaleTapPlan.Target t=p.observe(frame("2H",1,false),1232,81,7,15000,15000);
        ok(t!=null&&t.x==531&&t.y==31&&t.window==7&&p.stableBefore==2);
        return t;
    }
    public static void main(String[] args){
        ScaleTapPlan p=new ScaleTapPlan();
        ScaleTapPlan.Target t=ready(p);
        ok(p.reserve(t,15050)&&p.requests==1);
        ok(!p.reserve(t,15060));
        p.dispatchResult(true);p.callback(true);
        ok(p.observe(frame("1H",0,false),1232,81,7,25100,25100)==null&&p.afterReads==1&&!p.terminal);
        ok(p.observe(frame("1H",0,false),1232,81,7,35100,35100)==null&&p.terminal&&p.afterReads==2);
        ok(p.result.equals("MUDANCA_VISUAL_PARA_1H_OBSERVADA")&&p.requests==1);
        ok(p.readyForChart(7,35101));
        ok(!p.readyForChart(8,35101));
        ok(!p.readyForChart(7,37101));
        ok(!p.readyForChart(7,35100-1));
        ok(p.observe(frame("2H",0,false),1232,81,7,40000,40000)==null);
        p=new ScaleTapPlan();t=ready(p);
        ok(!p.reserve(t,15901)&&p.requests==0);
        p=new ScaleTapPlan();t=ready(p);
        ok(p.reserve(t,15010));p.dispatchResult(false);
        ok(p.terminal&&p.result.equals("TOQUE_RECUSADO_ANDROID")&&!p.readyForChart(7,15011));
        p=new ScaleTapPlan();t=ready(p);
        ok(p.reserve(t,15010));p.dispatchResult(true);p.callback(false);
        ok(p.terminal&&p.result.equals("TOQUE_CANCELADO_ANDROID"));
        p=new ScaleTapPlan();t=ready(p);
        ok(p.reserve(t,15010));p.dispatchResult(true);p.callback(true);
        p.resetReadback();ok(p.terminal&&p.result.equals("CONTEXTO_PERDIDO_APOS_TOQUE"));
        p=new ScaleTapPlan();
        ok(p.observe(frame("1H",0,false),1232,81,7,5000,5000)==null);
        ok(p.observe(frame("1H",0,false),1232,81,7,15000,15000)==null&&p.terminal&&p.requests==0&&p.result.equals("JA_EM_1H_CANDIDATO"));
        ok(p.readyForChart(7,15001)&&!p.readyForChart(8,15001));
        p=new ScaleTapPlan();
        ok(p.observe(frame("30m",0,false),1232,81,7,5000,5000)==null);
        ok(p.observe(frame("30m",0,false),1232,81,7,15000,15000)==null&&p.terminal&&p.requests==0&&!p.readyForChart(7,15001));
        p=new ScaleTapPlan();
        ok(p.observe(frame("2H",0,false),1232,81,7,5000,5000)==null);
        ok(p.observe(frame("2H",8,false),1232,81,7,15000,15000)==null&&p.stableBefore==1);
        p=new ScaleTapPlan();
        ok(p.observe(frame("2H",0,true),1232,81,7,5000,5000)==null&&p.stableBefore==0);
        ok(p.observe(frame("2H",0,false),1232,81,7,15000,15000)==null);
        ok(p.observe(frame("2H",0,false),1232,81,7,25000,25000)==null&&p.terminal&&p.requests==0);
        p=new ScaleTapPlan();
        ok(p.observe(frame("2H",0,false),1232,81,7,5000,5000)==null);
        ok(p.observe(frame("2H",0,false),1232,81,8,15000,15000)==null&&p.stableBefore==1);
        p=new ScaleTapPlan();t=ready(p);ok(p.reserve(t,15010));p.dispatchResult(true);p.callback(true);
        ok(p.observe(frame("2H",0,false),1232,81,7,25100,25100)==null&&p.afterReads==0);
        p.ended();ok(p.result.equals("ALTERACAO_NAO_CONFIRMADA")&&p.requests==1&&!p.readyForChart(7,25101));
        // Integrated preparation: shorter cadence and correction from 30m.
        p=new ScaleTapPlan(true);
        ok(p.observe(frame("30m",0,false),1232,81,7,1000,1000)==null);
        ok(p.observe(frame("30m",0,false),1232,81,7,2000,2000)==null&&p.stableBefore==1);
        t=p.observe(frame("30m",0,false),1232,81,7,4000,4000);
        ok(t!=null&&p.stableBefore==2&&p.reserve(t,4050));
        ok(!p.reserve(t,4051));
        p.dispatchResult(true);p.callback(true);
        ok(p.observe(frame("1H",0,false),1232,81,7,7100,7100)==null&&!p.terminal&&p.afterReads==1);
        ok(p.observe(frame("1H",0,false),1232,81,7,10100,10100)==null&&p.terminal&&p.readyForChart(7,10101));
        ok(!p.readyForChart(8,10101)&&p.requests==1);
        p=new ScaleTapPlan(true);
        ok(p.observe(frame("1H",0,false),1232,81,7,1000,1000)==null);
        ok(p.observe(frame("1H",0,false),1232,81,7,4000,4000)==null&&p.terminal&&p.requests==0&&p.readyForChart(7,4001));
        p=new ScaleTapPlan(true);
        ok(p.observe(frame("30m",0,false),1232,81,7,1000,1000)==null);
        t=p.observe(frame("30m",0,false),1232,81,7,4000,4000);
        ok(t!=null&&p.reserve(t,4050));p.dispatchResult(true);p.callback(true);
        ok(p.observe(frame("30m",0,false),1232,81,7,7100,7100)==null&&p.afterReads==0);
        p.ended();ok(!p.readyForChart(7,7101)&&p.requests==1);
        // Reports M5/M10: persistent ambiguous third label. Never lower
        // recognition requirements, and distinguish ambiguity from timing.
        List<ScaleStripPixels.Candidate> unknown=new ArrayList<>(frame("2H",0,false).candidates);
        ScaleStripPixels.Candidate old=unknown.get(2);
        unknown.set(2,new ScaleStripPixels.Candidate("INDEFINIDO",135,2,220,old.left,old.top,old.right,old.bottom));
        ScaleStripPixels.Result unresolved=new ScaleStripPixels.Result("ROTULOS_VISUAIS_CANDIDATOS",unknown);
        p=new ScaleTapPlan(true);
        for(long tm:new long[]{1000,4300,7600,10900})
            ok(p.observe(unresolved,1232,81,7,tm,tm)==null&&p.requests==0&&!p.terminal);
        ok(p.observe(unresolved,1232,81,7,14200,14200)==null&&p.terminal&&p.requests==0&&
            "FAIXA_OU_ALVO_NAO_VALIDADO_NO_PRAZO".equals(p.result)&&!p.readyForChart(7,14201));
        // M10 never taps 1H, preserves a stable 3H or observed higher hour
        // scale, and only taps a uniquely recognized eligible hour glyph.
        for(String hour:new String[]{"3H","4H","5H","10H","20H"}){
            for(boolean finalPhase:new boolean[]{false,true}){
                p=new ScaleTapPlan(true,600,finalPhase);
                ScaleStripPixels.Result compatible=hourFrame(hour,hour,33,114);
                ok(p.observe(compatible,1232,81,7,1000,1000)==null);
                ok(p.observe(compatible,1232,81,7,4000,4000)==null&&p.requests==0&&p.readyForChart(7,4001)&&hour.equals(p.observedScale));
                ok(!p.permitsLabel("1H",600,finalPhase,true)&&!p.permitsLabel("2H",600,finalPhase,true));
            }
        }
        p=new ScaleTapPlan(true,600,false);
        ScaleStripPixels.Result weak=hourFrame("3H","1H",33,114);
        ok(p.observe(weak,1232,81,7,1000,1000)==null);
        ok(p.observe(weak,1232,81,7,4000,4000)==null&&p.terminal&&p.requests==0&&!p.readyForChart(7,4001));
        p=new ScaleTapPlan(true,600,false);
        ScaleStripPixels.Result strong=hourFrame("3H","1H",90,114);
        ok(p.observe(strong,1232,81,7,1000,1000)==null);
        t=p.observe(strong,1232,81,7,4000,4000);
        ok(t!=null&&t.label.equals("3H")&&p.reserve(t,4050));
        ok(!p.permitsLabel("3H",300,false,true)&&!p.permitsLabel("3H",600,true,true));
        p.dispatchResult(true);p.callback(true);
        ok(p.observe(hourFrame("3H","3H",90,114),1232,81,7,7100,7100)==null&&!p.terminal);
        ok(p.observe(hourFrame("3H","3H",90,114),1232,81,7,10100,10100)==null&&p.readyForChart(7,10101)&&p.observedScale.equals("3H"));
        // M5: 2H is the only authorized gesture. Keep a stable 2H, or
        // preserve an already observed hour-scale alternative if unavailable.
        ok(ScaleTapPlan.preferredScale(60).equals("1H")&&ScaleTapPlan.preferredScale(300).equals("2H")&&ScaleTapPlan.preferredScale(600).equals("3H"));
        for(boolean finalPhase:new boolean[]{false,true}){
            p=new ScaleTapPlan(true,300,finalPhase);
            ScaleStripPixels.Result preferred=hourFrame("2H","2H",50,114);
            ok(p.observe(preferred,1232,81,7,1000,1000)==null);
            ok(p.observe(preferred,1232,81,7,4000,4000)==null&&p.requests==0&&p.readyForChart(7,4001)&&p.observedScale.equals("2H"));
            ok(p.permitsLabel("2H",300,finalPhase,true)&&!p.permitsLabel("1H",300,finalPhase,true)&&!p.permitsLabel("3H",300,finalPhase,true));
            p=new ScaleTapPlan(true,300,finalPhase);
            ScaleStripPixels.Result alternate=hourFrame("10H","10H",50,114);
            ok(p.observe(alternate,1232,81,7,1000,1000)==null);
            ok(p.observe(alternate,1232,81,7,4000,4000)==null&&p.requests==0&&p.readyForChart(7,4001)&&p.observedScale.equals("10H"));
            ok(p.finalStatus().equals("PERIODO_E_ESCALA_ALTERNATIVA_OBSERVADOS"));
            p=new ScaleTapPlan(true,300,finalPhase);
            ScaleStripPixels.Result smaller=hourFrame("2H","1H",90,114);
            ok(p.observe(smaller,1232,81,7,1000,1000)==null);
            t=p.observe(smaller,1232,81,7,4000,4000);
            ok(t!=null&&t.label.equals("2H")&&p.reserve(t,4050)&&!p.reserve(t,4051));
            p.dispatchResult(true);p.callback(true);
            ok(p.observe(preferred,1232,81,7,7100,7100)==null&&!p.terminal);
            ok(p.observe(preferred,1232,81,7,10100,10100)==null&&p.readyForChart(7,10101)&&p.observedScale.equals("2H"));
            ok(p.finalStatus().equals("PERIODO_E_ESCALA_FINAL_2H_OBSERVADOS"));
        }
        // No force click on 2H with insufficient confidence, or success
        // claim for a minute-scale M5 alternative when 2H is absent.
        p=new ScaleTapPlan(true,300,true);
        ScaleStripPixels.Result weakTwo=hourFrame("2H","1H",40,114);
        ok(p.observe(weakTwo,1232,81,7,1000,1000)==null);
        ok(p.observe(weakTwo,1232,81,7,4000,4000)==null&&p.requests==0&&p.readyForChart(7,4001)&&p.observedScale.equals("1H"));
        p=new ScaleTapPlan(true,300,false);
        ScaleStripPixels.Result tooSmall=hourFrame("10H","30m",50,114);
        ok(p.observe(tooSmall,1232,81,7,1000,1000)==null);
        ok(p.observe(tooSmall,1232,81,7,4000,4000)==null&&p.terminal&&p.requests==0&&!p.readyForChart(7,4001));
        p=new ScaleTapPlan(true,300,true);
        ScaleStripPixels.Result initialTwo=hourFrame("2H","1H",90,114);
        ok(p.observe(initialTwo,1232,81,7,1000,1000)==null);
        t=p.observe(initialTwo,1232,81,7,4000,4000);
        ok(t!=null&&p.reserve(t,4050));p.dispatchResult(true);p.callback(true);
        ScaleStripPixels.Result afterAlternate=hourFrame("10H","10H",50,114);
        ok(p.observe(afterAlternate,1232,81,7,7100,7100)==null&&!p.terminal);
        ok(p.observe(afterAlternate,1232,81,7,10100,10100)==null&&p.readyForChart(7,10101)&&p.requests==1&&p.observedScale.equals("10H"));
        ok(p.finalStatus().equals("PERIODO_E_ESCALA_ALTERNATIVA_OBSERVADOS"));
        // A newly refined hour can be observed but must never be a direct
        // target of a gesture, even when its component margin is high.
        for(String hour:new String[]{"3H","4H","5H"}){
            for(String activeHour:new String[]{hour,"1H"}){
                p=new ScaleTapPlan(true,600,false);
                List<ScaleStripPixels.Candidate> refinedStrip=new ArrayList<>(hourFrame(hour,activeHour,90,114).candidates);
                ScaleStripPixels.Candidate refinedHour=refinedStrip.get(2);
                refinedStrip.set(2,new ScaleStripPixels.Candidate(hour,124,90,refinedHour.brightness,
                    refinedHour.left,refinedHour.top,refinedHour.right,refinedHour.bottom,hour,"6H",124,10,hour,100,90,true));
                ScaleStripPixels.Result refinedFrame=new ScaleStripPixels.Result("ROTULOS_VISUAIS_CANDIDATOS",refinedStrip);
                ok(p.observe(refinedFrame,1232,81,7,1000,1000)==null);
                ok(p.observe(refinedFrame,1232,81,7,4000,4000)==null&&p.requests==0&&p.terminal);
                ok(p.readyForChart(7,4001)==hour.equals(activeHour));
            }
        }
        System.out.println(n+" isolated and integrated scale tap checks passed");
    }
}
