package br.dt.iqdemo;
import java.util.*;
public class SelectionTest{
    static int n;
    static Set<String> s(String... x){return new HashSet<>(Arrays.asList(x));}
    static void eq(String a,String b){n++;if(!a.equals(b))throw new AssertionError("Selection test "+n+": "+a);}
    public static void main(String[] args){
        eq(Selection.status("Digital",s("EUR/USD"),s("forex"),s("forex"),true),"DIVERGENTE");
        eq(Selection.status("Digital",s("EUR/USD"),s(),s("forex"),false),"DIVERGENTE");
        eq(Selection.status("Digital",s("EUR/USD"),s("digital"),s("digital"),true),"LISTA_ATIVOS_ABERTA");
        eq(Selection.status("Digital",s("EUR/USD"),s("digital"),s("digital"),false),"COMPATIVEL_CANDIDATA");
        eq(Selection.status("Digital",s("EUR/USD","EUR/JPY"),s("digital"),s("digital"),false),"NAO_IDENTIFICADA");
        eq(Selection.status("Digital",s("EUR/USD"),s(),s("digital"),false),"NAO_IDENTIFICADA");
        eq(Selection.status("Digital",s("EUR/USD"),s("digital","forex"),s("digital","forex"),false),"NAO_IDENTIFICADA");
        eq(Selection.status("Perpétuo",s("BTC"),s("perpetual"),s("perpetual"),false),"COMPATIVEL_CANDIDATA");
        eq(Selection.status("Não informada",s("EUR/USD"),s("digital"),s("digital"),false),"NAO_IDENTIFICADA");
        eq(Selection.unique(s()),"");eq(Selection.unique(s("A","B")),"");eq(Selection.unique(s("A")),"A");
        System.out.println(n+" selection tests passed");
    }
}
