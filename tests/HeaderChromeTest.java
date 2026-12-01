package br.dt.iqdemo;

public final class HeaderChromeTest{
    static int checks;
    static void ok(boolean b){checks++;if(!b)throw new AssertionError("HeaderChrome "+checks);}
    public static void main(String[] args){
        ok(HeaderChrome.depositName("depositCTA"));
        ok(!HeaderChrome.depositName("depositForm"));
        ok(!HeaderChrome.depositName("depositAmount"));
        ok(!HeaderChrome.depositName("depositPayment"));
        ok(!HeaderChrome.depositName("depositCard"));
        ok(HeaderChrome.depositLabel("+DEPOSITAR"));
        ok(HeaderChrome.depositLabels("+DEPOSITAR",null));
        ok(!HeaderChrome.depositLabels("+DEPOSITAR","100"));
        ok(!HeaderChrome.depositLabels("Depositar 100",null));
        ok(HeaderChrome.headerBounds(true,1600,738,1365,20,1580,78));
        ok(!HeaderChrome.headerBounds(true,1600,738,1365,220,1580,278));
        ok(!HeaderChrome.headerBounds(true,1600,738,900,20,1580,78));
        ok(!HeaderChrome.headerBounds(true,738,1600,600,20,700,78));
        ok(HeaderChrome.headerClass("android.view.View"));
        ok(!HeaderChrome.headerClass("android.widget.EditText"));
        ok(!HeaderChrome.headerClass("android.webkit.WebView"));
        ok(HeaderChrome.staticState(true,false,false,false,false,false,false));
        ok(!HeaderChrome.staticState(true,true,false,false,false,false,false));
        ok(!HeaderChrome.staticState(true,false,true,false,false,false,false));
        ok(!HeaderChrome.staticState(true,false,false,false,true,false,false));
        ok(!HeaderChrome.staticState(true,false,false,false,false,true,false));
        ok(!HeaderChrome.staticState(true,false,false,false,false,false,true));
        ok(HeaderChrome.depositAccepted("depositCTA",true,1,3));
        ok(!HeaderChrome.depositAccepted("depositCTA",false,1,3));
        ok(!HeaderChrome.depositAccepted("depositCTA",true,0,3));
        ok(!HeaderChrome.depositAccepted("depositCTA",true,1,6));
        ok(HeaderChrome.accountAccepted("balanceContainer",true,3,1,1,0,true));
        ok(HeaderChrome.accountAccepted("accountSwitcher",true,1,0,0,0,true));
        ok(HeaderChrome.accountAccepted("accountExpandButton",true,2,0,0,0,true));
        ok(!HeaderChrome.accountAccepted("balanceContainer",true,1,0,0,0,true));
        ok(!HeaderChrome.accountAccepted("accountDetails",true,3,1,1,0,true));
        ok(!HeaderChrome.accountAccepted("accountSwitcher",false,1,0,0,0,true));
        ok(!HeaderChrome.accountAccepted("balanceContainer",true,3,1,0,0,true));
        ok(!HeaderChrome.accountAccepted("balanceContainer",true,8,1,1,0,true));
        ok(!HeaderChrome.accountAccepted("accountSwitcher",true,1,0,0,0,false));
        ok(HeaderChrome.accountAccepted("balanceContainer",true,3,1,1,0,false));
        ok(!HeaderChrome.accountAccepted("accountMenu",true,1,0,0,1,true));
        ok(HeaderChrome.selectorLabels("Selecionar conta",null));
        ok(!HeaderChrome.selectorLabels("Conta real",null));
        ok(!HeaderChrome.selectorLabels("Saldo $100",null));
        ok(HeaderChrome.adjacentAccount(1600,738,1288,20,1348,78,1120,22,1271,75));
        ok(HeaderChrome.adjacentAccount(1600,738,1110,10,1350,88,1120,22,1271,75));
        ok(!HeaderChrome.adjacentAccount(1600,738,1000,10,1060,78,1120,22,1271,75));
        ok(!HeaderChrome.adjacentAccount(1600,738,1288,200,1348,278,1120,22,1271,75));
        System.out.println(checks+" header checks passed");
    }
}
