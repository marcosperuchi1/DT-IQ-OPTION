package br.dt.iqdemo;

/** Distinct report origins for read-only diagnostics. */
final class DiagnosticMode {
    static final long STRUCTURAL_MS=45000L;
    static final String STRUCTURAL_ORIGIN="IQ_OPTION_DIAGNOSTICO_ESTRUTURAL_SEM_PROJECAO";
    static final String VISUAL_ORIGIN="IQ_OPTION_JANELA_SELECIONADA_DIAGNOSTICO_VISUAL";
    private DiagnosticMode(){}
    static String origin(boolean structural){return structural?STRUCTURAL_ORIGIN:VISUAL_ORIGIN;}
    static boolean validReport(String origin,int orders){return orders==0&&(STRUCTURAL_ORIGIN.equals(origin)||VISUAL_ORIGIN.equals(origin));}
}
