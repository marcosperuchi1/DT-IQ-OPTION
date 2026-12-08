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
        String prefix=IqMarketInventory.PREFIX;
        ok(IqMarketInventory.nameField(prefix+"optionItemName",true,true)==IqMarketInventory.ORDINARY_ROW);
        ok(IqMarketInventory.nameField(prefix+"optionClosedItemName",true,true)==IqMarketInventory.CLOSED_ROW);
        for(String id:new String[]{"assetTitle","optionItemQuote","optionItemProfit","optionClosedItemOpenTime"})
            ok(IqMarketInventory.nameField(prefix+id,true,true)==IqMarketInventory.NONE);
        ok(IqMarketInventory.nameField(prefix+"optionItemName",false,true)==IqMarketInventory.NONE);
        ok(IqMarketInventory.nameField(prefix+"optionItemName",true,false)==IqMarketInventory.NONE);
        ok(IqMarketInventory.nameField("other:id/optionItemName",true,true)==IqMarketInventory.NONE);
        ok(IqMarketInventory.selectedCategory(prefix+"asset_selector_blitz_category",true,true).equals("blitz"));
        ok(IqMarketInventory.selectedCategory(prefix+"asset_selector_digital_category",true,true).equals("digital"));
        ok(IqMarketInventory.selectedCategory(prefix+"asset_selector_blitz_category",false,true).isEmpty());
        ok(IqMarketInventory.selectedCategory(prefix+"asset_selector_digital_category",true,false).isEmpty());
        IqMarketInventory y=new IqMarketInventory();
        ok(y.observe(1000,true,true,set("ETH","EUR/USD OTC"),set(),false,set("ETH"),set("EUR/USD OTC"),set("blitz")));
        ok(y.observe(1750,true,true,set("ETH","EUR/USD OTC"),set(),false,set("EUR/USD OTC"),set("ETH"),set("digital")));
        ok(y.assets.size()==2&&y.assets.get("ETH").ordinaryRowFrames==1&&y.assets.get("ETH").closedRowFrames==1);
        ok(y.stableAssets()==2&&y.framesOrdinary==2&&y.framesClosed==2);
        ok(y.categories.get("blitz")==1&&y.categories.get("digital")==1&&y.modes.isEmpty());
        ok(!y.observe(2500,true,true,set("ETH"),set(),false,set("BTC"),set(),set("blitz")));
        ok(y.observe(3250,true,true,set("ETH"),set(),false,set("ETH"),set(),set("blitz","digital")));
        ok(y.ambiguousCategoryFrames==1&&y.categories.get("blitz")==1);
        ok(!y.observe(4000,false,true,set("BTC"),set(),false,set("BTC"),set(),set("digital")));
        ok(!y.assets.containsKey("BTC"));
        System.out.println(n+" IQ market inventory checks passed");
    }
}
