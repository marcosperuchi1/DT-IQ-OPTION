package br.dt.iqdemo;

/** Chronological shadow research, not a trade engine. Selects using earlier resolved outcomes only. */
final class M1Research {
    static final String VERSION="walk-forward-v1";
    static final int MIN_SIGNALS=50, RECENT_LIMIT=100;
    static final double BREAK_EVEN=2500.0/(2500+1955);
    static final class Stats {
        long win,loss,tie;
        long n(){return win+loss+tie;}
        long net(){return 1955L*win-2500L*loss-25L*tie;}
        void add(int result){
            if(result==1)win++;else if(result==-1)loss++;else if(result==0)tie++;
            else throw new IllegalArgumentException("Resultado inválido");
        }
        // Nominal Wilson score used only as a conservative ranking heuristic.
        // Serial and cross-strategy dependence invalidate a formal confidence guarantee.
        double score(){
            double n=n();if(n==0)return 0;
            double p=win/n,z=1.96,z2=z*z;
            return (p+z2/(2*n)-z*Math.sqrt(p*(1-p)/n+z2/(4*n*n)))/(1+z2/n);
        }
        boolean eligible(){return n()>=MIN_SIGNALS&&net()>0&&score()>BREAK_EVEN;}
        String reason(){
            if(n()<MIN_SIGNALS)return "amostra_insuficiente";
            if(net()<=0)return "resultado_nao_positivo";
            if(score()<=BREAK_EVEN)return "score_abaixo_equilibrio";
            return "elegivel_heuristica";
        }
    }
    final Stats[] rules=new Stats[8];
    final StringBuilder[] recent=new StringBuilder[8];
    final Stats picked=new Stats();
    final long[] selections=new long[8];
    long first,end,candles,noSignal,noEligible;
    M1Research(){for(int i=0;i<rules.length;i++){rules[i]=new Stats();recent[i]=new StringBuilder();}}
    Stats recentStats(int rule){
        Stats stats=new Stats();StringBuilder seq=recent[rule];
        for(int i=0;i<seq.length();i++){
            char ch=seq.charAt(i);
            if(ch=='W')stats.add(1);else if(ch=='L')stats.add(-1);else if(ch=='T')stats.add(0);
            else throw new IllegalArgumentException("Resultado recente inválido");
        }
        return stats;
    }
    void addRecent(int rule,int outcome){
        StringBuilder seq=recent[rule];seq.append(outcome>0?'W':outcome<0?'L':'T');
        if(seq.length()>RECENT_LIMIT)seq.deleteCharAt(0);
    }
    int choose(int[] directions){
        int best=-1;double score=-1;
        for(int s=0;s<8;s++){
            if(directions[s]!=0&&rules[s].eligible()&&rules[s].score()>score){
                best=s;score=rules[s].score();
            }
        }return best;
    }
    int observe(long time,int[] directions,int actual){
        if(directions==null||directions.length!=8||actual< -1||actual>1||
            time<=0||time%60000!=0||(end!=0&&time<end))
            throw new IllegalArgumentException("Amostra adaptativa inválida");
        boolean any=false;for(int d:directions){if(d< -1||d>1)throw new IllegalArgumentException("Sinal inválido");if(d!=0)any=true;}
        if(first==0)first=time;
        // Commit a historical shadow choice BEFORE incorporating this candle's result.
        int chosen=choose(directions);
        if(!any)noSignal++;
        else if(chosen<0)noEligible++;
        else{selections[chosen]++;picked.add(directions[chosen]*actual);}
        for(int s=0;s<8;s++)if(directions[s]!=0){
            int outcome=directions[s]*actual;rules[s].add(outcome);addRecent(s,outcome);
        }
        candles++;end=time+60000;
        return chosen;
    }
    void validate(long ledgerMinutes,long ledgerEnd){
        if(candles<0||candles>ledgerMinutes||noSignal<0||noEligible<0||
            (candles==0?(first!=0||end!=0):(first<=0||first%60000!=0||end!=ledgerEnd||end<=first||candles>(end-first)/60000)))
            throw new IllegalArgumentException("Pesquisa adaptativa inválida");
        if(picked.win<0||picked.loss<0||picked.tie<0||picked.n()>candles||
            noSignal+noEligible+picked.n()!=candles)
            throw new IllegalArgumentException("Seleção adaptativa inválida");
        long sum=0;
        for(int s=0;s<8;s++){
            Stats a=rules[s];
            if(a.win<0||a.loss<0||a.tie<0||a.n()>candles||selections[s]<0||selections[s]>a.n())
                throw new IllegalArgumentException("Regra adaptativa inválida");
            Stats recentResult=recentStats(s);
            if(recentResult.n()>RECENT_LIMIT||recentResult.win>a.win||recentResult.loss>a.loss||recentResult.tie>a.tie)
                throw new IllegalArgumentException("Janela recente incompatível");
            sum+=selections[s];
        }
        if(sum!=picked.n())throw new IllegalArgumentException("Contagem adaptativa inválida");
    }
}
