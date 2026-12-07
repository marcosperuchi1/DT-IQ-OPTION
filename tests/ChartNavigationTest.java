package br.dt.iqdemo;
public final class ChartNavigationTest{
    static int checks;static void ok(boolean b){if(!b)throw new AssertionError("navigation "+(checks+1));checks++;}
    static int frame(ChartNavigation n,long t,boolean menu,String selected){
        return n.step(t,7,true,true,true,menu,false,!menu,selected,true,menu);
    }
    static int pframe(ChartNavigation n,long t,boolean menu,ChartNavigation.IntervalView v){
        return n.step(t,7,true,true,true,menu,false,!menu,menu?"VELAS":"",true,menu,v);
    }
    static java.util.TreeMap<Integer,Integer> centers(int... pairs){
        java.util.TreeMap<Integer,Integer> out=new java.util.TreeMap<>();
        for(int i=0;i<pairs.length;i+=2)out.put(pairs[i],pairs[i+1]);
        return out;
    }
    public static void main(String[] a){
        // The lower chart scale is distinct from the candle duration.
        ok(ChartNavigation.scaleToken("2H",null).equals("2H"));
        ok(ChartNavigation.scaleToken("1M","").equals("1M"));
        ok(ChartNavigation.scaleToken("1m","1m").equals("1m"));
        ok(ChartNavigation.scaleToken("1m","1M").isEmpty());
        ok(ChartNavigation.scaleToken("1\u202fH",null).equals("1H"));
        ok(ChartNavigation.scaleToken("1:00",null).isEmpty());
        ok(ChartNavigation.scaleToken("Saldo 2H",null).isEmpty());
        ok(ChartNavigation.scaleStripBounds(1068,448,230,395,333,445,437,400,504,443));
        ok(!ChartNavigation.scaleStripBounds(1068,448,230,395,333,445,230,400,333,443));
        ok(!ChartNavigation.scaleStripBounds(1068,448,230,395,333,445,437,20,504,63));
        ok(!ChartNavigation.scaleStripBounds(1068,448,230,395,333,445,1030,400,1100,443));
        ok(!ChartNavigation.scaleStripBounds(1068,448,230,80,333,130,437,85,504,128));
        // Broader read-only discovery includes grouped controls slightly above the selector.
        ok(ChartNavigation.scaleBandCandidate(1068,448,230,395,333,445,437,365,530,405));
        ok(!ChartNavigation.scaleStripBounds(1068,448,230,395,333,445,437,365,530,405));
        ok(ChartNavigation.scaleBandCandidate(1068,448,230,395,333,445,310,390,550,445));
        ok(!ChartNavigation.scaleBandCandidate(1068,448,230,395,333,445,20,390,120,445));
        ok(!ChartNavigation.scaleBandCandidate(1068,448,230,395,333,445,437,250,530,290));
        ok(!ChartNavigation.scaleBandCandidate(1068,448,230,395,333,445,437,380,1060,445));
        ok(!ChartNavigation.scaleBandCandidate(1068,448,230,395,333,445,437,350,530,448));
        ok(!ChartNavigation.scaleBandCandidate(1068,448,230,395,333,445,1040,390,1100,445));
        ChartNavigation scaleOnly=new ChartNavigation("VELAS",0,60);
        scaleOnly.recordScale(800,"ROTULOS_CANDIDATOS=2H");
        ok(scaleOnly.scaleReadings.size()==1&&scaleOnly.attempts==0&&scaleOnly.periodRequests==0);
        for(int i=0;i<50;i++)scaleOnly.recordScale(900+i,"SEM_ROTULOS_NATIVOS_NA_FAIXA");
        ok(scaleOnly.scaleReadings.size()==40&&scaleOnly.attempts==0);
        // Actual 0.20.2 report: primary includes 4H at the clipped right
        // edge; mirror stops at 2H. Positions are relative to each list.
        java.util.TreeMap<Integer,Integer> longMain=centers(300,0,600,60,900,180,1800,304,3600,424,7200,544,14400,604);
        java.util.TreeMap<Integer,Integer> longMirror=centers(300,0,600,60,900,184,1800,304,3600,424,7200,544);
        ok(ChartNavigation.scrollDirection(longMain,longMirror,60)==ChartNavigation.SCROLL_PREV);
        ok(ChartNavigation.scrollDirection(longMirror,longMain,60)==ChartNavigation.SCROLL_PREV);
        ok(ChartNavigation.scrollDirection(longMain,longMirror,14400)==ChartNavigation.WAIT);
        ok(ChartNavigation.scrollDirection(longMain,longMirror,1200)==ChartNavigation.WAIT);
        ok(ChartNavigation.scrollDirection(longMain,longMirror,28800)==ChartNavigation.SCROLL_NEXT);
        ok(ChartNavigation.scrollDirection(centers(1,4,5,60,10,100),centers(1,4,5,60,10,100),60)==ChartNavigation.SCROLL_NEXT);
        ok(ChartNavigation.scrollDirection(longMain,centers(300,0,900,180,1800,304,3600,424,7200,544),60)==ChartNavigation.WAIT);
        ok(ChartNavigation.scrollDirection(longMain,centers(300,0,600,60,900,210,1800,304,3600,424,7200,544),60)==ChartNavigation.WAIT);
        ok(ChartNavigation.scrollDirection(centers(300,0,600,60,900,20),centers(300,0,600,60,900,20),60)==ChartNavigation.WAIT);
        ok(ChartNavigation.scrollDirection(longMain,centers(1800,304,3600,424,7200,544),60)==ChartNavigation.WAIT);
        ok(ChartNavigation.scrollDirection(centers(5,30,10,60),centers(10,60,15,90),60)==ChartNavigation.WAIT);
        ok(ChartNavigation.scrollDirection(centers(1,0,5,20,10,40,15,60),centers(5,20,10,40,15,60),60)==ChartNavigation.SCROLL_NEXT);
        ChartNavigation n=new ChartNavigation("LINHA",0);
        ok(frame(n,1000,false,"")==0);ok(frame(n,1800,false,"")==0);ok(frame(n,2600,false,"")==ChartNavigation.OPEN);
        n.acknowledge(ChartNavigation.OPEN,true,2600);
        ok(frame(n,3400,true,"VELAS")==0);ok(frame(n,4200,true,"VELAS")==0);ok(frame(n,5000,true,"VELAS")==ChartNavigation.SELECT);
        n.acknowledge(ChartNavigation.SELECT,true,5000);
        ok(frame(n,5800,false,"")==0);ok(frame(n,6600,false,"")==0);ok(frame(n,7400,false,"")==ChartNavigation.REOPEN);
        n.acknowledge(ChartNavigation.REOPEN,true,7400);
        ok(frame(n,8200,true,"LINHA")==0);ok(frame(n,9000,true,"LINHA")==0);
        ok(frame(n,9800,true,"LINHA")==ChartNavigation.CLOSE&&n.typeConfirmed&&!n.menuClosedConfirmed&&n.attempts==4&&n.accepted==3);
        n.acknowledge(ChartNavigation.CLOSE,true,9800);
        ok(frame(n,10600,false,"")==ChartNavigation.WAIT);
        ok(frame(n,11400,false,"")==ChartNavigation.WAIT);
        ok(frame(n,12200,false,"")==ChartNavigation.END&&n.menuClosedConfirmed&&n.result.equals("ALTERACAO_VISUAL_CONFIRMADA_MENU_FECHADO")&&n.accepted==4);
        ok(frame(n,13000,false,"")==ChartNavigation.END&&n.attempts==4);
        ChartNavigation same=new ChartNavigation("VELAS",0);
        frame(same,1000,false,"");frame(same,2000,false,"");frame(same,3000,false,"");same.acknowledge(ChartNavigation.OPEN,true,3000);
        frame(same,4000,true,"VELAS");frame(same,5000,true,"VELAS");
        ok(frame(same,6000,true,"VELAS")==ChartNavigation.CLOSE&&same.attempts==2&&same.typeConfirmed);
        same.acknowledge(ChartNavigation.CLOSE,true,6000);
        frame(same,7000,false,"");frame(same,8000,false,"");
        ok(frame(same,9000,false,"")==ChartNavigation.END&&same.menuClosedConfirmed&&same.result.equals("TIPO_JA_SELECIONADO_MENU_FECHADO"));
        ChartNavigation bad=new ChartNavigation("VELAS",0);
        ok(bad.step(1000,7,true,false,true,false,false,true,"",true,false)==ChartNavigation.END&&bad.attempts==0);
        ChartNavigation lost=new ChartNavigation("LINHA",0);
        frame(lost,1000,false,"");
        ok(lost.missing(1200)==ChartNavigation.END&&lost.attempts==0);
        ChartNavigation denied=new ChartNavigation("LINHA",0);
        frame(denied,1000,false,"");frame(denied,2000,false,"");frame(denied,3000,false,"");denied.acknowledge(ChartNavigation.OPEN,false,3000);
        ok(denied.done&&denied.accepted==0&&denied.attempts==1);
        ChartNavigation other=new ChartNavigation("LINHA",0);
        ok(other.step(1000,7,true,true,true,false,true,true,"",true,false)==ChartNavigation.END&&other.attempts==0);
        try{new ChartNavigation("COMPRA",0);throw new AssertionError("arbitrary action");}catch(IllegalArgumentException expected){checks++;}
        ChartNavigation loading=new ChartNavigation("LINHA",0);
        ok(loading.loading(634)==ChartNavigation.WAIT&&loading.attempts==0&&loading.window==-1&&loading.loadingFrames==1);
        ok(loading.loading(1500)==ChartNavigation.WAIT&&loading.accepted==0);
        ok(frame(loading,3000,false,"")==ChartNavigation.WAIT);
        ok(frame(loading,3800,false,"")==ChartNavigation.WAIT);
        ok(frame(loading,4600,false,"")==ChartNavigation.OPEN&&loading.attempts==1);
        ChartNavigation slow=new ChartNavigation("LINHA",0);
        ok(slow.loading(19999)==ChartNavigation.WAIT&&slow.attempts==0);
        ok(slow.loading(20000)==ChartNavigation.END&&slow.attempts==0&&slow.result.equals("TEMPO_CARREGAMENTO_SEM_CONTEXTO"));
        ChartNavigation resumed=new ChartNavigation("LINHA",0);
        frame(resumed,1000,false,"");
        ok(resumed.loading(1500)==ChartNavigation.END&&resumed.attempts==0&&resumed.result.equals("CARREGAMENTO_APOS_CONTEXTO"));
        ChartNavigation restricted=new ChartNavigation("LINHA",0);
        restricted.loading(634);
        ok(restricted.step(2000,7,true,false,true,false,false,true,"",true,false)==ChartNavigation.END&&restricted.attempts==0);
        // Actual observed path: menu stays open after type selection.
        ChartNavigation open=new ChartNavigation("LINHA",0);
        frame(open,1000,false,"");frame(open,2000,false,"");frame(open,3000,false,"");open.acknowledge(ChartNavigation.OPEN,true,3000);
        frame(open,4000,true,"VELAS");frame(open,5000,true,"VELAS");frame(open,6000,true,"VELAS");open.acknowledge(ChartNavigation.SELECT,true,6000);
        frame(open,7000,true,"LINHA");frame(open,8000,true,"LINHA");
        ok(frame(open,9000,true,"LINHA")==ChartNavigation.CLOSE&&open.attempts==3&&open.typeConfirmed);
        open.acknowledge(ChartNavigation.CLOSE,true,9000);
        ok(frame(open,10000,true,"LINHA")==ChartNavigation.WAIT&&!open.menuClosedConfirmed);
        frame(open,11000,false,"");frame(open,12000,false,"");
        ok(frame(open,13000,false,"")==ChartNavigation.END&&open.menuClosedConfirmed&&open.attempts==3);
        ChartNavigation noClose=new ChartNavigation("VELAS",0);
        frame(noClose,1000,false,"");frame(noClose,2000,false,"");frame(noClose,3000,false,"");noClose.acknowledge(ChartNavigation.OPEN,true,3000);
        frame(noClose,4000,true,"VELAS");frame(noClose,5000,true,"VELAS");
        ok(noClose.step(6000,7,true,true,true,true,false,false,"VELAS",false,false)==ChartNavigation.END&&noClose.typeConfirmed&&!noClose.menuClosedConfirmed&&noClose.attempts==1);
        ChartNavigation refused=new ChartNavigation("VELAS",0);
        frame(refused,1000,false,"");frame(refused,2000,false,"");frame(refused,3000,false,"");refused.acknowledge(ChartNavigation.OPEN,true,3000);
        frame(refused,4000,true,"VELAS");frame(refused,5000,true,"VELAS");frame(refused,6000,true,"VELAS");
        refused.acknowledge(ChartNavigation.CLOSE,false,6000);
        ok(refused.done&&refused.typeConfirmed&&!refused.menuClosedConfirmed&&refused.attempts==2);
        ChartNavigation stuck=new ChartNavigation("VELAS",0);
        frame(stuck,1000,false,"");frame(stuck,2000,false,"");frame(stuck,3000,false,"");stuck.acknowledge(ChartNavigation.OPEN,true,3000);
        frame(stuck,4000,true,"VELAS");frame(stuck,5000,true,"VELAS");frame(stuck,6000,true,"VELAS");stuck.acknowledge(ChartNavigation.CLOSE,true,6000);
        ok(frame(stuck,12999,true,"VELAS")==ChartNavigation.WAIT);
        ok(frame(stuck,13000,true,"VELAS")==ChartNavigation.END&&stuck.typeConfirmed&&!stuck.menuClosedConfirmed&&stuck.attempts==2);
        ok(ChartNavigation.DISMISS.equals(open.nameFor(ChartNavigation.CLOSE)));
        ok(ChartNavigation.SELECTOR.equals(open.nameFor(ChartNavigation.OPEN)));
        ok(open.afterClose.size()==4&&open.afterClose.get(0).endsWith(":ABERTO")&&open.afterClose.get(3).endsWith(":FECHADO"));
        ok(open.events.stream().filter(x->x.contains(":everything:FECHAR_MENU:SOLICITADO")).count()==1);
        ok(open.events.stream().noneMatch(x->x.contains("buttonChartType:FECHAR_MENU")));
        ok(noClose.reasons.containsKey("FUNDO_MENU_NAO_VALIDADO"));
        ok(ChartNavigation.seconds("M1")==60&&ChartNavigation.seconds("5m")==300&&ChartNavigation.seconds("8H")==28800);
        ok(ChartNavigation.seconds("1m")==60&&ChartNavigation.seconds("60s")==60&&ChartNavigation.seconds("1\u202fm")==60&&ChartNavigation.seconds("1\u00a0min")==60);
        ok(ChartNavigation.durationToken("1m").equals("1m")&&ChartNavigation.durationToken("1M").equals("1M")&&ChartNavigation.durationToken("1\u202fm").equals("1 m"));
        ok(ChartNavigation.durationToken("Saldo 123").equals("NAO_RECONHECIDO")&&ChartNavigation.durationToken(null).equals("NULO"));
        ok(ChartNavigation.consistentSeconds("1m","60s")==60&&ChartNavigation.consistentSeconds("1m","1M")==0);
        ok(ChartNavigation.seconds("1M")==0&&ChartNavigation.seconds("00:30")==0&&ChartNavigation.seconds("89%")==0);
        ok(ChartNavigation.consistentSeconds("1m","5m")==0&&ChartNavigation.consistentSeconds("1m","")==60&&ChartNavigation.consistentSeconds("1m","1M")==0);
        try{new ChartNavigation("LINHA",0,60);throw new AssertionError("line period");}catch(IllegalArgumentException expected){checks++;}
        try{new ChartNavigation("VELAS",0,30);throw new AssertionError("unsupported");}catch(IllegalArgumentException expected){checks++;}
        ChartNavigation.IntervalView old=new ChartNavigation.IntervalView(300,300,0,true,true,"opcoes");
        ChartNavigation.IntervalView desired=new ChartNavigation.IntervalView(60,60,60,true,false,"opcoes");
        ChartNavigation.IntervalView closed=new ChartNavigation.IntervalView(60,0,0,false,false,"MENU_FECHADO");
        ChartNavigation.IntervalView badInterval=new ChartNavigation.IntervalView(300,60,0,true,true,"divergente");
        ok(old.agrees()&&desired.agrees()&&!badInterval.agrees()&&!new ChartNavigation.IntervalView(300,300,60,true,true,"").agrees());
        ChartNavigation period=new ChartNavigation("VELAS",0,60);
        frame(period,1000,false,"");frame(period,2000,false,"");frame(period,3000,false,"");period.acknowledge(ChartNavigation.OPEN,true,3000);
        frame(period,4000,true,"LINHA");frame(period,5000,true,"LINHA");
        ok(frame(period,6000,true,"LINHA")==ChartNavigation.SELECT);period.acknowledge(ChartNavigation.SELECT,true,6000);
        ok(pframe(period,7000,true,old)==ChartNavigation.WAIT);ok(pframe(period,8000,true,old)==ChartNavigation.WAIT);
        ok(pframe(period,9000,true,old)==ChartNavigation.PERIOD&&period.periodRequests==1&&period.periodFrom==300);
        period.acknowledge(ChartNavigation.PERIOD,true,9000);
        pframe(period,10000,true,desired);pframe(period,11000,true,desired);
        ok(pframe(period,12000,true,desired)==ChartNavigation.CLOSE&&period.periodConfirmed&&period.attempts==4);
        period.acknowledge(ChartNavigation.CLOSE,true,12000);
        pframe(period,13000,false,closed);pframe(period,14000,false,closed);
        ok(pframe(period,15000,false,closed)==ChartNavigation.END&&period.periodConfirmedClosed&&period.menuClosedConfirmed&&period.result.equals("PERIODO_VISUAL_CONFIRMADO_MENU_FECHADO"));
        ChartNavigation blocked=new ChartNavigation("VELAS",0,60);
        frame(blocked,1000,false,"");frame(blocked,2000,false,"");frame(blocked,3000,false,"");blocked.acknowledge(ChartNavigation.OPEN,true,3000);
        pframe(blocked,4000,true,badInterval);pframe(blocked,5000,true,badInterval);
        ok(pframe(blocked,6000,true,badInterval)==ChartNavigation.CLOSE&&blocked.periodRequests==0&&!blocked.periodConfirmed);
        blocked.acknowledge(ChartNavigation.CLOSE,true,6000);pframe(blocked,7000,false,closed);pframe(blocked,8000,false,closed);
        ok(pframe(blocked,9000,false,closed)==ChartNavigation.END&&!blocked.periodConfirmedClosed);
        ChartNavigation noRetry=new ChartNavigation("VELAS",0,60);
        frame(noRetry,1000,false,"");frame(noRetry,2000,false,"");frame(noRetry,3000,false,"");noRetry.acknowledge(ChartNavigation.OPEN,true,3000);
        pframe(noRetry,4000,true,old);pframe(noRetry,5000,true,old);ok(pframe(noRetry,6000,true,old)==ChartNavigation.PERIOD);noRetry.acknowledge(ChartNavigation.PERIOD,true,6000);
        pframe(noRetry,7000,true,old);pframe(noRetry,8000,true,old);
        ok(pframe(noRetry,9000,true,old)==ChartNavigation.CLOSE&&noRetry.periodRequests==1&&!noRetry.periodConfirmed);
        // Captured 0.20.0 case: the visible window only contains short
        // seconds; the header is in both lists but no selected flag is exposed.
        ChartNavigation.IntervalView firstPage=new ChartNavigation.IntervalView(5,0,0,true,false,"seconds",true,false,ChartNavigation.SCROLL_NEXT,"[1,5,10,15,30]","timerIntervalList");
        ChartNavigation.IntervalView minutePage=new ChartNavigation.IntervalView(5,0,0,true,true,"minutes",false,true,ChartNavigation.WAIT,"[60,120,300]","");
        ChartNavigation.IntervalView chosenPage=new ChartNavigation.IntervalView(60,0,0,true,false,"minutes",true,true,ChartNavigation.WAIT,"[60,120,300]","");
        ChartNavigation scrolling=new ChartNavigation("VELAS",0,60);
        frame(scrolling,1000,false,"");frame(scrolling,2000,false,"");frame(scrolling,3000,false,"");scrolling.acknowledge(ChartNavigation.OPEN,true,3000);
        pframe(scrolling,4000,true,firstPage);pframe(scrolling,5000,true,firstPage);
        ok(pframe(scrolling,6000,true,firstPage)==ChartNavigation.SCROLL_NEXT&&scrolling.periodFrom==5&&scrolling.scrollRequests==1);
        scrolling.acknowledge(ChartNavigation.SCROLL_NEXT,true,6000);
        pframe(scrolling,7000,true,minutePage);pframe(scrolling,8000,true,minutePage);
        ok(pframe(scrolling,9000,true,minutePage)==ChartNavigation.PERIOD&&scrolling.periodRequests==1);
        scrolling.acknowledge(ChartNavigation.PERIOD,true,9000);
        pframe(scrolling,10000,true,chosenPage);pframe(scrolling,11000,true,chosenPage);
        ok(pframe(scrolling,12000,true,chosenPage)==ChartNavigation.CLOSE&&scrolling.periodConfirmed&&!scrolling.periodExplicitSelection);
        scrolling.acknowledge(ChartNavigation.CLOSE,true,12000);
        pframe(scrolling,13000,false,closed);pframe(scrolling,14000,false,closed);
        ok(pframe(scrolling,15000,false,closed)==ChartNavigation.END&&scrolling.periodConfirmedClosed&&scrolling.scrollAccepted==1);
        ChartNavigation still=new ChartNavigation("VELAS",0,60);
        frame(still,1000,false,"");frame(still,2000,false,"");frame(still,3000,false,"");still.acknowledge(ChartNavigation.OPEN,true,3000);
        pframe(still,4000,true,firstPage);pframe(still,5000,true,firstPage);ok(pframe(still,6000,true,firstPage)==ChartNavigation.SCROLL_NEXT);
        still.acknowledge(ChartNavigation.SCROLL_NEXT,true,6000);
        pframe(still,7000,true,firstPage);pframe(still,8000,true,firstPage);
        ok(pframe(still,9000,true,firstPage)==ChartNavigation.CLOSE&&still.scrollRequests==1&&still.periodResult.equals("ROLAGEM_SEM_AVANCO"));
        // Partial horizontal movement: same options, changed relative positions.
        ChartNavigation.IntervalView partialPage=new ChartNavigation.IntervalView(5,0,0,true,false,"seconds",true,false,ChartNavigation.SCROLL_NEXT,"[1,5,10,15,30]|x4=1","timerIntervalList");
        ok(!partialPage.key().equals(firstPage.key()));
        ChartNavigation partial=new ChartNavigation("VELAS",0,60);
        frame(partial,1000,false,"");frame(partial,2000,false,"");frame(partial,3000,false,"");partial.acknowledge(ChartNavigation.OPEN,true,3000);
        pframe(partial,4000,true,firstPage);pframe(partial,5000,true,firstPage);
        ok(pframe(partial,6000,true,firstPage)==ChartNavigation.SCROLL_NEXT);partial.acknowledge(ChartNavigation.SCROLL_NEXT,true,6000);
        pframe(partial,7000,true,partialPage);pframe(partial,8000,true,partialPage);
        ok(pframe(partial,9000,true,partialPage)==ChartNavigation.SCROLL_NEXT&&partial.scrollRequests==2&&partial.periodRequests==0);
        partial.acknowledge(ChartNavigation.SCROLL_NEXT,true,9000);
        pframe(partial,10000,true,minutePage);pframe(partial,11000,true,minutePage);
        ok(pframe(partial,12000,true,minutePage)==ChartNavigation.PERIOD&&partial.periodRequests==1);
        // Reverse search with the observed 30-minute initial period.
        ChartNavigation.IntervalView longPage=new ChartNavigation.IntervalView(1800,0,0,true,false,"edge clipped",true,false,ChartNavigation.SCROLL_PREV,"long page","timerIntervalList");
        ChartNavigation.IntervalView shortPage=new ChartNavigation.IntervalView(1800,0,0,true,true,"1m available",false,true,ChartNavigation.WAIT,"short page","");
        ChartNavigation backward=new ChartNavigation("VELAS",0,60);
        frame(backward,1000,false,"");frame(backward,2000,false,"");frame(backward,3000,false,"");backward.acknowledge(ChartNavigation.OPEN,true,3000);
        pframe(backward,4000,true,longPage);pframe(backward,5000,true,longPage);
        ok(pframe(backward,6000,true,longPage)==ChartNavigation.SCROLL_PREV&&backward.periodFrom==1800);
        backward.acknowledge(ChartNavigation.SCROLL_PREV,true,6000);
        pframe(backward,7000,true,shortPage);pframe(backward,8000,true,shortPage);
        ok(pframe(backward,9000,true,shortPage)==ChartNavigation.PERIOD&&backward.periodRequests==1);
        backward.acknowledge(ChartNavigation.PERIOD,true,9000);
        pframe(backward,10000,true,chosenPage);pframe(backward,11000,true,chosenPage);
        ok(pframe(backward,12000,true,chosenPage)==ChartNavigation.CLOSE&&backward.periodConfirmed);
        backward.acknowledge(ChartNavigation.CLOSE,true,12000);
        pframe(backward,13000,false,closed);pframe(backward,14000,false,closed);
        ok(pframe(backward,15000,false,closed)==ChartNavigation.END&&backward.periodConfirmedClosed);
        // 0.20.5: both duration lists returned to the same page after
        // the scroll, with tiny shifts in the mirror positions only.
        String longA="[300, 600, 900, 1800, 3600, 7200, 14400]|[300, 600, 900, 1800, 3600, 7200]|x4={300=0, 600=15, 900=45, 1800=76, 3600=106, 7200=136, 14400=151}|{300=0, 600=15, 900=46, 1800=76, 3600=106, 7200=136}";
        String longB=longA.replace("|{300=0, 600=15, 900=46, 1800=76, 3600=106, 7200=136}","|{300=0, 600=16, 900=46, 1800=77, 3600=107, 7200=137}");
        ok(!longA.equals(longB)&&ChartNavigation.sameViewport(longA,longB));
        ok(ChartNavigation.sameViewport(longB,longA));
        ok(!ChartNavigation.sameViewport(longA,longA.replace("1800=76","1800=70")));
        ok(!ChartNavigation.sameViewport(longA,longA.replace("[300, 600,","[120, 600,")));
        ChartNavigation.IntervalView stuckA=new ChartNavigation.IntervalView(1800,0,0,true,false,"long A",true,false,ChartNavigation.SCROLL_PREV,longA,"timerIntervalList");
        ChartNavigation.IntervalView stuckB=new ChartNavigation.IntervalView(1800,0,0,true,false,"long B",true,false,ChartNavigation.SCROLL_PREV,longB,"timerIntervalList");
        ChartNavigation.IntervalView closedLong=new ChartNavigation.IntervalView(1800,0,0,false,false,"MENU_FECHADO");
        ChartNavigation.IntervalView closedShort=new ChartNavigation.IntervalView(30,0,0,false,false,"MENU_FECHADO");
        ChartNavigation.IntervalView afterManual=new ChartNavigation.IntervalView(30,0,0,true,true,"1m available",true,true,ChartNavigation.WAIT,"shorter","");
        ChartNavigation assisted=new ChartNavigation("VELAS",0,60);
        frame(assisted,1000,false,"");frame(assisted,2000,false,"");frame(assisted,3000,false,"");assisted.acknowledge(ChartNavigation.OPEN,true,3000);
        pframe(assisted,4000,true,stuckA);pframe(assisted,5000,true,stuckA);
        ok(pframe(assisted,6000,true,stuckA)==ChartNavigation.SCROLL_PREV);assisted.acknowledge(ChartNavigation.SCROLL_PREV,true,6000);
        pframe(assisted,7000,true,stuckB);pframe(assisted,8000,true,stuckB);
        ok(pframe(assisted,9000,true,stuckB)==ChartNavigation.CLOSE&&assisted.scaleAdjustmentSuggested&&assisted.scrollRequests==1);
        assisted.acknowledge(ChartNavigation.CLOSE,true,9000);
        pframe(assisted,10000,false,closedLong);pframe(assisted,11000,false,closedLong);
        ok(pframe(assisted,12000,false,closedLong)==ChartNavigation.WAIT&&assisted.phase==ChartNavigation.WAIT_SCALE&&assisted.menuClosedConfirmed);
        ok(pframe(assisted,13000,false,closedLong)==ChartNavigation.WAIT&&assisted.attempts==3);
        ok(pframe(assisted,14000,false,closedShort)==ChartNavigation.WAIT);
        ok(pframe(assisted,15000,false,closedShort)==ChartNavigation.WAIT);
        ok(pframe(assisted,16000,false,closedShort)==ChartNavigation.REOPEN&&assisted.scaleRecoveryUsed&&assisted.scaleWaitFrom==1800&&assisted.scaleWaitObserved==30&&!assisted.periodAnchor&&!assisted.menuClosedConfirmed);
        assisted.acknowledge(ChartNavigation.REOPEN,true,16000);
        pframe(assisted,17000,true,afterManual);pframe(assisted,18000,true,afterManual);
        ok(pframe(assisted,19000,true,afterManual)==ChartNavigation.PERIOD&&assisted.periodFrom==30&&assisted.periodRequests==1);
        assisted.acknowledge(ChartNavigation.PERIOD,true,19000);
        pframe(assisted,20000,true,chosenPage);pframe(assisted,21000,true,chosenPage);
        ok(pframe(assisted,22000,true,chosenPage)==ChartNavigation.CLOSE);
        assisted.acknowledge(ChartNavigation.CLOSE,true,22000);
        pframe(assisted,23000,false,closed);pframe(assisted,24000,false,closed);
        ok(pframe(assisted,25000,false,closed)==ChartNavigation.END&&assisted.periodConfirmedClosed&&assisted.result.equals("PERIODO_VISUAL_CONFIRMADO_MENU_FECHADO"));
        // No manual change: no extra actions. Changing window still blocks.
        ChartNavigation waiting=new ChartNavigation("VELAS",0,60);
        waiting.window=7;waiting.next(ChartNavigation.WAIT_SCALE,1000);waiting.scaleWaitFrom=1800;waiting.scaleAdjustmentSuggested=true;
        ok(pframe(waiting,2000,false,closedLong)==ChartNavigation.WAIT&&waiting.attempts==0);
        ok(pframe(waiting,17000,false,closedLong)==ChartNavigation.END&&waiting.result.equals(ChartNavigation.SCALE_REQUIRED)&&waiting.attempts==0);
        ChartNavigation unsafeWait=new ChartNavigation("VELAS",0,60);
        unsafeWait.window=7;unsafeWait.next(ChartNavigation.WAIT_SCALE,1000);unsafeWait.scaleWaitFrom=1800;
        ok(unsafeWait.step(2000,8,true,true,true,false,false,true,"",true,false,closedShort)==ChartNavigation.END&&unsafeWait.attempts==0);
        // Actual 0.20.6 report 10: header 8H present in both lists, an
        // unrecognized additional label makes the page invalid.
        ChartNavigation.IntervalView invalidLong=new ChartNavigation.IntervalView(28800,0,0,false,false,"unrecognized additional label",true,false,ChartNavigation.WAIT,"[3600,7200,14400,28800,43200]","");
        ChartNavigation.IntervalView closed8H=new ChartNavigation.IntervalView(28800,0,0,false,false,"MENU_FECHADO");
        ChartNavigation invalidRecovery=new ChartNavigation("VELAS",0,60);
        frame(invalidRecovery,1000,false,"");frame(invalidRecovery,2000,false,"");frame(invalidRecovery,3000,false,"");invalidRecovery.acknowledge(ChartNavigation.OPEN,true,3000);
        pframe(invalidRecovery,4000,true,invalidLong);pframe(invalidRecovery,5000,true,invalidLong);
        ok(pframe(invalidRecovery,6000,true,invalidLong)==ChartNavigation.CLOSE&&invalidRecovery.scaleAdjustmentSuggested&&invalidRecovery.scaleHintHeader==28800&&!invalidRecovery.periodAnchor&&invalidRecovery.scrollRequests==0&&invalidRecovery.periodRequests==0);
        invalidRecovery.acknowledge(ChartNavigation.CLOSE,true,6000);
        pframe(invalidRecovery,7000,false,closed8H);pframe(invalidRecovery,8000,false,closed8H);
        ok(pframe(invalidRecovery,9000,false,closed8H)==ChartNavigation.WAIT&&invalidRecovery.phase==ChartNavigation.WAIT_SCALE&&invalidRecovery.scaleWaitFrom==28800&&invalidRecovery.menuClosedConfirmed);
        pframe(invalidRecovery,10000,false,closedShort);pframe(invalidRecovery,11000,false,closedShort);
        ok(pframe(invalidRecovery,12000,false,closedShort)==ChartNavigation.REOPEN&&invalidRecovery.scaleRecoveryUsed&&!invalidRecovery.periodAnchor);
        invalidRecovery.acknowledge(ChartNavigation.REOPEN,true,12000);
        pframe(invalidRecovery,13000,true,afterManual);pframe(invalidRecovery,14000,true,afterManual);
        ok(pframe(invalidRecovery,15000,true,afterManual)==ChartNavigation.PERIOD&&invalidRecovery.periodFrom==30);
        // Actual report 8: closed menu after reverse scroll, 30m -> 30s.
        ChartNavigation autoClosed=new ChartNavigation("VELAS",0,60);
        frame(autoClosed,1000,false,"");frame(autoClosed,2000,false,"");frame(autoClosed,3000,false,"");autoClosed.acknowledge(ChartNavigation.OPEN,true,3000);
        pframe(autoClosed,4000,true,stuckA);pframe(autoClosed,5000,true,stuckA);
        ok(pframe(autoClosed,6000,true,stuckA)==ChartNavigation.SCROLL_PREV);autoClosed.acknowledge(ChartNavigation.SCROLL_PREV,true,6000);
        ok(pframe(autoClosed,7000,false,closedLong)==ChartNavigation.WAIT);
        ok(pframe(autoClosed,8000,false,closedLong)==ChartNavigation.WAIT);
        ok(pframe(autoClosed,9000,false,closedShort)==ChartNavigation.WAIT);
        ok(pframe(autoClosed,10000,false,closedShort)==ChartNavigation.WAIT);
        ok(pframe(autoClosed,11000,false,closedShort)==ChartNavigation.REOPEN&&autoClosed.scrollClosureRecoveryUsed&&autoClosed.scrollClosureFrom==1800&&autoClosed.scrollClosureObserved==30&&!autoClosed.scaleRecoveryUsed&&!autoClosed.periodAnchor&&autoClosed.periodRequests==0);
        autoClosed.acknowledge(ChartNavigation.REOPEN,true,11000);
        pframe(autoClosed,12000,true,afterManual);pframe(autoClosed,13000,true,afterManual);
        ok(pframe(autoClosed,14000,true,afterManual)==ChartNavigation.PERIOD&&autoClosed.periodFrom==30);
        autoClosed.acknowledge(ChartNavigation.PERIOD,true,14000);
        pframe(autoClosed,15000,true,chosenPage);pframe(autoClosed,16000,true,chosenPage);
        ok(pframe(autoClosed,17000,true,chosenPage)==ChartNavigation.CLOSE);
        autoClosed.acknowledge(ChartNavigation.CLOSE,true,17000);
        pframe(autoClosed,18000,false,closed);pframe(autoClosed,19000,false,closed);
        ok(pframe(autoClosed,20000,false,closed)==ChartNavigation.END&&autoClosed.periodConfirmedClosed&&autoClosed.result.equals("PERIODO_VISUAL_CONFIRMADO_MENU_FECHADO"));
        // No smaller header: request assistance, do not blindly reopen.
        ChartNavigation closedUnchanged=new ChartNavigation("VELAS",0,60);
        frame(closedUnchanged,1000,false,"");frame(closedUnchanged,2000,false,"");frame(closedUnchanged,3000,false,"");closedUnchanged.acknowledge(ChartNavigation.OPEN,true,3000);
        pframe(closedUnchanged,4000,true,stuckA);pframe(closedUnchanged,5000,true,stuckA);
        ok(pframe(closedUnchanged,6000,true,stuckA)==ChartNavigation.SCROLL_PREV);closedUnchanged.acknowledge(ChartNavigation.SCROLL_PREV,true,6000);
        pframe(closedUnchanged,7000,false,closedLong);pframe(closedUnchanged,8000,false,closedLong);
        ok(pframe(closedUnchanged,9000,false,closedLong)==ChartNavigation.WAIT&&closedUnchanged.phase==ChartNavigation.WAIT_SCALE&&closedUnchanged.attempts==2);
        // Contradictory selection in invalid lists cannot trigger assistance.
        ChartNavigation contradictory=new ChartNavigation("VELAS",0,60);
        frame(contradictory,1000,false,"");frame(contradictory,2000,false,"");frame(contradictory,3000,false,"");contradictory.acknowledge(ChartNavigation.OPEN,true,3000);
        ChartNavigation.IntervalView conflictLong=new ChartNavigation.IntervalView(28800,3600,0,false,false,"conflict",true,false,ChartNavigation.WAIT,"long","");
        pframe(contradictory,4000,true,conflictLong);pframe(contradictory,5000,true,conflictLong);
        ok(pframe(contradictory,6000,true,conflictLong)==ChartNavigation.CLOSE&&!contradictory.scaleAdjustmentSuggested&&contradictory.periodRequests==0);
        ChartNavigation disabled=new ChartNavigation("VELAS",0,60);
        frame(disabled,1000,false,"");frame(disabled,2000,false,"");frame(disabled,3000,false,"");disabled.acknowledge(ChartNavigation.OPEN,true,3000);
        ChartNavigation.IntervalView disabledPage=new ChartNavigation.IntervalView(5,0,0,true,false,"disabled",true,true,ChartNavigation.WAIT,"[5,60]","");
        pframe(disabled,4000,true,disabledPage);pframe(disabled,5000,true,disabledPage);
        ok(pframe(disabled,6000,true,disabledPage)==ChartNavigation.CLOSE&&disabled.periodRequests==0&&disabled.periodResult.equals("OPCAO_PERIODO_INDISPONIVEL"));
        // Integrated stage retains the verified window and geometry and
        // never requests a manual adjustment of scale.
        ChartNavigation prepared=ChartNavigation.afterValidatedScale(0,7,0,0,2400,1080);
        ok(prepared.window==7&&prepared.periodSeconds==60&&!prepared.assistedScaleAllowed&&prepared.sameHandoffBounds(0,0,2400,1080));
        ok(!prepared.sameHandoffBounds(0,0,2399,1080));
        ok(prepared.step(1000,8,true,true,true,false,false,true,"",true,false,closedShort)==ChartNavigation.END&&prepared.attempts==0);
        ChartNavigation preparedMissing=ChartNavigation.afterValidatedScale(0,7,0,0,2400,1080);
        ok(preparedMissing.missing(1000)==ChartNavigation.END&&preparedMissing.attempts==0);
        ChartNavigation preparedLong=ChartNavigation.afterValidatedScale(0,7,0,0,2400,1080);
        frame(preparedLong,1000,false,"");frame(preparedLong,2000,false,"");
        ok(frame(preparedLong,3000,false,"")==ChartNavigation.OPEN);preparedLong.acknowledge(ChartNavigation.OPEN,true,3000);
        pframe(preparedLong,4000,true,invalidLong);pframe(preparedLong,5000,true,invalidLong);
        ok(pframe(preparedLong,6000,true,invalidLong)==ChartNavigation.CLOSE);preparedLong.acknowledge(ChartNavigation.CLOSE,true,6000);
        pframe(preparedLong,7000,false,closed8H);pframe(preparedLong,8000,false,closed8H);
        ok(pframe(preparedLong,9000,false,closed8H)==ChartNavigation.END&&preparedLong.result.equals(ChartNavigation.SCALE_REQUIRED)&&preparedLong.phase!=ChartNavigation.WAIT_SCALE);
        // Report 18: M1, M5 and M10 were present in both interval lists.
        ok(ChartNavigation.periodAllowed(60)&&ChartNavigation.periodAllowed(300)&&ChartNavigation.periodAllowed(600));
        ok(!ChartNavigation.periodAllowed(900)&&!ChartNavigation.periodAllowed(30));
        for(int target:new int[]{300,600}){
            ChartNavigation requested=ChartNavigation.afterValidatedScale(0,7,0,0,2400,1080,target);
            ok(requested.periodSeconds==target&&!requested.confirmedPeriod()&&!requested.assistedScaleAllowed);
            frame(requested,1000,false,"");frame(requested,2000,false,"");
            ok(frame(requested,3000,false,"")==ChartNavigation.OPEN);requested.acknowledge(ChartNavigation.OPEN,true,3000);
            ChartNavigation.IntervalView before=new ChartNavigation.IntervalView(120,0,0,true,true,"observed",true,true,ChartNavigation.WAIT,"[60,120,300,600]","");
            pframe(requested,4000,true,before);pframe(requested,5000,true,before);
            ok(pframe(requested,6000,true,before)==ChartNavigation.PERIOD);requested.acknowledge(ChartNavigation.PERIOD,true,6000);
            ChartNavigation.IntervalView after=new ChartNavigation.IntervalView(target,0,0,true,true,"observed",true,true,ChartNavigation.WAIT,"[60,120,300,600]","");
            pframe(requested,7000,true,after);pframe(requested,8000,true,after);
            ok(pframe(requested,9000,true,after)==ChartNavigation.CLOSE);requested.acknowledge(ChartNavigation.CLOSE,true,9000);
            ChartNavigation.IntervalView closedTarget=new ChartNavigation.IntervalView(target,0,0,false,false,"MENU_FECHADO");
            pframe(requested,10000,false,closedTarget);pframe(requested,11000,false,closedTarget);
            ok(pframe(requested,12000,false,closedTarget)==ChartNavigation.END&&requested.confirmedPeriod());
        }
        // The user-declared market stays fixed through native chart navigation.
        ok(ChartNavigation.preparationAssetAllowed("EUR/USD")&&ChartNavigation.preparationAssetAllowed("ETH"));
        for(String invalid:new String[]{"","ETH OTC","ETH/USD","EUR/USD OTC","BTC","Ethereum"}){
            ok(!ChartNavigation.preparationAssetAllowed(invalid));
            boolean assetRejected=false;
            try{ChartNavigation.afterValidatedScale(0,7,0,0,2400,1080,60,invalid);}
            catch(IllegalArgumentException expected){assetRejected=true;}
            ok(assetRejected);
        }
        ChartNavigation eth=ChartNavigation.afterValidatedScale(0,7,0,0,2400,1080,300,"ETH");
        ok("ETH".equals(eth.asset)&&eth.matchesMarket("ETH","blitz"));
        ok(!eth.matchesMarket("EUR/USD","blitz")&&!eth.matchesMarket("ETH OTC","blitz")&&!eth.matchesMarket("ETH","forex"));
        ok(eth.step(1000,7,true,true,eth.matchesMarket("EUR/USD","blitz"),false,false,true,"",true,false,closedShort)==ChartNavigation.END&&eth.attempts==0);
        ChartNavigation original=new ChartNavigation("VELAS",0,60);
        ok(original.matchesMarket("EUR/USD","blitz")&&!original.matchesMarket("ETH","blitz"));
        System.out.println(checks+" bounded chart display, interval and native scrolling checks passed");
    }
}
