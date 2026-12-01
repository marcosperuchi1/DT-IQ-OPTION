package br.dt.iqdemo;
import java.math.BigDecimal;
import java.util.*;

// Descriptive accounting only. No actions on an external app and no order sizing output.
final class DemoJournal {
    static final int MAX_ROWS=300,MAX_SESSIONS=60,INITIAL=1000000,LIMIT=20000;
    static int cents(String text,boolean negative){
        String x=text.trim().replace(',','.');
        if(!x.matches((negative?"-?":"")+"[0-9]{1,7}(?:\\.[0-9]{1,2})?"))throw new IllegalArgumentException("Use valores em USD, sem separador de milhar, até dois decimais");
        return new BigDecimal(x).movePointRight(2).intValueExact();
    }
    static boolean reconciled(int before,int net,int after){
        return before>=0&&after>=0&&(long)before+net==after;
    }
    static final class Study{
        final int level;
        int balance=INITIAL,peak=INITIAL,drawdown,win,loss,tie,blocked,step,maxRisk,processed;
        boolean stopped;
        Study(int level){if(level<0||level>2)throw new IllegalArgumentException();this.level=level;}
        // Same ordered outcomes as the fixed-size comparison, not a recovery signal.
        // Hypothetical 80% payout and scaled costs of the old local model, not actual quotes.
        void accept(int result){
            if(result< -1||result>1)throw new IllegalArgumentException();
            if(stopped){blocked++;return;}
            int factor=1<<step,risk=2500*factor;
            if(balance-risk<INITIAL-LIMIT||balance-risk<peak-LIMIT){stopped=true;blocked++;return;}
            maxRisk=Math.max(maxRisk,risk);processed++;
            if(result>0){balance+=1955*factor;win++;step=0;}
            else if(result<0){balance-=risk;loss++;step=step<level?step+1:0;}
            else{balance-=25*factor;tie++;step=0;}
            peak=Math.max(peak,balance);drawdown=Math.max(drawdown,peak-balance);
        }
    }
    static final class Stats{
        int n,wins,losses,ties,earlyN,lateN;long net,earlyNet,lateNet,peak,dd;
        final Study[] study={new Study(0),new Study(1),new Study(2)};
        Stats(List<Integer> outcomes){
            int cut=outcomes.size()*2/3;
            for(int i=0;i<outcomes.size();i++){
                int p=outcomes.get(i),sign=Integer.signum(p);n++;net+=p;
                if(p>0)wins++;else if(p<0)losses++;else ties++;
                if(i<cut){earlyN++;earlyNet+=p;}else{lateN++;lateNet+=p;}
                peak=Math.max(peak,net);dd=Math.max(dd,peak-net);
                for(Study s:study)s.accept(sign);
            }
        }
    }
}
