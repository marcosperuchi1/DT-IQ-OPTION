package br.dt.iqdemo;
import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;
import java.util.LinkedHashSet;
import java.util.Set;

final class Labels {
    private Labels() {}
    static boolean allowed(String pkg) { return "com.iqoption".equals(pkg) || "com.iqoption.twa".equals(pkg); }
    static String norm(CharSequence s) {
        if (s == null) return "";
        String x = s.toString();
        if (x.length() > 250) return "";
        return Normalizer.normalize(x, Normalizer.Form.NFD).replaceAll("\\p{M}+", "").toLowerCase(Locale.ROOT).replaceAll("\\s+", " ").trim();
    }
    private static boolean word(String s, String p) { return Pattern.compile("(^|[^a-z0-9])(?:"+p+")($|[^a-z0-9])").matcher(s).find(); }
    static Set<String> tags(CharSequence s) {
        String x = norm(s);
        Set<String> r = new LinkedHashSet<>();
        if (x.isEmpty() || x.contains("@") || word(x,"senha|password|passcode|pin|cpf|email|e-mail|login|sign in")) return r;
        if (word(x,"conta demo|saldo demo|conta de demonstracao|conta demonstracao|conta de treinamento|conta de pratica|saldo de pratica|practice account|practice balance|demo account|demo balance|virtual account|virtual balance|training account|demo|demonstracao|practice")) r.add("DEMO_MENCIONADA");
        if (word(x,"conta real|saldo real|real account|real balance|live account|real")) r.add("REAL_MENCIONADA");
        if (word(x,"comprar|compra|buy|call|acima|subir|alta|higher")) r.add("COMPRA_OU_ALTA");
        if (word(x,"vender|venda|sell|put|abaixo|descer|baixa|lower")) r.add("VENDA_OU_BAIXA");
        if (word(x,"valor|investimento|quantia|amount|investment|stake")) r.add("VALOR");
        if (word(x,"tempo|expiracao|vencimento|duracao|time|expiry|expiration|duration")) r.add("TEMPO");
        if (word(x,"retorno|rentabilidade|lucro|profit|payout|return")) r.add("RETORNO");
        if (word(x,"historico|history|trades|operacoes|posicoes|positions")) r.add("HISTORICO_OU_POSICOES");
        if (word(x,"grafico|chart|candles|velas")) r.add("GRAFICO");
        if (word(x,"saldo|balance")) r.add("SALDO_MENCIONADO");
        if (word(x,"depositar|deposito|deposit|withdraw|saque|sacar")) r.add("FUNDS_MENCIONADOS");
        return r;
    }
    static String safeId(String id, String pkg) {
        if (!allowed(pkg) || id == null || !id.startsWith(pkg+":id/") || id.length()>160 || !id.matches("[a-zA-Z0-9_.:/]+")) return "";
        // Only keep resource identifiers that look like static UI identifiers, not user-generated values.
        String name=id.substring((pkg+":id/").length());
        if (!name.matches("[A-Za-z_][A-Za-z_0-9]{0,79}") || name.matches(".*[0-9]{5,}.*")) return "";
        return id;
    }
}
