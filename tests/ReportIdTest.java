package br.dt.iqdemo;
public class ReportIdTest {
  static int n=0;
  static void check(boolean b){n++;if(!b)throw new AssertionError("report ID test "+n);}
  public static void main(String[] args){
    String id=ReportId.create();
    check(ReportId.valid(id));
    check(!id.equals(ReportId.create()));
    for(String s:new String[]{null,"","..","../secret","/etc/passwd",id+".json",id+"/../",id+"%2f","other"})check(!ReportId.valid(s));
    System.out.println(n+" report ID tests passed");
  }
}
