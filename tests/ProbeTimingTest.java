package br.dt.iqdemo;
public final class ProbeTimingTest {
    private static void ok(boolean value){if(!value)throw new AssertionError();}
    public static void main(String[] args){
        ok(ProbeTiming.seconds(15000)==15);
        ok(ProbeTiming.seconds(14001)==15);
        ok(ProbeTiming.seconds(14000)==14);
        ok(ProbeTiming.seconds(1)==1);
        ok(ProbeTiming.seconds(0)==0);
        ok(ProbeTiming.remaining(1000,1000)==15000);
        ok(ProbeTiming.remaining(15999,1000)==1);
        ok(ProbeTiming.remaining(16000,1000)==0);
        ok(ProbeTiming.remaining(17000,1000)==0);
        ok(ProbeTiming.consentFresh(59999,0));
        ok(!ProbeTiming.consentFresh(60000,0));
        ok(!ProbeTiming.consentFresh(100,101));
        ok(ProbeTiming.mayStart(true,false));
        ok(!ProbeTiming.mayStart(false,false));
        ok(!ProbeTiming.mayStart(true,true));
        ok("CALLBACKS_E_BUFFER_OBSERVADOS".equals(ProbeTiming.completion(1,1,true,1)));
        ok("LIMITE_AUTOTESTE".equals(ProbeTiming.completion(1,1,false,1)));
        ok("LIMITE_AUTOTESTE".equals(ProbeTiming.completion(0,1,true,1)));
        ok("LIMITE_AUTOTESTE".equals(ProbeTiming.completion(1,1,true,0)));
        ok("SEGURANCA_ANDROID".equals(ProbeTiming.errorCategory(new SecurityException("private"))));
        ok("ESTADO_INVALIDO".equals(ProbeTiming.errorCategory(new IllegalStateException())));
        ok("ARGUMENTO_INVALIDO".equals(ProbeTiming.errorCategory(new IllegalArgumentException())));
        ok("API_INCOMPATIVEL".equals(ProbeTiming.errorCategory(new NoSuchMethodError())));
        ok("OUTRA_FALHA_EXECUCAO".equals(ProbeTiming.errorCategory(new RuntimeException())));
        System.out.println("ProbeTimingTest OK");
    }
}
