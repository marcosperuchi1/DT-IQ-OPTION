package br.dt.iqdemo;

/** Pure monotonic timing functions used by the screen, service and JVM tests. */
final class ProbeTiming {
    static final long LIMIT_MS=15000L,STARTUP_MS=3000L,CONSENT_MS=60000L;
    private ProbeTiming(){}
    static String errorCategory(Throwable e){
        if(e instanceof SecurityException)return "SEGURANCA_ANDROID";
        if(e instanceof IllegalStateException)return "ESTADO_INVALIDO";
        if(e instanceof IllegalArgumentException)return "ARGUMENTO_INVALIDO";
        if(e instanceof LinkageError)return "API_INCOMPATIVEL";
        return "OUTRA_FALHA_EXECUCAO";
    }
    static boolean consentFresh(long now,long granted){return granted>=0&&now>=granted&&now-granted<CONSENT_MS;}
    static long remaining(long now,long began){return Math.max(0L,LIMIT_MS-Math.max(0L,now-began));}
    static int seconds(long remaining){return (int)((Math.min(LIMIT_MS,Math.max(0L,remaining))+999L)/1000L);}
    static boolean mayStart(boolean armed,boolean otherSession){return armed&&!otherSession;}
    static String completion(int resize,int visibility,boolean ever,int buffers){return resize>0&&visibility>0&&ever&&buffers>0?"CALLBACKS_E_BUFFER_OBSERVADOS":"LIMITE_AUTOTESTE";}
}
