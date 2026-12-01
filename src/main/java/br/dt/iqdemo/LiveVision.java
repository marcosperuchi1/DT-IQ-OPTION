package br.dt.iqdemo;
import org.json.*;
import java.time.Instant;
import java.util.*;
import android.os.SystemClock;

final class LiveVision {
    static final int MAX_SESSIONS=8,MAX_ATTEMPTS=8;
    static final long INTERVAL=5000L;
    static final ArrayList<Session> sessions=new ArrayList<>();
    static Session current;
    static final class Session {
        final long began;final String asset,mode;final int interval,left,top,right,bottom;
        final String started=Instant.now().toString();
        final JSONArray samples=new JSONArray();
        final TreeMap<String,Integer> blockReasons=new TreeMap<>(),resourceCategories=new TreeMap<>();
        int attempts,received,accepted,discarded,blocked,secureErrors,errors;
        long lastAttempt=-1;
        String last="AGUARDANDO_JANELA";
        Session(long began,String a,String m,int seconds,int l,int t,int r,int b){
            this.began=began;asset=a;mode=m;interval=seconds;left=l;top=t;right=r;bottom=b;
        }
    }
    private LiveVision(){}
    static boolean room(){return sessions.size()<MAX_SESSIONS;}
    static Session active(){
        return current!=null&&State.active()&&State.began==current.began?current:null;
    }
    static void begin(String asset,String mode,int seconds,int l,int t,int r,int b){
        if(!room()||!State.active()||!ChartPixels.validCrop(l,t,r,b))throw new IllegalStateException("Sessão visual indisponível");
        current=new Session(State.began,asset,mode,seconds,l,t,r,b);sessions.add(current);
    }
    static void clear(){current=null;sessions.clear();}
    static boolean due(Session s){
        return s==active()&&s.attempts<MAX_ATTEMPTS&&(s.lastAttempt<0||SystemClock.elapsedRealtime()-s.lastAttempt>=INTERVAL);
    }
    static void attempted(Session s){s.attempts++;s.lastAttempt=SystemClock.elapsedRealtime();s.last="CAPTURA_SOLICITADA";}
    static void blocked(Session s,String reason){s.blocked++;s.last=reason;s.blockReasons.put(reason,s.blockReasons.getOrDefault(reason,0)+1);}
    static void resourceDetails(Session s,Set<String> categories){for(String c:categories)s.resourceCategories.put(c,s.resourceCategories.getOrDefault(c,0)+1);}
    static void discarded(Session s,String reason){s.discarded++;s.last=reason;}
    static void failure(Session s,int error){
        s.errors++;if(error==6)s.secureErrors++;
        s.last=error==6?"JANELA_PROTEGIDA":"ERRO_ANDROID_"+error;
        if(s==active())State.stop(error==6?"Captura protegida pelo Android; teste encerrado":"Captura de janela indisponível; teste encerrado");
    }
    static int norm(int v,int max){return (int)Math.round(v*1000.0/Math.max(1,max-1));}
    static void record(Session s,ChartPixels.Result r,String account,String selection,String timestamp)throws JSONException{
        if(s!=active())return;
        s.received++;s.last=r.reason;
        JSONObject j=new JSONObject();
        j.put("observacao_utc",timestamp);j.put("ms_desde_inicio",SystemClock.elapsedRealtime()-s.began);
        j.put("conta",account);j.put("selecao",selection);
        j.put("resultado",r.reason);j.put("padrao_geometrico_candidato",r.pattern);
        j.put("componentes_coloridos",r.components);j.put("corpos_verdes_candidatos",r.green);j.put("corpos_vermelhos_candidatos",r.red);
        j.put("largura_amostra_px",r.width);j.put("altura_amostra_px",r.height);
        j.put("grade_visual",CalibrationReport.grid(ChartCalibration.fit(r)));
        if(r.pattern){
            s.accepted++;
            JSONArray bodies=new JSONArray();
            for(int i=Math.max(0,r.bodies.size()-60);i<r.bodies.size();i++){
                ChartPixels.Body b=r.bodies.get(i);
                JSONObject body=new JSONObject();
                body.put("cor",b.color==2?"VERDE":"VERMELHO");
                body.put("x_relativo_0_1000",norm((b.left+b.right)/2,r.width));
                body.put("extremo_superior_y",norm(b.top,r.height));body.put("extremo_inferior_y",norm(b.bottom,r.height));
                body.put("corpo_superior_y",norm(b.bodyTop,r.height));body.put("corpo_inferior_y",norm(b.bodyBottom,r.height));bodies.put(body);
            }
            j.put("formas_normalizadas_candidatas",bodies);
        }
        s.samples.put(j);
    }
    static String summary(){
        int frames=0,patterns=0;for(Session s:sessions){frames+=s.received;patterns+=s.accepted;}
        return "\nSessões visuais: "+sessions.size()+"/"+MAX_SESSIONS+" | quadros analisados: "+frames+" | padrões candidatos: "+patterns;
    }
    static JSONObject report()throws JSONException{
        JSONObject result=new JSONObject();result.put("metodo","Android takeScreenshotOfWindow, API >=34; somente janela ativa alvo");
        result.put("nota","Diagnóstico visual experimental. Região indicada pelo usuário, processamento local de cores e componentes, sem OCR. Formas podem ser controles ou indicadores. Coordenadas relativas à região (0–1000, y cresce para baixo), não preços nem horários dos candles. Nenhuma imagem salva ou exportada. Não confirma conta, ativo, modalidade, escala, candle encerrado ou OHLC. Não alimenta estratégias.");
        result.put("precos_confirmados",false);result.put("ohlc_confirmados",false);result.put("imagens_exportadas",0);result.put("ordens_enviadas",0);
        JSONArray a=new JSONArray();
        for(Session s:sessions){
            JSONObject j=new JSONObject();
            j.put("inicio_sessao_utc",s.started);j.put("ativo_declarado",s.asset);j.put("modalidade_declarada",s.mode);j.put("intervalo_declarado_segundos",s.interval);
            j.put("declaracao_verificada",false);j.put("regiao_percentual_ltrb",new JSONArray(new int[]{s.left,s.top,s.right,s.bottom}));
            j.put("solicitacoes_captura",s.attempts);j.put("quadros_analisados",s.received);j.put("quadros_com_padrao_candidato",s.accepted);
            j.put("quadros_descartados",s.discarded);j.put("bloqueios_pre_captura",s.blocked);j.put("erros_android",s.errors);j.put("janelas_protegidas",s.secureErrors);j.put("ultimo_estado",s.last);
            j.put("bloqueios_por_motivo",new JSONObject(s.blockReasons));
            j.put("categorias_recursos_em_quadros_bloqueados",new JSONObject(s.resourceCategories));
            j.put("nota_categorias","Contagem de quadros bloqueados por categoria fixa do nome do recurso e clicabilidade; não exporta ID, texto, valor, posição ou identidade. Clicável não comprova segurança. Nenhum bloqueio é liberado.");
            j.put("amostras",s.samples);a.put(j);
        }
        result.put("sessoes",a);return result;
    }
}
