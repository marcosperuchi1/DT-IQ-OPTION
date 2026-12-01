package br.dt.iqdemo;
public final class M1AutoSessionTest{
    static void ok(boolean b){if(!b)throw new AssertionError("M1 auto session");}
    public static void main(String[] args){
        long now=10000,utc=1767225600000L;
        M1AutoSession s=new M1AutoSession(now,utc,5,new boolean[]{true,false,true});
        ok(s.due(now)&&s.beginRound(now)&&!s.beginRound(now));
        ok(s.takeNext(now)==0&&s.takeNext(now+1)==2&&s.takeNext(now+2)==-1);
        ok(s.counts[0].attempts==1&&s.counts[1].attempts==0&&s.counts[2].attempts==1);
        ok(!s.due(now+59999)&&s.beginRound(now+60000));
        ok(s.takeNext(now+60000)==0&&s.takeNext(now+180001)==2&&s.takeNext(now+180002)==-1);
        ok(!s.due(now+239999)&&s.beginRound(now+240000));
        ok(s.takeNext(now+240000)==0&&s.takeNext(now+300000)==-1&&s.expired(now+300000));
        s.finish(now+300000,utc+300000,"fim");ok(!s.beginRound(now+300001));
        M1Ledger.Change c=new M1Ledger.Change(0,60000,0,1,239);c.signals=2;c.ops[0]=1;c.blocks[0]=1;
        c.evidence[0][2]=1;c.evidence[0][3]=-1;c.evidence[0][10]=1;c.evidence[0][13]=1;c.evidence[0][16]=1955;
        s.counts[0].accept(c,1);s.counts[0].accept(new M1Ledger.Change(0,0,0,0,240),1);
        ok(s.counts[0].prior.candles==1&&s.counts[0].prior.signals==2&&s.counts[0].prior.net[0]==1955);
        ok(s.counts[0].during.candles==0);
        M1AutoSession.Counts split=new M1AutoSession.Counts();
        M1Ledger.Change two=new M1Ledger.Change(0,120000,0,2,238);
        two.evidence[1][2]=1;two.evidence[1][10]=1;two.evidence[1][16]=-2500;
        split.accept(two,1);
        ok(split.prior.candles==1&&split.prior.noSignal==1&&split.during.candles==1&&split.during.net[0]==-2500);
        ok(s.counts[0].saved==1&&s.counts[0].empty==1&&s.counts[0].candles==1&&s.counts[0].ops[0]==1&&s.counts[0].blocks[0]==1);
        for(int d:M1AutoSession.DURATIONS){
            M1AutoSession q=new M1AutoSession(now,utc,d,new boolean[]{true,true,true});
            for(int n=0;n<d;n++){
                long tick=now+n*60000L;ok(q.beginRound(tick));
                ok(q.takeNext(tick)==0&&q.takeNext(tick+1)==1&&q.takeNext(tick+2)==2&&q.takeNext(tick+3)==-1);
            }
            ok(q.rounds==d&&q.expired(now+d*60000L)&&!q.beginRound(now+d*60000L));
        }
        try{new M1AutoSession(now,utc,10,new boolean[]{true,false,false});throw new AssertionError("Duração aceita");}catch(IllegalArgumentException expected){}
        try{new M1AutoSession(now,utc,5,new boolean[]{false,false,false});throw new AssertionError("Ativos vazios");}catch(IllegalArgumentException expected){}
        System.out.println("M1 auto: duration, selected assets, no overlap, missed slots and counters passed");
    }
}
