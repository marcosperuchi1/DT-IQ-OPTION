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
    static String describe(String report){
        if(report.isEmpty())return "Sem diagnóstico persistido.";
        try{JSONObject j=new JSONObject(report);String mode=DiagnosticMode.STRUCTURAL_ORIGIN.equals(j.optString("origem"))?"estrutural":"visual experimental";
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
