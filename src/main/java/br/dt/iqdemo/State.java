package br.dt.iqdemo;
import android.os.SystemClock;
import org.json.*;
import java.util.*;

final class State {
    static boolean connected;
    static long until;
    static String target="";
    static int snapshots, missing, visibleNodes, ignoredSensitive;
    static String status="Ainda não iniciado";
    static LinkedHashMap<String,JSONObject> found=new LinkedHashMap<>();
    static synchronized void start(String pkg) {
        if (!Labels.allowed(pkg) || !connected) throw new IllegalStateException("Serviço ou aplicativo indisponível");
        target=pkg; snapshots=missing=visibleNodes=ignoredSensitive=0; found.clear();
        until=SystemClock.elapsedRealtime()+45000L; status="Observação autorizada por até 45 segundos";
    }
    static synchronized boolean active() {
        if (until>0 && SystemClock.elapsedRealtime()>=until) { until=0; status="Janela de observação encerrada"; }
        return connected && until>0;
    }
    static synchronized void stop(String why) { until=0; status=why; }
    static synchronized void clear() { stop("Relatório apagado"); target=""; found.clear(); snapshots=missing=visibleNodes=ignoredSensitive=0; }
    static synchronized void add(JSONObject n) {
        if (!active() || found.size()>=120) return;
        found.put(n.toString(),n);
    }
    static synchronized String report() {
        active();
        JSONObject j=new JSONObject();
        try {
            j.put("app", "DT Demo Android 0.1.1 - somente leitura");
            j.put("pacote_alvo",target); j.put("android_api",android.os.Build.VERSION.SDK_INT);
            j.put("estado",status); j.put("servico_conectado",connected);
            j.put("capturas_validas",snapshots); j.put("capturas_sem_raiz_alvo",missing);
            j.put("max_nos_visiveis",visibleNodes); j.put("nos_sensiveis_ignorados",ignoredSensitive);
            j.put("conta_demo_confirmada",false); j.put("ordens_enviadas",0);
            j.put("nota","Rotulos observados nao comprovam conta selecionada. Nenhuma acao de negociacao implementada. Sem valores de saldo, precos, texto bruto ou imagens.");
            JSONArray a=new JSONArray(); for(JSONObject n:found.values())a.put(n); j.put("controles_candidatos",a);
            return j.toString(2);
        } catch(JSONException e){return "Erro ao gerar relatório";}
    }
}
