package br.dt.iqdemo;
import java.util.*;

/** One manual demo ticket, frozen before opening the brokerage app.
 * No price feed, recommendation, external action, authentication or order path.
 */
final class DemoTicket {
    static final String VERSION="manual-demo-ticket-v1";
    static final int MAX_TICKETS=300,MAX_AMOUNT=2500;
    static final int[] CHART={1,5,15,30},EXPIRY={1,3,5,10,15,30,60,120};
    static final String[] MODE={"Blitz","Binária","Digital"};
    static boolean contains(int[] list,int v){for(int i:list)if(i==v)return true;return false;}
    static void require(boolean b,String s){if(!b)throw new IllegalArgumentException(s);}
    static final class Plan{
        final String id,asset,mode,rule,direction;final int chart,expiry,amount,balance;final long prepared;
        Plan(String id,String asset,String mode,String rule,String direction,int chart,int expiry,int amount,int balance,long prepared){
            require(id!=null&&id.matches("[a-f0-9-]{36}"),"Identificador inválido");
            require(asset!=null&&asset.matches("[A-Z0-9][A-Z0-9./ -]{0,29}"),"Informe o ativo como exibido (ex.: EUR/USD OTC)");
            require(Arrays.asList(MODE).contains(mode),"Modalidade inválida");
            require(rule!=null&&!rule.isEmpty()&&rule.length()<=100&&!rule.contains("\n")&&!rule.contains("\r"),"Hipótese inválida");
            require("COMPRA".equals(direction)||"VENDA".equals(direction),"Direção inválida");
            require(contains(CHART,chart)&&contains(EXPIRY,expiry),"Tempo inválido");
            require(amount>0&&amount<=MAX_AMOUNT&&balance>=amount&&prepared>0,"Valor virtual inválido ou acima do limite experimental de US$ 25");
            this.id=id;this.asset=asset;this.mode=mode;this.rule=rule;this.direction=direction;this.chart=chart;this.expiry=expiry;this.amount=amount;this.balance=balance;this.prepared=prepared;
        }
        void verifyResult(long execution,long settled,int net,int after){
            require(execution>=prepared&&settled>=execution+expiry*60000L&&settled>0,"Confira os horários: o vencimento informado ainda não transcorreu");
            require(net>=-amount&&DemoJournal.reconciled(balance,net,after),"Saldo não reconciliado. Registre uma única entrada, sem recargas nem posições simultâneas.");
        }
    }
}
