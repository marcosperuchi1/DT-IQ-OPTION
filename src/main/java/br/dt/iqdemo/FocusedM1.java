package br.dt.iqdemo;

import java.util.*;

// Directional research ledger only. It has no Android, network, or order API.
final class FocusedM1 {
    static final String VERSION="focused-eth-m1-paper-v1";
    static final String SYMBOL="ETHUSDT";
    static final int RULES=8, CONSENSUS=8, ADAPTIVE=9, MODELS=10;
    static final int INITIAL=1000000,RISK=2500,FEE=25,STAKE=RISK-FEE,
        PAYOUT=80,WIN=STAKE*PAYOUT/100-FEE,LOSS=-RISK,TIE=-FEE,LIMIT=20000;
    static final int MIN_EVIDENCE=30,MAX_EVIDENCE=1000000,MAX_ROUNDS=120;
    static final long MINUTE=60000L, SAFETY=10000L, CLOSE_LAG=3000L;
    static final class Stats {
        int wins,losses,ties;
        Stats(){}
        Stats(int w,int l,int t){
            if(w<0||l<0||t<0||(long)w+l+t>MAX_EVIDENCE)throw new IllegalArgumentException("Memoria invalida");
            wins=w;losses=l;ties=t;
        }
        int n(){return wins+losses+ties;}
        int decisive(){return wins+losses;}
        long net(){return (long)wins*WIN+(long)losses*LOSS+(long)ties*TIE;}
        void add(int outcome){
            if(n()>=MAX_EVIDENCE)throw new IllegalStateException("Limite de memoria");
            if(outcome>0)wins++;else if(outcome<0)losses++;else ties++;
        }
        // Descriptive lower bound. Serial correlation makes it only a filter,
        // not a guarantee or calibrated prediction of future accuracy.
        double lower(){
            double n=decisive();if(n==0)return 0;
            double p=wins/n,z=1.96,z2=z*z;
            return (p+z2/(2*n)-z*Math.sqrt(p*(1-p)/n+z2/(4*n*n)))/(1+z2/n);
        }
        boolean eligible(){
            // Include the observed tie cost in the required decisive rate.
            double required=(-LOSS+(double)ties*(-TIE)/Math.max(1,decisive()))/(WIN-LOSS);
            return decisive()>=MIN_EVIDENCE&&net()>0&&lower()>required;
        }
    }
    static final class Book{
        final Stats results=new Stats();
        int balance=INITIAL,peak=INITIAL,drawdown,blocked,abstain;
        boolean allows(){return balance-RISK>=INITIAL-LIMIT&&peak-(balance-RISK)<=LIMIT;}
        void settle(int result){
            if(!allows())throw new IllegalStateException("Limite de risco");
            results.add(result);
            balance+=result>0?WIN:result<0?LOSS:TIE;
            peak=Math.max(peak,balance);drawdown=Math.max(drawdown,peak-balance);
        }
    }
    static final class Round{
        final long signalEnd,target,decision,sourceStart,sourceEnd;
        final String digest;
        final int[] directions;
        final boolean[] entries;
        final int picked;
        long persistedAt=-1,resolvedAt=-1;
        int actual=2;
        String state="PENDENTE_GRAVACAO";
        String open="",close="";
        Round(long end,long now,long ss,long sf,String digest,int[] d,boolean[] e,int chosen){
            signalEnd=end;target=end+MINUTE;decision=now;sourceStart=ss;sourceEnd=sf;
            this.digest=digest;directions=d.clone();entries=e.clone();picked=chosen;
        }
    }
    final Stats[] evidence=new Stats[RULES];
    final Book[] books=new Book[MODELS];
    final ArrayList<Round> rounds=new ArrayList<>();
    long cursor;
    Round pending;
    FocusedM1(int[][] prior,long cursor){
        if(prior==null||prior.length!=RULES||cursor<0||cursor%MINUTE!=0)throw new IllegalArgumentException("Checkpoint invalido");
        for(int i=0;i<RULES;i++){
            if(prior[i]==null||prior[i].length!=3)throw new IllegalArgumentException("Memoria invalida");
            evidence[i]=new Stats(prior[i][0],prior[i][1],prior[i][2]);
            if(cursor==0&&evidence[i].n()!=0)throw new IllegalArgumentException("Cursor ausente");
        }
        for(int i=0;i<MODELS;i++)books[i]=new Book();
        this.cursor=cursor;
    }
    static int consensus(int[] signals){
        int up=0,down=0;
        for(int s:signals){if(s==1)up++;else if(s==-1)down++;}
        return up>=2&&down==0?1:down>=2&&up==0?-1:0;
    }
    int select(int[] signals){
        int best=-1;
        for(int i=0;i<RULES;i++)if(signals[i]!=0&&evidence[i].eligible()&&
            (best<0||evidence[i].lower()>evidence[best].lower()))best=i;
        return best;
    }
    Round plan(long end,long sourceStart,long sourceEnd,long now,long sessionEnd,String digest,int[] signals){
        if(signals==null||signals.length!=RULES||digest==null||!digest.matches("[a-f0-9]{64}"))throw new IllegalArgumentException("Sinal invalido");
        for(int v:signals)if(v< -1||v>1)throw new IllegalArgumentException("Direcao invalida");
        if(pending!=null||rounds.size()>=MAX_ROUNDS||sourceStart<=0||sourceEnd<sourceStart||
            sourceEnd-sourceStart>30000||Math.abs(now-sourceEnd)>5000||end!=(sourceStart-CLOSE_LAG)/MINUTE*MINUTE||
            end+MINUTE<=cursor||now<end+CLOSE_LAG||now+SAFETY>=end+MINUTE||
            end+2*MINUTE+CLOSE_LAG>=sessionEnd)return null;
        for(Stats s:evidence)if(s.n()>=MAX_EVIDENCE)return null;
        int chosen=select(signals);
        int[] d=Arrays.copyOf(signals,MODELS);d[CONSENSUS]=consensus(signals);
        d[ADAPTIVE]=chosen<0?0:signals[chosen];
        boolean[] enter=new boolean[MODELS];
        for(int i=0;i<MODELS;i++)enter[i]=d[i]!=0&&books[i].allows();
        Round r=new Round(end,now,sourceStart,sourceEnd,digest,d,enter,chosen);
        pending=r;rounds.add(r);cursor=r.target;
        return r;
    }
    boolean confirm(Round r,long now){
        if(pending!=r||r==null||!"PENDENTE_GRAVACAO".equals(r.state)||now<r.decision||now+5000>=r.target)return false;
        r.persistedAt=now;r.state="REGISTRADO_ANTES_DO_ALVO";return true;
    }
    void discard(String why){
        if(pending!=null){pending.state=why;pending=null;}
    }
    boolean settle(long target,int actual,String open,String close,long now,long serverEnd){
        Round r=pending;
        if(actual< -1||actual>1)throw new IllegalArgumentException("Resultado invalido");
        if(r==null||!"REGISTRADO_ANTES_DO_ALVO".equals(r.state)||r.persistedAt<r.decision||r.persistedAt+5000>=r.target||
            target!=r.target||now<target+MINUTE+CLOSE_LAG||serverEnd<target+MINUTE+CLOSE_LAG||
            Math.abs(now-serverEnd)>5000)return false;
        // All outcomes are observed only now, after the exact future candle closes.
        for(int i=0;i<RULES;i++)if(r.directions[i]!=0)evidence[i].add(r.directions[i]*actual);
        for(int i=0;i<MODELS;i++){
            if(r.directions[i]==0)books[i].abstain++;
            else if(r.entries[i])books[i].settle(r.directions[i]*actual);
            else books[i].blocked++;
        }
        r.actual=actual;r.open=open;r.close=close;r.resolvedAt=now;r.state="LIQUIDADO";
        pending=null;return true;
    }
}
