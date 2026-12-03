package br.dt.iqdemo;
import java.util.*;

/** One manual demo ticket, frozen before opening the brokerage app.
 * No price feed, recommendation, external action, authentication or order path.
 */
final class DemoTicket {
    static final String LEGACY_VERSION="manual-demo-ticket-v1",VERSION="manual-demo-ticket-v2";
    static final int MAX_TICKETS=300,LEGACY_MAX_AMOUNT=2500,MAX_AMOUNT=10000,MAX_REVISIONS=8;
    static final int[] CHART={1,5,15,30},EXPIRY={1,3,5,10,15,30,60,120};
    static final String[] MODE={"Blitz","Binária","Digital"};
    static boolean contains(int[] list,int v){for(int i:list)if(i==v)return true;return false;}
    static void require(boolean b,String s){if(!b)throw new IllegalArgumentException(s);}
    // Fixed payout model only: full loss, refunded tie, or declared profit.
    // Integer rounding can differ by one cent; accept only floor/ceiling.
    static void verifyPayout(int amount,int payout,int net){
        require(amount>0&&amount<=MAX_AMOUNT&&payout>0&&payout<=10000,"Valor ou payout inválido.");
        long product=(long)amount*payout;
        long floor=product/10000,ceil=(product+9999)/10000;
        require(net==0||net==-amount||(net>0&&net>=floor&&net<=ceil),"Resultado incompatível com valor e payout. Confira a entrada, o retorno e o saldo.");
    }
    static final class Plan{
        final String id,asset,mode,rule,direction;final int chart,expiry,amount,balance,payout;final long prepared;
        Plan(String id,String asset,String mode,String rule,String direction,int chart,int expiry,int amount,int balance,long prepared){
            this(id,asset,mode,rule,direction,chart,expiry,amount,balance,prepared,-1);
        }
        Plan(String id,String asset,String mode,String rule,String direction,int chart,int expiry,int amount,int balance,long prepared,int payout){
            require(id!=null&&id.matches("[a-f0-9-]{36}"),"Identificador inválido");
            require(asset!=null&&asset.matches("[A-Z0-9][A-Z0-9./ -]{0,29}"),"Informe o ativo como exibido (ex.: EUR/USD OTC)");
            require(Arrays.asList(MODE).contains(mode),"Modalidade inválida");
            require(rule!=null&&!rule.isEmpty()&&rule.length()<=100&&!rule.contains("\n")&&!rule.contains("\r"),"Hipótese inválida");
            require("COMPRA".equals(direction)||"VENDA".equals(direction),"Direção inválida");
            require(contains(CHART,chart)&&contains(EXPIRY,expiry),"Tempo inválido");
            require(payout==-1||(payout>0&&payout<=10000),"Payout experimental deve ser maior que zero e até 100%.");
            require(amount>0&&amount<=(payout==-1?LEGACY_MAX_AMOUNT:MAX_AMOUNT)&&balance>=amount&&prepared>0,"Valor virtual inválido ou acima do limite experimental");
            this.id=id;this.asset=asset;this.mode=mode;this.rule=rule;this.direction=direction;this.chart=chart;this.expiry=expiry;this.amount=amount;this.balance=balance;this.prepared=prepared;this.payout=payout;
        }
        void verifyResult(long execution,long settled,int net,int after){
            require(execution>=prepared&&settled>=execution+expiry*60000L&&settled>0,"Confira os horários: o vencimento informado ainda não transcorreu");
            require(net>=-amount&&DemoJournal.reconciled(balance,net,after),"Saldo não reconciliado. Registre uma única entrada, sem recargas nem posições simultâneas.");
            if(payout!=-1)verifyPayout(amount,payout,net);
        }
    }
}
