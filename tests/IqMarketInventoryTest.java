package br.dt.iqdemo;
import java.util.*;
final class IqMarketInventoryTest{
    private static int n;
    static void ok(boolean v){if(!v)throw new AssertionError("IQ inventory "+(n+1));n++;}
    static Set<String> set(String... s){return new HashSet<>(Arrays.asList(s));}
    public static void main(String[] args){
        IqMarketInventory x=new IqMarketInventory();
        ok(!x.observe(500,false,true,set("ETH"),set("blitz"),false)&&x.assets.isEmpty());
        ok(!x.observe(1000,true,false,set("ETH"),set("blitz"),false)&&x.assets.isEmpty());
        ok(x.observe(1500,true,true,set("ETH","ETH OTC","EUR/USD","UNKNOWN"),set("blitz","forex"),true));
        ok(x.assets.size()==3&&x.modes.size()==2&&x.stableAssets()==0&&x.unknownAssetLabelFrames==1);
        ok(x.observe(2250,true,true,set("ETH","BTC","EUR/USD"),set("blitz"),false));
        ok(x.assets.size()==4&&x.stableAssets()==2&&x.assets.get("ETH OTC").frames==1);
        ok(x.observe(3000,true,true,set("BTC","ETH OTC"),set("digital"),false));
        ok(x.stableAssets()==3&&x.assets.get("ETH OTC").maxRun==1);
        x.block("JANELA_ALVO_AUSENTE");
        ok(x.observe(3750,true,true,set("ETH OTC"),set("digital"),false)&&x.assets.get("ETH OTC").maxRun==1);
        ok(x.observe(4500,true,true,set("ETH OTC"),set("digital"),false)&&x.assets.get("ETH OTC").maxRun==2);
        ok(!x.observe(4500,true,true,set("SOL"),set("blitz"),false)&&!x.assets.containsKey("SOL"));
        ok(!x.observe(91000,true,true,set("SOL"),set("blitz"),false));
        ok(x.acceptedFrames==5&&x.stableAssets()==4);
        System.out.println(n+" IQ market inventory checks passed");
    }
}
