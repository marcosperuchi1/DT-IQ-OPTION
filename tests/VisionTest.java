package br.dt.iqdemo;
public class VisionTest {
    static final String P="com.iqoption";
    static int n=0;
    static void check(boolean b){n++;if(!b)throw new AssertionError("Vision test "+n);}
    static String role(String x){return Vision.role(P+":id/"+x,P);}
    static void eq(String a,String b){check(a.equals(b));}
    public static void main(String[] args){
        eq(role("balanceType"),Vision.ACCOUNT);eq(role("balance"),Vision.BALANCE);
        eq(role("balanceDeposit"),Vision.OMIT);eq(role("splashConnectingInfo"),Vision.OMIT);
        eq(role("email"),Vision.OMIT);eq(role("accountNumber"),Vision.OMIT);
        eq(role("currentPrice"),"COTACAO");eq(role("priceChange"),Vision.OTHER);
        eq(role("payoutPercent"),"RETORNO");eq(role("assetName"),"ATIVO");
        eq(role("expiryTime"),"EXPIRACAO");eq(role("buyButton"),"CONTROLE_ALTA");
        eq(role("sell_button"),"CONTROLE_BAIXA");eq(role("candleHigh"),"CANDLE_MAXIMA");
        eq(role("chartContainer"),"GRAFICO");
        eq(Vision.role("com.other:id/price",P),Vision.OTHER);
        eq(Vision.account("CONTA DE PRÁTICA",null),Vision.DEMO);
        eq(Vision.account("Conta de prática","Practice account"),Vision.DEMO);
        eq(Vision.account("Conta de prática","Conta real"),Vision.CONFLICT);
        eq(Vision.account("Conta real",null),Vision.REAL);
        eq(Vision.account("Demo $10.000",null),Vision.UNKNOWN);
        eq(Vision.account("Conta de prática","Texto desconhecido"),Vision.UNKNOWN);
        eq(Vision.combineAccount(1,0,0,0,false),Vision.DEMO);
        eq(Vision.combineAccount(1,0,0,1,false),Vision.UNKNOWN);
        eq(Vision.combineAccount(1,1,0,0,false),Vision.CONFLICT);
        eq(Vision.combineAccount(1,0,0,0,true),Vision.CONFLICT);
        eq(Vision.combineAccount(0,1,0,0,false),Vision.REAL);
        eq(Vision.combineAccount(0,0,0,0,false),Vision.UNKNOWN);
        eq(Vision.value("ATIVO","EUR/USD (OTC)"),"EUR/USD OTC");
        eq(Vision.value("ATIVO","Bitcoin"),"BTC");
        eq(Vision.value("ATIVO","Ethereum"),"ETH");
        eq(Vision.value("ATIVO","Ethereum (OTC)"),"ETH OTC");
        eq(Vision.value("ATIVO","ETH/USD"),"ETH/USD");
        eq(Vision.consistentValue("ATIVO","Ethereum","ETH OTC"),"");
        eq(Vision.value("ATIVO","João Silva"),"");
        eq(Vision.value("ATIVO","user@example.com"),"");
        eq(Vision.value("RETORNO","88%"),"88%");
        eq(Vision.value("RETORNO","88,50 %"),"88.5%");
        eq(Vision.value("RETORNO","$88"),"");
        eq(Vision.value("RETORNO","88"),"");
        eq(Vision.value("COTACAO","1,09876"),"1,09876");
        eq(Vision.value("COTACAO","$10,000.00"),"");
        eq(Vision.value("COTACAO","0"),"");
        eq(Vision.value("EXPIRACAO","30 segundos"),"30 segundos");
        eq(Vision.value("EXPIRACAO","00:30"),"00:30");
        eq(Vision.value("EXPIRACAO","31/12/2026"),"");
        eq(Vision.value("MODALIDADE","Perpétuo"),"perpetuo");
        eq(Vision.value("MODALIDADE","Digital"),"digital");
        eq(Vision.value("SALDO_OMITIDO","9787.00"),"");
        eq(Vision.value("VALOR_CONTROLE","10"),"");
        eq(Vision.consistentValue("COTACAO","1.23","1.24"),"");
        eq(Vision.consistentValue("RETORNO","88%","88%"),"88%");
        eq(Vision.classKind("android.webkit.WebView"),"WEBVIEW");
        eq(Vision.classKind("android.view.SurfaceView"),"SUPERFICIE");
        eq(Vision.classKind("com.private.Custom"),"OUTRA_CLASSE");
        System.out.println(n+" Market Vision tests passed");
    }
}
