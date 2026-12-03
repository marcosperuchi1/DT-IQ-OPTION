package br.dt.iqdemo;
public final class DemoTicketTest {
    static int n;static void ok(boolean b){if(!b)throw new AssertionError("ticket "+(n+1));n++;}
    static void reject(Runnable r){try{r.run();throw new AssertionError("aceitou");}catch(IllegalArgumentException e){n++;}}
    static DemoTicket.Plan p(int chart,int expiry,int amount,int balance){return new DemoTicket.Plan("00000000-0000-0000-0000-000000000001","EUR/USD OTC","Blitz","Teste funcional","COMPRA",chart,expiry,amount,balance,1000);}
    public static void main(String[] a){
        DemoTicket.Plan t=p(5,10,100,1000000);ok(t.chart==5&&t.expiry==10&&t.amount==100);
        t.verifyResult(2000,602000,80,1000080);n++;
        t.verifyResult(2000,602000,-100,999900);n++;
        t.verifyResult(2000,602000,0,1000000);n++;
        reject(()->t.verifyResult(999,602000,80,1000080));
        reject(()->t.verifyResult(2000,601999,80,1000080));
        reject(()->t.verifyResult(2000,602000,-101,999899));
        reject(()->t.verifyResult(2000,602000,80,1000000));
        reject(()->p(3,10,100,1000000));reject(()->p(5,2,100,1000000));reject(()->p(5,10,2501,1000000));reject(()->p(5,10,0,1000000));reject(()->p(5,10,100,99));
        DemoTicket.Plan corrected=new DemoTicket.Plan("00000000-0000-0000-0000-000000000001","EUR/USD","Blitz","Teste funcional","COMPRA",1,1,10000,1000000,1000,8900);
        corrected.verifyResult(2000,62000,8900,1008900);n++;
        corrected.verifyResult(2000,62000,-10000,990000);n++;
        corrected.verifyResult(2000,62000,0,1000000);n++;
        reject(()->corrected.verifyResult(2000,62000,89,1000089));
        reject(()->corrected.verifyResult(2000,62000,9000,1009000));
        reject(()->corrected.verifyResult(2000,62000,-9999,990001));
        reject(()->DemoTicket.verifyPayout(100,8900,8900));
        reject(()->DemoTicket.verifyPayout(10001,8900,8900));
        reject(()->DemoTicket.verifyPayout(100,0,89));
        reject(()->DemoTicket.verifyPayout(100,10001,101));
        DemoTicket.verifyPayout(101,8900,89);n++;
        DemoTicket.verifyPayout(101,8900,90);n++;
        reject(()->DemoTicket.verifyPayout(101,8900,91));
        System.out.println(n+" manual demo ticket and payout checks passed");
    }
}
