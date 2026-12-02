package br.dt.iqdemo;
public final class CheckpointStorageTest{
    static int n;
    static void ok(boolean b){if(!b)throw new AssertionError("checkpoint "+(n+1));n++;}
    static void rejects(Runnable r){try{r.run();throw new AssertionError("accepted damaged checkpoint");}catch(IllegalArgumentException expected){n++;}}
    public static void main(String[] args){
        LearningMemory m=new LearningMemory();long t=1796211900000L;m.commit(t);m.resolve(t);m.histories[0][0].add(t,1,true);
        String raw=m.encode(),packed=CheckpointStorage.pack(raw);
        ok(!packed.contains("\n")&&CheckpointStorage.unpack(packed).equals(raw));
        ok(CheckpointStorage.unpack(raw.replace("\n","\r\n")).equals(raw));
        ok(CheckpointStorage.unpack(raw.replace("\n","\\n")).equals(raw));
        String corrupt=raw.substring(0,raw.length()-3)+"x\n";
        rejects(()->LearningMemory.decode(CheckpointStorage.unpack(corrupt)));
        rejects(()->CheckpointStorage.pack(corrupt));
        rejects(()->CheckpointStorage.unpack(packed.substring(0,packed.length()-5)));
        ContextMemory cm=new ContextMemory(m.lastResolved);
        String ctx=CheckpointStorage.pack(cm.encode(raw));
        SessionBootstrap.Ready ready=SessionBootstrap.open(packed,true,ctx,true,null,x->{});
        ok(ready.legacy.encode().equals(raw)&&ready.context.observations()==0);
        ok(SessionBootstrap.open(raw.replace("\n","\r\n"),true,"",false,null,x->{}).legacy.observations()==1);
        ok(CheckpointStorage.backupOriginal("A\r\n").equals("DTUTF16BEv1:AEEADQAK"));
        System.out.println(n+" checkpoint storage checks passed");
    }
}
