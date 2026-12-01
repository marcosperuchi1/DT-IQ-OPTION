package br.dt.iqdemo;

import android.content.Context;
import android.util.AtomicFile;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import org.json.*;

/** Atomic private storage per symbol. Corrupt or incompatible data fails closed. */
final class M1Store {
    static final int KEEP=100;
    final AtomicFile file;
    final M1Ledger ledger;
    JSONArray history=new JSONArray();
    String report="";
    M1Store(Context c,String symbol)throws Exception{
        ledger=new M1Ledger(symbol);
        file=new AtomicFile(new File(c.getFilesDir(),"m1_wallet_v1_"+symbol+".json"));
        if(!file.getBaseFile().exists()&&!new File(file.getBaseFile().getPath()+".bak").exists())return;
        JSONObject state=new JSONObject(new String(file.readFully(),StandardCharsets.UTF_8));
        if(state.getInt("schema")!=M1Ledger.SCHEMA||!symbol.equals(state.getString("symbol"))
            ||!ShortDemo.VERSION.equals(state.getString("signals")))throw new IOException("Histórico incompatível");
        ledger.next=state.getLong("next");ledger.batches=state.getLong("batches");
        ledger.minutes=state.getLong("minutes");ledger.gaps=state.getLong("gaps");
        if(ledger.next<=0||ledger.next%60000!=0||ledger.batches<=0||ledger.minutes<=0||ledger.gaps<0)
            throw new IOException("Histórico inválido");
        JSONArray a=state.getJSONArray("books");
        if(a.length()!=24)throw new IOException("Carteiras inválidas");
        for(int s=0;s<8;s++)for(int g=0;g<3;g++){
            JSONObject j=a.getJSONObject(s*3+g);
            if(j.getInt("s")!=s||j.getInt("g")!=g)throw new IOException("Ordem das carteiras inválida");
            RecentM1.Trial t=ledger.books[s][g];DemoJournal.Study b=t.book;
            b.balance=j.getInt("balance");b.peak=j.getInt("peak");b.drawdown=j.getInt("dd");
            b.win=j.getInt("win");b.loss=j.getInt("loss");b.tie=j.getInt("tie");b.blocked=j.getInt("blocked");
            b.step=j.getInt("step");b.maxRisk=j.getInt("maxRisk");b.processed=j.getInt("processed");
            b.stopped=j.getBoolean("stopped");t.costs=j.getInt("costs");
            if(b.balance<DemoJournal.INITIAL-DemoJournal.LIMIT||b.peak<b.balance||b.peak<DemoJournal.INITIAL
                ||b.drawdown<0||b.drawdown>DemoJournal.LIMIT||b.peak-b.balance>b.drawdown
                ||b.win<0||b.loss<0||b.tie<0||b.blocked<0||b.step<0||b.step>g
                ||b.processed!=b.win+b.loss+b.tie||b.processed<0||b.maxRisk<0||t.costs<0)
                throw new IOException("Carteira inválida");
        }
        if(state.has("research"))restoreResearch(state.getJSONObject("research"));
        history=state.getJSONArray("history");
        if(history.length()==0||history.length()>KEEP)throw new IOException("Histórico inválido");
        report=state.getString("latest_report");
        if(!new JSONObject(report).getString("ativo").equals(symbol))throw new IOException("Relatório incompatível");
    }
    private static JSONObject stats(M1Research.Stats s)throws JSONException{
        return new JSONObject().put("win",s.win).put("loss",s.loss).put("tie",s.tie);
    }
    private static void readStats(JSONObject j,M1Research.Stats s)throws JSONException{
        s.win=j.getLong("win");s.loss=j.getLong("loss");s.tie=j.getLong("tie");
    }
    private JSONObject rawResearch()throws JSONException{
        M1Research r=ledger.research;
        JSONArray a=new JSONArray();
        for(int s=0;s<8;s++)a.put(stats(r.rules[s]).put("id",s).put("selected",r.selections[s]).put("recent_v2",r.recent[s].toString()));
        return new JSONObject().put("version",M1Research.VERSION).put("first",r.first).put("end",r.end)
            .put("candles",r.candles).put("noSignal",r.noSignal).put("noEligible",r.noEligible)
            .put("rules",a).put("picked",stats(r.picked));
    }
    private void restoreResearch(JSONObject j)throws Exception{
        M1Research r=ledger.research;
        if(!M1Research.VERSION.equals(j.getString("version")))throw new IOException("Pesquisa adaptativa incompatível");
        r.first=j.getLong("first");r.end=j.getLong("end");r.candles=j.getLong("candles");
        r.noSignal=j.getLong("noSignal");r.noEligible=j.getLong("noEligible");
        JSONArray a=j.getJSONArray("rules");
        if(a.length()!=8)throw new IOException("Regras adaptativas inválidas");
        for(int s=0;s<8;s++){
            JSONObject row=a.getJSONObject(s);
            if(row.getInt("id")!=s)throw new IOException("Ordem adaptativa inválida");
            readStats(row,r.rules[s]);r.selections[s]=row.getLong("selected");
            if(row.has("recent_v2")){
                String seq=row.getString("recent_v2");
                if(seq.length()>M1Research.RECENT_LIMIT||!seq.matches("[WLT]*"))throw new IOException("Janela recente inválida");
                r.recent[s].append(seq);
            }
        }
        readStats(j.getJSONObject("picked"),r.picked);r.validate(ledger.minutes,ledger.next);
    }
    JSONObject researchReport()throws JSONException{
        M1Research r=ledger.research;JSONArray a=new JSONArray();
        for(int s=0;s<8;s++){
            M1Research.Stats t=r.rules[s];
            a.put(new JSONObject().put("estrategia",ShortDemo.NAMES[s]).put("sinais_resolvidos",t.n())
                .put("vitorias",t.win).put("derrotas",t.loss).put("empates",t.tie)
                .put("taxa_acerto_pct",t.n()==0?JSONObject.NULL:100.0*t.win/t.n())
                .put("resultado_descritivo_sem_limite_usd",t.net()/100.0)
                .put("score_nominal_pct",100*t.score()).put("elegivel_heuristica",t.eligible())
                .put("selecoes_historicas",r.selections[s])
                .put("motivo_classificacao",t.reason())
                .put("ultimos_ate_100_sinais_desde_v0100",recentReport(r.recentStats(s))));
        }
        return new JSONObject().put("versao",M1Research.VERSION)
            .put("inicio_utc",r.first==0?JSONObject.NULL:Instant.ofEpochMilli(r.first).toString())
            .put("fim_exclusivo_utc",r.end==0?JSONObject.NULL:Instant.ofEpochMilli(r.end).toString())
            .put("candles_novos_desde_atualizacao",r.candles).put("candles_sem_sinal",r.noSignal)
            .put("candles_com_sinal_sem_regra_elegivel",r.noEligible)
            .put("minimo_sinais_por_regra",M1Research.MIN_SIGNALS)
            .put("ponto_equilibrio_pct",100*M1Research.BREAK_EVEN)
            .put("regras",a)
            .put("janela_recente_nota","Observações novas desde 0.10.0, até 100 sinais resolvidos por regra (não 100 minutos). Não importa nem reclassifica histórico anterior. Janela apenas descritiva; a seleção retrospectiva acumulada permanece inalterada.")
            .put("selecao_historica_sem_execucao",new JSONObject().put("n",r.picked.n())
                .put("vitorias",r.picked.win).put("derrotas",r.picked.loss).put("empates",r.picked.tie)
                .put("resultado_descritivo_sem_limite_usd",r.picked.net()/100.0))
            .put("nota","Pesquisa retrospectiva em ordem cronológica, separada das carteiras com limite de risco. Sem reprocessar candles anteriores à atualização. Classificação usa resultados de sinais já encerrados; seleção de no máximo uma regra por candle antes de incorporar seu resultado. Mínimo de 50 sinais, resultado descritivo positivo e score nominal de Wilson acima do equilíbrio; heurística conservadora, não intervalo de confiança validado para séries dependentes. Todos os sinais são observados inclusive das carteiras interrompidas; não autoriza reativação. Resultado descritivo sem limite não é saldo nem ordem. Regras fixas, sem otimização automática de parâmetros, sem dados ao vivo.");
    }
    private static JSONObject recentReport(M1Research.Stats t)throws JSONException{
        return new JSONObject().put("sinais_resolvidos",t.n()).put("vitorias",t.win).put("derrotas",t.loss).put("empates",t.tie)
            .put("taxa_acerto_pct",t.n()==0?JSONObject.NULL:100.0*t.win/t.n())
            .put("resultado_descritivo_sem_limite_usd",t.net()/100.0);
    }
    private static JSONObject trace(M1Ledger.Change x)throws JSONException{
        JSONArray rows=new JSONArray();
        for(int[] row:x.evidence){
            JSONArray data=new JSONArray();for(int v:row)data.put(v);rows.put(data);
        }
        return new JSONObject().put("versao","replay-trace-v1").put("inicio_utc",Instant.ofEpochMilli(x.start).toString())
            .put("intervalo_segundos",60)
            .put("colunas","resultado_candle,regra_selecionada_ordinal_0_a_7_ou_menos1,8_sinais_ordem_ShortDemo,3_operacoes_G0_G1_G2,3_bloqueios_G0_G1_G2,3_variacoes_saldo_centavos_G0_G1_G2")
            .put("linhas",rows)
            .put("nota","Trilha retrospectiva somente dos candles novos deste lote. Sem registro prospectivo. Variações somam carteiras independentes; não constituem saldo único.");
    }
    private static JSONObject batchReport(M1Ledger.Change x)throws JSONException{
        JSONArray a=new JSONArray();
        for(int g=0;g<3;g++)a.put(new JSONObject().put("modelo","G"+g)
            .put("novas_operacoes_virtuais",x.ops[g]).put("bloqueios_risco",x.blocks[g])
            .put("vitorias",x.wins[g]).put("derrotas",x.losses[g]).put("empates",x.ties[g]));
        return new JSONObject().put("candles_novos",x.count).put("candles_sem_sinal",x.noSignal)
            .put("sinais_por_regra",x.signals).put("modelos",a);
    }
    private JSONArray rawBooks()throws JSONException{
        JSONArray a=new JSONArray();
        for(int s=0;s<8;s++)for(int g=0;g<3;g++){
            RecentM1.Trial t=ledger.books[s][g];DemoJournal.Study b=t.book;
            a.put(new JSONObject().put("s",s).put("g",g).put("balance",b.balance).put("peak",b.peak)
                .put("dd",b.drawdown).put("win",b.win).put("loss",b.loss).put("tie",b.tie)
                .put("blocked",b.blocked).put("step",b.step).put("maxRisk",b.maxRisk)
                .put("processed",b.processed).put("stopped",b.stopped).put("costs",t.costs));
        }return a;
    }
    JSONArray wallets()throws JSONException{
        JSONArray a=new JSONArray();
        for(int s=0;s<8;s++)for(int g=0;g<3;g++){
            RecentM1.Trial t=ledger.books[s][g];DemoJournal.Study b=t.book;
            a.put(new JSONObject().put("estrategia",ShortDemo.NAMES[s]).put("modelo","G"+g)
                .put("saldo_virtual_usd",b.balance/100.0).put("resultado_usd",(b.balance-DemoJournal.INITIAL)/100.0)
                .put("drawdown_maximo_usd",b.drawdown/100.0).put("operacoes",b.processed)
                .put("vitorias",b.win).put("derrotas",b.loss).put("empates",b.tie)
                .put("taxa_acerto_pct",b.processed==0?JSONObject.NULL:100.0*b.win/b.processed)
                .put("custos_usd",t.costs/100.0).put("bloqueios_risco",b.blocked).put("interrompida",b.stopped));
        }return a;
    }
    void record(RecentM1.Result r,M1Ledger.Change x,JSONObject full)throws Exception{
        if(x.count<=0)return;
        JSONObject entry=new JSONObject().put("inicio_utc",Instant.ofEpochMilli(x.start).toString())
            .put("fim_exclusivo_utc",Instant.ofEpochMilli(x.end).toString())
            .put("candles_novos",x.count).put("candles_duplicados_ignorados",x.skipped)
            .put("minutos_sem_cobertura",x.gap).put("sha256_csv",r.data.digest)
            .put("carteiras_apos_lote",wallets()).put("diagnostico_lote",batchReport(x)).put("trilha_replay",trace(x));
        if(full.has("coleta_automatica"))entry.put("coleta_automatica",full.getJSONObject("coleta_automatica"));
        JSONArray newer=new JSONArray();
        for(int i=Math.max(0,history.length()-KEEP+1);i<history.length();i++)newer.put(history.getJSONObject(i));
        newer.put(entry);
        full.put("app","DT 0.10.1 - Pesquisa M1")
            .put("diagnostico_lote",batchReport(x)).put("pesquisa_adaptativa_replay",researchReport())
            .put("carteiras_persistentes",wallets()).put("capital_virtual_inicial_por_carteira_usd",10000)
            .put("limite_perda_e_drawdown_acumulado_usd",200)
            .put("lotes_acumulados",ledger.batches).put("candles_unicos_avaliados",ledger.minutes)
            .put("minutos_sem_cobertura_acumulados",ledger.gaps).put("ultimo_lote_persistido",entry)
            .put("historico_resumido_ultimos_100_lotes",newer)
            .put("nota_persistencia","Carteiras independentes por ativo, regra e modelo. Saldo virtual contínuo; candles sobrepostos ignorados. Lacunas registradas, sem preenchimento; etapa hipotética G1/G2 zerada após lacuna. Limite de perda e drawdown acumulado por carteira, sem reinício automático. Histórico: últimos 100 resumos e relatório completo mais recente. Comparação e janelas acima continuam sendo replay descritivo reiniciado. Pesquisa adaptativa experimental separada a partir dos candles novos; não altera carteiras, sem ordens.");
        String nextReport=full.toString(2);
        JSONObject state=new JSONObject().put("schema",M1Ledger.SCHEMA).put("symbol",ledger.symbol)
            .put("signals",ShortDemo.VERSION).put("next",ledger.next).put("batches",ledger.batches)
            .put("minutes",ledger.minutes).put("gaps",ledger.gaps).put("books",rawBooks())
            .put("history",newer).put("research",rawResearch()).put("latest_report",nextReport);
        FileOutputStream out=null;
        try{
            out=file.startWrite();
            out.write(state.toString().getBytes(StandardCharsets.UTF_8));
            out.getFD().sync();
            file.finishWrite(out);out=null;
            // Verify persisted bytes before reporting success.
            JSONObject check=new JSONObject(new String(file.readFully(),StandardCharsets.UTF_8));
            if(check.getLong("next")!=ledger.next||!nextReport.equals(check.getString("latest_report")))
                throw new IOException("Verificação do arquivo falhou");
        }catch(Exception e){if(out!=null)file.failWrite(out);throw e;}
        history=newer;report=nextReport;
    }
}
