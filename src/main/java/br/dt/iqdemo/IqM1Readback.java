package br.dt.iqdemo;
import java.util.*;

// Local observations only. Neither geometry nor the native period selector
// establishes a candle's exchange time, exact OHLC, or a settled trade.
final class IqM1Readback {
    static final String VERSION="iq-m1-1h-readback-v2";
    static final String[] MODES={"Blitz","Digital","Forex","Commodities","Perpétuo","Binária","CFD"};
    static boolean assetAllowed(String asset){
        return asset!=null&&!asset.isEmpty()&&asset.equals(Vision.value("ATIVO",asset));
    }
    static final long LIMIT=180000L, INTERVAL=5000L;
    static final int MAX_FRAMES=36;
    static boolean authorized(String pkg,String asset,String mode,int period,long limit,int[] crop){
        return "com.iqoption".equals(pkg)&&assetAllowed(asset)&&Arrays.asList(MODES).contains(mode)&&period==60&&limit==LIMIT&&
            Arrays.equals(crop,new int[]{8,16,68,85});
    }
    static boolean scale1h(ScaleStripPixels.Result result){
        if(result==null||result.candidates.size()!=7||!"1H".equals(ScaleStripPixels.highlightCandidate(result)))return false;
        List<ScaleStripPixels.Candidate> c=result.candidates;
        if(!"1M".equals(c.get(0).label)||!"1H".equals(c.get(3).label)||!"30m".equals(c.get(4).label)||
            !"15m".equals(c.get(5).label)||!"5m".equals(c.get(6).label))return false;
        for(ScaleStripPixels.Candidate v:c)if(v.refined||v.score>200||v.margin<28)return false;
        return c.get(3).score<=160&&c.get(3).margin>=75;
    }
    int scaleReads,acceptedScales,geometryFrames,stablePositions;
    long lastScale=-1;
    int window=-1,width,height;
    String scaleState="AGUARDANDO";
    private final Map<Integer,Integer> consecutive=new HashMap<>();
    private final Set<Integer> stable=new HashSet<>();
    private int segment=-1;
    private long prior=-1;
    boolean sameWindow(int win,int w,int h){
        if(win<0||w<=h||h<=0)return false;
        if(window<0){window=win;width=w;height=h;}
        return window==win&&width==w&&height==h;
    }
    boolean observeScale(ScaleStripPixels.Result r,long now){
        scaleReads++;
        if(!scale1h(r)){acceptedScales=0;lastScale=-1;scaleState="ESCALA_1H_NAO_VALIDADA";breakContinuity();return false;}
        if(lastScale<0||now-lastScale>15000){acceptedScales=1;lastScale=now;}
        else if(now-lastScale>=4000){acceptedScales++;lastScale=now;}
        scaleState=acceptedScales>=2?"1H_CANDIDATA_ESTAVEL":"AGUARDANDO_SEGUNDA_LEITURA_1H";
        return acceptedScales>=2;
    }
    void breakContinuity(){consecutive.clear();stable.clear();segment=-1;prior=-1;}
    // Track stable interior lattice positions only, not completed candles.
    int observeGeometry(ChartPixels.Result r,ChartSequence.Snapshot seq,boolean full,long now){
        geometryFrames++;
        if(!r.pattern||seq.ids.length!=r.bodies.size()||seq.ids.length<8||!full||
            seq.segment!=segment||prior<0||now<=prior||now-prior>15000){
            breakContinuity();segment=seq.segment;prior=now;return 0;
        }
        Map<Integer,Integer> next=new HashMap<>();
        int max=seq.ids[seq.ids.length-1],min=seq.ids[0];
        for(int i=1;i<seq.ids.length-2;i++){
            int id=seq.ids[i];ChartPixels.Body body=r.bodies.get(i);
            if(id<=min||id>max-2||body.small)continue;
            int n=consecutive.getOrDefault(id,0)+1;next.put(id,n);
            if(n>=3&&stable.add(id))stablePositions++;
        }
        consecutive.clear();consecutive.putAll(next);prior=now;return stable.size();
    }
}
