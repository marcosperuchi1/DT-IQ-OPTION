package br.dt.iqdemo;

/** Read-only, staged initialization. No mutation of the stored checkpoint. */
final class SessionBootstrap {
    interface Stage {void at(String name);}
    static final class Ready{
        final LearningMemory legacy;final ContextMemory context;
        Ready(LearningMemory m,ContextMemory c){legacy=m;context=c;}
    }
    static Ready open(String raw,boolean initialized,String contextRaw,boolean contextInitialized,LearningMemory migration,Stage stage){
        stage.at("LER_MEMORIA_LEGADA");
        if(raw.isEmpty()&&initialized)throw new IllegalStateException("Memoria legada ausente");
        if(!raw.isEmpty()&&migration!=null)throw new IllegalArgumentException("Migracao ambigua");
        raw=CheckpointStorage.unpack(raw);
        LearningMemory m=raw.isEmpty()?(migration==null?new LearningMemory():migration):LearningMemory.decode(raw);
        stage.at("LER_MEMORIA_CONTEXTUAL");
        if(contextRaw.isEmpty()&&contextInitialized)throw new IllegalStateException("Memoria contextual ausente");
        if(!contextRaw.isEmpty()&&raw.isEmpty())throw new IllegalStateException("Contexto sem memoria legada");
        contextRaw=CheckpointStorage.unpack(contextRaw);
        ContextMemory c=contextRaw.isEmpty()?new ContextMemory(m.lastResolved):ContextMemory.decode(contextRaw,raw,m);
        stage.at("VERIFICAR_CHECKPOINT");
        String old=m.encode(),ctx=c.encode(old);
        LearningMemory verified=LearningMemory.decode(old);ContextMemory verifiedContext=ContextMemory.decode(ctx,old,verified);
        if(!old.equals(verified.encode())||!ctx.equals(verifiedContext.encode(old)))throw new IllegalStateException("Checkpoint divergente");
        return new Ready(m,c);
    }
}
