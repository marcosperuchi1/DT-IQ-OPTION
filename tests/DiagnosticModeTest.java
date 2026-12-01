package br.dt.iqdemo;
public final class DiagnosticModeTest {
    private static void ok(boolean yes){if(!yes)throw new AssertionError();}
    public static void main(String[] args){
        ok(DiagnosticMode.STRUCTURAL_MS==45000L);
        ok(DiagnosticMode.STRUCTURAL_ORIGIN.equals(DiagnosticMode.origin(true)));
        ok(DiagnosticMode.VISUAL_ORIGIN.equals(DiagnosticMode.origin(false)));
        ok(!DiagnosticMode.origin(true).equals(DiagnosticMode.origin(false)));
        ok(DiagnosticMode.validReport(DiagnosticMode.STRUCTURAL_ORIGIN,0));
        ok(DiagnosticMode.validReport(DiagnosticMode.VISUAL_ORIGIN,0));
        ok(!DiagnosticMode.validReport(DiagnosticMode.STRUCTURAL_ORIGIN,1));
        ok(!DiagnosticMode.validReport(DiagnosticMode.VISUAL_ORIGIN,-1));
        ok(!DiagnosticMode.validReport("AUTOTESTE_ANDROID_TELA_NEUTRA_DT",0));
        ok(!DiagnosticMode.validReport(null,0));
        System.out.println("DiagnosticModeTest OK");
    }
}
