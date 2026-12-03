package br.dt.iqdemo;
import android.content.Context;
import android.util.AtomicFile;
import java.io.*;
import java.nio.charset.StandardCharsets;
import org.json.JSONObject;

final class IqVisualStore {
    private static final int MAX=2*1024*1024;
    private static AtomicFile file(Context c){return new AtomicFile(new File(c.getFilesDir(),"iq_visual_last_v1.json"));}
    static void save(Context c,String report)throws Exception{
        JSONObject j=new JSONObject(report);
        if(!DiagnosticMode.validReport(j.optString("origem"),j.optInt("ordens_enviadas",-1)))throw new IOException("Relatório incompatível");
        byte[] bytes=report.getBytes(StandardCharsets.UTF_8);
        if(bytes.length>MAX)throw new IOException("Relatório acima do limite");
        AtomicFile f=file(c);FileOutputStream out=f.startWrite();
        try{out.write(bytes);f.finishWrite(out);}catch(Exception e){f.failWrite(out);throw e;}
    }
    static void saveLaunchFailure(Context c,String pkg,long limit,String reason,String error)throws Exception{
        if(!Labels.allowed(pkg)||!ProjectionChecks.validSessionLimit(limit))return;
        JSONObject j=new JSONObject();
        j.put("app","DT "+AppVersion.name()+" - IQ Option diagnóstico somente leitura");
        j.put("versao_instalada",AppVersion.name());j.put("codigo_versao_instalada",AppVersion.code());
        j.put("origem",DiagnosticMode.VISUAL_ORIGIN);j.put("modo_diagnostico","VISUAL_EXPERIMENTAL");
        j.put("inicio_sessao_utc",java.time.Instant.now().toString());j.put("pacote_alvo",pkg);
        j.put("android_api",android.os.Build.VERSION.SDK_INT);j.put("duracao_ms",0);j.put("limite_ms",limit);
        j.put("estado",reason);j.put("categoria_erro_inicializacao",error);j.put("capturas_validas",0);
        j.put("ordens_enviadas",0);j.put("conta_demo_confirmada",false);j.put("candles_ohlc_confirmados",false);
        JSONObject v=new JSONObject();v.put("metodo","MEDIA_PROJECTION_NAO_INICIADA");v.put("imagens_exportadas",0);
        v.put("ordens_enviadas",0);v.put("precos_confirmados",false);v.put("ohlc_confirmados",false);v.put("sessoes",new org.json.JSONArray());j.put("diagnostico_visual",v);
        save(c,j.toString(2));
    }
    static String describe(String report){
        if(report.isEmpty())return "Sem diagnóstico persistido.";
        try{JSONObject j=new JSONObject(report);String mode=j.has("comando_visual")?"comando visual de gráfico":DiagnosticMode.STRUCTURAL_ORIGIN.equals(j.optString("origem"))?"estrutural":"visual experimental";
            return "Último relatório salvo: "+mode+" • DT "+j.optString("versao_instalada","versão anterior")+" • "+j.optLong("duracao_ms")/1000.0+" s • "+j.optInt("capturas_validas")+" leituras"+
                "\nInício UTC: "+j.optString("inicio_sessao_utc","não registrado")+"\nEstado: "+j.optString("estado");
        }catch(Exception e){return "Relatório salvo não identificado.";}
    }
    static String read(Context c){
        try(InputStream in=file(c).openRead()){
            byte[] b=CandleCsv.bytes(in,MAX);
            String text=new String(b,StandardCharsets.UTF_8);
            JSONObject j=new JSONObject(text);
            return DiagnosticMode.validReport(j.optString("origem"),j.optInt("ordens_enviadas",-1))?text:"";
        }catch(Exception e){return "";}
    }
}
