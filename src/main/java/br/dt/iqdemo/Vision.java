package br.dt.iqdemo;

import java.util.Locale;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import java.math.BigDecimal;
import java.util.regex.Pattern;

final class Vision {
    static final String DEMO="PRATICA_CANDIDATA", REAL="REAL_INDICADA",
            CONFLICT="AMBIGUA", UNKNOWN="NAO_IDENTIFICADA";
    static final String OMIT="OMITIR", OTHER="OUTRO", ACCOUNT="TIPO_CONTA",
            BALANCE="SALDO_OMITIDO";
    private static final Set<String> DEMO_LABELS=new HashSet<>(Arrays.asList(
            "conta de pratica","conta pratica","conta de demonstracao","conta demonstracao",
            "conta demo","saldo de pratica","practice account","practice balance","demo account",
            "demo balance","virtual account","training account","conta de treinamento","pratica","demo"));
    private static final Set<String> REAL_LABELS=new HashSet<>(Arrays.asList(
            "conta real","saldo real","real account","real balance","live account","real"));
    private static final Set<String> ASSETS=new HashSet<>(Arrays.asList(
            "USD","EUR","JPY","GBP","AUD","CAD","CHF","NZD","BRL","MXN","ZAR","TRY","SGD","HKD",
            "NOK","SEK","DKK","CNH","CNY","BTC","ETH","SOL","BNB","XRP","ADA","DOGE","LTC","DOT",
            "AVAX","LINK","BCH","TRX","XAU","XAG","USDT","USDC"));
    private static final Pattern PRICE=Pattern.compile("[0-9]{1,8}(?:[.,][0-9]{1,10})?");
    private static final Pattern PERCENT=Pattern.compile("[0-9]{1,3}(?:[.,][0-9]{1,2})?\\s*%");
    private static final Pattern DURATION=Pattern.compile("[0-9]{1,3}\\s*(?:s|seg|segundos?|min|m|minutos?|h|horas?)");
    private static final Pattern CLOCK=Pattern.compile("[0-9]{1,2}:[0-5][0-9](?::[0-5][0-9])?");
    private Vision(){}
    private static String resourceName(String id,String pkg){
        String safe=Labels.safeId(id,pkg);
        return safe.isEmpty()?"":safe.substring(safe.indexOf(":id/")+4).replace("_","").toLowerCase(Locale.ROOT);
    }
    static String role(String id,String pkg){
        String n=resourceName(id,pkg);
        if(n.equals("balancetype"))return ACCOUNT;
        if(n.equals("balance"))return BALANCE;
        if(n.equals("assetslist")||n.equals("contentassets")||n.equals("categorieslist"))return "LISTA_ATIVOS";
        if(n.matches(".*(?:balance|account|login|signin|logout|splash|password|passwd|senha|credential|token|secret|email|phone|mobile|cpf|profile|user|wallet|deposit|withdraw|payment|fund|bank|address|customer|personal|birth|document|verification|sessionid|pin|otp|kyc).*"))return OMIT;
        if(n.matches("(?:asset|assetname|assettitle|assetsymbol|selectedasset|currentasset|instrument|instrumentname|instrumenttitle|instrumentsymbol|ticker|tickersymbol|symbol|currencypair|pairname|activetitle|activeasset|activeinstrument|marketname|tradename)"))return "ATIVO";
        if(n.matches("(?:markettype|tradetype|optiontype|instrumenttype|assettype|tradingmode|modality|producttype|tradingtype)"))return "MODALIDADE";
        if(n.matches("(?:payout|payoutvalue|payoutpercent|payoutpercentage|profitpercent|profitpercentage|profitability|profitabilityvalue|returnpercent|returnpercentage|returnrate|payoutlabel)"))return "RETORNO";
        if(n.matches("(?:expiration|expirationtime|expirationvalue|expiry|expirytime|expiryvalue|duration|durationvalue|expirationtimer|expirytimer|countdown|countdowntimer|timeleft|optionduration)"))return "EXPIRACAO";
        if(n.matches("(?:price|currentprice|marketprice|quoteprice|quotevalue|currentquote|lastprice|liveprice|pricevalue|lastquote|assetprice|instrumentprice)"))return "COTACAO";
        if(n.matches("(?:openprice|candleopen|candleopenprice|ohlcopen)"))return "CANDLE_ABERTURA";
        if(n.matches("(?:highprice|candlehigh|candlehighprice|ohlchigh)"))return "CANDLE_MAXIMA";
        if(n.matches("(?:lowprice|candlelow|candlelowprice|ohlclow)"))return "CANDLE_MINIMA";
        if(n.matches("(?:closeprice|candleclose|candlecloseprice|ohlcclose)"))return "CANDLE_FECHAMENTO";
        if(n.matches(".*(?:chart|candlestick|candlechart|graphview|plotview).*"))return "GRAFICO";
        if(n.matches("(?:buy|buybutton|buttonbuy|call|callbutton|buttoncall|higher|higherbutton|upbutton|tradeup|buyaction)"))return "CONTROLE_ALTA";
        if(n.matches("(?:sell|sellbutton|buttonsell|put|putbutton|buttonput|lower|lowerbutton|downbutton|tradedown|sellaction)"))return "CONTROLE_BAIXA";
        if(n.matches("(?:amount|amountvalue|tradeamount|investment|investmentvalue|investmentamount|stake|stakesize)"))return "VALOR_CONTROLE";
        if(n.matches(".*(?:tradehistory|orderhistory|positionhistory|closedtrades|openpositions|historyview).*"))return "HISTORICO";
        return OTHER;
    }
    private static String accountOne(CharSequence s){
        String x=Labels.norm(s);
        if(DEMO_LABELS.contains(x))return DEMO;
        if(REAL_LABELS.contains(x))return REAL;
        return UNKNOWN;
    }
    static String account(CharSequence text,CharSequence desc){
        String a=accountOne(text),b=accountOne(desc);
        if((DEMO.equals(a)&&REAL.equals(b))||(REAL.equals(a)&&DEMO.equals(b)))return CONFLICT;
        if(REAL.equals(a)||REAL.equals(b))return REAL;
        if(DEMO.equals(a)&& (DEMO.equals(b)||Labels.norm(desc).isEmpty()))return DEMO;
        if(DEMO.equals(b)&&Labels.norm(text).isEmpty())return DEMO;
        return UNKNOWN;
    }
    static String combineAccount(int demo,int real,int conflict,int unknown,boolean otherReal){
        if(conflict>0 || (real>0&&demo>0) || (demo>0&&otherReal))return CONFLICT;
        if(real>0)return REAL;
        if(demo>0&&unknown==0&&!otherReal)return DEMO;
        return UNKNOWN;
    }
    private static String normalized(CharSequence s){
        if(s==null||s.length()>80)return "";
        String x=s.toString().trim().replace('\u00a0',' ');
        if(x.contains("@")||x.contains("\n")||x.contains("\r"))return "";
        return x;
    }
    private static String asset(String x){
        String s=x.toUpperCase(Locale.ROOT).replaceAll("\\s+"," ").trim();
        boolean otc=s.endsWith(" (OTC)")||s.endsWith(" OTC")||s.endsWith("-OTC");
        if(otc)s=s.replaceFirst("(?: \\(OTC\\)| OTC|-OTC)$","").trim();
        if(s.equals("BITCOIN"))s="BTC";
        if(s.equals("ETHEREUM"))s="ETH";
        if(s.equals("SOLANA"))s="SOL";
        if(s.equals("CARDANO"))s="ADA";
        if(s.equals("RIPPLE"))s="XRP";
        if(s.equals("DOGECOIN"))s="DOGE";
        if(s.equals("LITECOIN"))s="LTC";
        if(s.equals("POLKADOT"))s="DOT";
        if(s.equals("AVALANCHE"))s="AVAX";
        if(s.equals("CHAINLINK"))s="LINK";
        if(s.equals("BITCOIN CASH"))s="BCH";
        if(s.equals("TRON"))s="TRX";
        if(s.equals("GOLD")||s.equals("OURO"))s="XAU";
        if(s.equals("SILVER")||s.equals("PRATA"))s="XAG";
        if(ASSETS.contains(s))return s+(otc?" OTC":"");
        String[] pair=s.replace(" / ","/").split("/",-1);
        if(pair.length==2&&ASSETS.contains(pair[0])&&ASSETS.contains(pair[1])&&!pair[0].equals(pair[1]))return pair[0]+"/"+pair[1]+(otc?" OTC":"");
        return "";
    }
    static boolean valueRole(String role){
        return Arrays.asList("ATIVO","MODALIDADE","RETORNO","EXPIRACAO","COTACAO",
                "CANDLE_ABERTURA","CANDLE_MAXIMA","CANDLE_MINIMA","CANDLE_FECHAMENTO").contains(role);
    }
    static String value(String role,CharSequence input){
        String x=normalized(input);
        if(x.isEmpty())return "";
        if("ATIVO".equals(role))return asset(x);
        if("MODALIDADE".equals(role)){
            String y=Labels.norm(x);
            return Arrays.asList("digital","blitz","forex","commodities","perpetuo","perpetual","cfd","binaria","binary").contains(y)?y:"";
        }
        if("RETORNO".equals(role)){
            if(!PERCENT.matcher(x).matches())return "";
            try{
                BigDecimal v=new BigDecimal(x.replace("%","").trim().replace(',','.'));
                return v.signum()>=0&&v.compareTo(BigDecimal.valueOf(1000))<=0?v.stripTrailingZeros().toPlainString()+"%":"";
            }catch(NumberFormatException e){return "";}
        }
        if("EXPIRACAO".equals(role)){
            String y=Labels.norm(x);
            if(DURATION.matcher(y).matches()||CLOCK.matcher(y).matches())return y;
            return "";
        }
        if("COTACAO".equals(role)||role.startsWith("CANDLE_")){
            if(!PRICE.matcher(x).matches())return "";
            try{return new BigDecimal(x.replace(',','.')).signum()>0?x:"";}catch(NumberFormatException e){return "";}
        }
        return "";
    }
    static String consistentValue(String role,CharSequence text,CharSequence desc){
        String a=value(role,text),b=value(role,desc);
        if(!a.isEmpty()&&!b.isEmpty()&&!a.equals(b))return "";
        return a.isEmpty()?b:a;
    }
    static String classKind(CharSequence raw){
        String s=raw==null?"":raw.toString();
        if(s.equals("android.webkit.WebView"))return "WEBVIEW";
        if(s.equals("android.view.SurfaceView")||s.equals("android.view.TextureView"))return "SUPERFICIE";
        if(s.equals("android.widget.TextView"))return "TEXTO";
        if(s.equals("android.widget.Button")||s.equals("android.widget.ImageButton"))return "BOTAO";
        if(s.equals("android.widget.ImageView"))return "IMAGEM";
        if(s.equals("android.widget.EditText"))return "EDITAVEL";
        if(s.equals("android.view.View"))return "VIEW_GENERICA";
        if(s.startsWith("android.widget."))return "WIDGET_ANDROID";
        if(s.startsWith("android.view."))return "VIEW_ANDROID";
        return "OUTRA_CLASSE";
    }
}
