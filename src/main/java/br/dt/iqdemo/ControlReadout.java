package br.dt.iqdemo;

import java.math.BigDecimal;
import java.util.*;

/** Bounded read-only control survey. No node handles, coordinates, arbitrary text,
 * account balances, images, or accessibility actions. All values are candidates. */
final class ControlReadout {
    static final String VERSION="iq-controls-readonly-v1";
    static final long LIMIT_MS=90000L;
    static final int STABLE=3,MAX_CHANGES=24;
    static final String[] FIELDS={"PERIODO_GRAFICO","TIPO_GRAFICO","EXPIRACAO","TEMPORIZADOR_AMBIGUO","VALOR_ENTRADA","PAYOUT","CONTROLE_ALTA","CONTROLE_BAIXA"};
    static final int PERIOD=0,TYPE=1,EXPIRY=2,TIMER=3,AMOUNT=4,PAYOUT=5,UP=6,DOWN=7;
    static int role(String id,String pkg){
        String safe=Labels.safeId(id,pkg);if(safe.isEmpty())return -1;
        String n=safe.substring(safe.indexOf(":id/")+4).replace("_","").toLowerCase(Locale.ROOT);
        if(n.matches("(?:candleinterval|candleperiod|candletimeframe|candletime|chartinterval|chartperiod|charttimeframe|timeframe|timeframevalue|buttoncandleinterval|buttontimeframe|buttonchartinterval|selectedtimeframe)"))return PERIOD;
        if(n.matches("(?:buttoncharttype|charttype|charttypevalue)"))return TYPE;
        if(n.matches("(?:expiration|expirationtime|expirationvalue|expiry|expirytime|expiryvalue|duration|durationvalue|optionduration|expirationtimer|expirytimer)"))return EXPIRY;
        if(n.matches("(?:timerinterval|timerintervalvalue|buttontimerinterval|countdown|countdowntimer|timeleft)"))return TIMER;
        if(n.matches("(?:amount|amountvalue|tradeamount|investment|investmentvalue|investmentamount|stake|stakesize)"))return AMOUNT;
        if(n.matches("(?:payout|payoutvalue|payoutpercent|payoutpercentage|profitpercent|profitpercentage|profitability|profitabilityvalue|returnpercent|returnpercentage|returnrate|payoutlabel)"))return PAYOUT;
        if(n.matches("(?:buy|buybutton|buttonbuy|call|callbutton|buttoncall|higher|higherbutton|upbutton|tradeup|buyaction)"))return UP;
        if(n.matches("(?:sell|sellbutton|buttonsell|put|putbutton|buttonput|lower|lowerbutton|downbutton|tradedown|sellaction)"))return DOWN;
        return -1;
    }
    static int direction(CharSequence text,CharSequence desc){
        int a=directionOne(text),b=directionOne(desc);
        if(a>=0&&b>=0&&a!=b)return -1;
        return a>=0?a:b;
    }
    private static int directionOne(CharSequence s){
        String n=Labels.norm(s);
        if(n.matches("compra|comprar|alta|acima|buy|higher|call"))return UP;
        if(n.matches("venda|vender|baixa|abaixo|sell|lower|put"))return DOWN;
        return -1;
    }
    static String value(int field,CharSequence raw){
        if(raw==null||raw.length()>40)return "";
        String x=raw.toString().replace('\u00a0',' ').trim();
        if(x.contains("\n")||x.contains("\r")||x.contains("@"))return "";
        String n=Labels.norm(x);
        if(field==PERIOD||field==EXPIRY||field==TIMER){
            if(n.matches("[0-9]{1,2}:[0-5][0-9](?::[0-5][0-9])?"))return field==PERIOD?"":"RELOGIO_OU_CONTAGEM:"+n;
            if(field==PERIOD&&n.matches("[mh][1-9][0-9]{0,2}"))n=n.substring(1)+n.charAt(0);
            if(!n.matches("[1-9][0-9]{0,2}\\s*(?:s|seg|segundos?|m|min|minutos?|h|horas?)"))return "";
            String number=n.replaceFirst("[^0-9].*$",""),unit=n.substring(number.length()).trim();
            int v=Integer.parseInt(number),seconds=v*(unit.startsWith("h")?3600:unit.startsWith("m")?60:1);
            if(seconds>86400)return "";
            return (field==PERIOD?"PERIODO_SEGUNDOS:":field==EXPIRY?"DURACAO_EXIBIDA_SEGUNDOS:":"TEMPORIZADOR_EXIBIDO_SEGUNDOS:")+seconds;
        }
        if(field==TYPE){
            if(n.matches("velas|candles|candlestick|candlesticks"))return "VELAS";
            if(n.matches("linha|line"))return "LINHA";
            if(n.matches("barras|bars"))return "BARRAS";
            if(n.matches("heikin ashi|heikin-ashi"))return "HEIKIN_ASHI";
            return "";
        }
        if(field==UP||field==DOWN)return directionOne(raw)==field?"ROTULO_EXATO":"";
        try{
            if(field==PAYOUT){
                if(!n.matches("[0-9]{1,3}(?:[.,][0-9]{1,2})?\\s*%"))return "";
                BigDecimal v=new BigDecimal(n.replace("%","").trim().replace(',','.'));
                return v.signum()>0&&v.compareTo(BigDecimal.valueOf(100))<=0?v.stripTrailingZeros().toPlainString()+"%":"";
            }
            if(field==AMOUNT){
                boolean usd=n.startsWith("us$")||n.startsWith("usd ")||n.endsWith(" usd");
                boolean dollar=n.startsWith("$");
                if(usd)n=n.replaceFirst("^(?:us\\$\\s*|usd\\s+)","").replaceFirst("\\s+usd$","");
                else if(dollar)n=n.substring(1).trim();
                if(!n.matches("[0-9]{1,7}(?:[.,][0-9]{1,2})?"))return "";
                BigDecimal v=new BigDecimal(n.replace(',','.'));
                if(v.signum()<=0)return "";
                return (usd?"USD:":dollar?"SIMBOLO_DOLAR:":"MOEDA_INDEFINIDA:")+v.setScale(2).toPlainString();
            }
        }catch(ArithmeticException|NumberFormatException ignored){}
        return "";
    }
    static String consistent(int field,CharSequence text,CharSequence desc){
        String a=value(field,text),b=value(field,desc);
        return !a.isEmpty()&&!b.isEmpty()&&!a.equals(b)?"":a.isEmpty()?b:a;
    }
    static final class Frame{
        final int[] nodes=new int[FIELDS.length],editable=new int[FIELDS.length],direct=new int[FIELDS.length],valid=new int[FIELDS.length];
        final String[] values=new String[FIELDS.length];
        void add(int field,boolean edit,boolean action,String v){
            if(field<0||field>=FIELDS.length)return;
            nodes[field]++;if(edit){editable[field]++;return;}
            if(action)direct[field]++;
            if(v!=null&&!v.isEmpty()){valid[field]++;values[field]=v;}
        }
        String unique(int f){return nodes[f]==1&&valid[f]==1&&editable[f]==0?values[f]:"";}
    }
    static final class Change{
        final long ms;final String value;
        Change(long ms,String v){this.ms=ms;value=v;}
    }
    static final class Field{
        int seen,editable,ambiguous,actionUnique,readable,stable,changesDropped;
        int run;String candidate="",lastStable="";
        final ArrayList<Change> changes=new ArrayList<>();
        void reset(){run=0;candidate="";}
        void observe(Frame frame,int f,long ms){
            if(frame.nodes[f]>0)seen++;
            if(frame.editable[f]>0)editable++;
            if(frame.nodes[f]>1)ambiguous++;
            if(frame.nodes[f]==1&&frame.direct[f]==1)actionUnique++;
            String v=frame.unique(f);if(v.isEmpty()){reset();return;}
            readable++;if(v.equals(candidate))run++;else{candidate=v;run=1;}
            if(run>=STABLE){
                stable++;
                if(!v.equals(lastStable)){
                    lastStable=v;
                    if(changes.size()<MAX_CHANGES)changes.add(new Change(ms,v));else changesDropped++;
                }
            }
        }
    }
    final Field[] fields=new Field[FIELDS.length];
    final TreeMap<String,Integer> blockers=new TreeMap<>();
    int eligible;
    ControlReadout(){for(int i=0;i<fields.length;i++)fields[i]=new Field();}
    void block(String reason){blockers.put(reason,blockers.getOrDefault(reason,0)+1);for(Field f:fields)f.reset();}
    void observe(Frame frame,long ms){if(ms<0||ms>LIMIT_MS)return;eligible++;for(int i=0;i<fields.length;i++)fields[i].observe(frame,i,ms);}
    int stableFields(){int n=0;for(Field f:fields)if(!f.lastStable.isEmpty())n++;return n;}
}
