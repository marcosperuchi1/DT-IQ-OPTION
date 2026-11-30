package br.dt.iqdemo;
public class LabelsTest {
  private static int n=0;
  private static void check(boolean b){n++;if(!b)throw new AssertionError("case "+n);}
  public static void main(String[] args){
    check(Labels.allowed("com.iqoption"));
    check(Labels.allowed("com.iqoption.twa"));
    check(!Labels.allowed("com.iqoption.fake"));
    check(Labels.tags("Conta de demonstração $10.000,00").contains("DEMO_MENCIONADA"));
    check(Labels.tags("Saldo real $0,00").contains("REAL_MENCIONADA"));
    check(Labels.tags("Conta demo / conta real").size()==2);
    check(Labels.tags("senha: 123456 demo").isEmpty());
    check(Labels.tags("demo@example.com").isEmpty());
    check(Labels.tags("João da Silva 12345678").isEmpty());
    check(Labels.tags("COMPRAR").contains("COMPRA_OU_ALTA"));
    check(Labels.tags("expiração").contains("TEMPO"));
    check(Labels.tags("rentabilidade 82%").contains("RETORNO"));
    check(Labels.safeId("com.iqoption:id/buy_button","com.iqoption").equals("com.iqoption:id/buy_button"));
    check(Labels.safeId("com.other:id/buy_button","com.iqoption").isEmpty());
    check(Labels.safeId("com.iqoption:id/user123456","com.iqoption").isEmpty());
    check(Labels.safeId("com.iqoption:id/email@foo.com","com.iqoption").isEmpty());
    System.out.println(n+" tests passed");
  }
}
