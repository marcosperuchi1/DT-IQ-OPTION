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
        if(!"IQ_OPTION_JANELA_SELECIONADA_DIAGNOSTICO_VISUAL".equals(j.optString("origem"))||j.optInt("ordens_enviadas",-1)!=0)throw new IOException("Relatório incompatível");
        byte[] bytes=report.getBytes(StandardCharsets.UTF_8);
        if(bytes.length>MAX)throw new IOException("Relatório acima do limite");
        AtomicFile f=file(c);FileOutputStream out=f.startWrite();
        try{out.write(bytes);f.finishWrite(out);}catch(Exception e){f.failWrite(out);throw e;}
    }
    static String read(Context c){
        try(InputStream in=file(c).openRead()){
            byte[] b=CandleCsv.bytes(in,MAX);
            String text=new String(b,StandardCharsets.UTF_8);
            JSONObject j=new JSONObject(text);
            return "IQ_OPTION_JANELA_SELECIONADA_DIAGNOSTICO_VISUAL".equals(j.optString("origem"))&&j.optInt("ordens_enviadas",-1)==0?text:"";
        }catch(Exception e){return "";}
    }
}
