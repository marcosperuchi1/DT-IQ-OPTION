package br.dt.iqdemo;
import java.util.*;
import java.math.BigDecimal;
import org.json.*;

/** Explicit, local recovery from independently reconstructed chronological evidence.
 * Never resets the memory or accepts a candidate that disagrees with the last durable 0.12 report.
 */
final class MemoryRecovery{
    static final class Verified{
        final String canonical; final LearningMemory memory;final boolean originalChecksumMatches;
        Verified(String c,LearningMemory m,boolean same){canonical=c;memory=m;originalChecksumMatches=same;}
    }
    static void check(boolean ok,String message){if(!ok)throw new IllegalArgumentException(message);}
    static void counts(JSONObject j,ProspectiveScan.Stats s)throws JSONException{
        check(j.getInt("n")==s.n()&&j.getInt("vitorias")==s.wins&&j.getInt("derrotas")==s.losses&&j.getInt("empates")==s.ties&&j.getLong("resultado_teorico_centavos")==s.net(),"Contagens do relatorio divergentes");
    }
    static Verified verify(String imported,String lastReport,String original)throws JSONException{
        JSONObject backup=new JSONObject(imported),last=new JSONObject(lastReport);
        check("DT_RECUPERACAO_MEMORIA_V1".equals(backup.getString("tipo"))&&LearningMemory.VERSION.equals(backup.getString("schema")),"Arquivo de recuperacao incompativel");
        check("DT 0.12.0".equals(last.getString("app"))&&"0.12-prospective-memory-v1".equals(last.getString("motor"))&&"ROBO_MULTIATIVO_PROSPECTIVO_LOCAL".equals(last.getString("tipo"))&&last.getInt("ordens_corretora")==0&&!last.getBoolean("execucao_real")&&!last.getBoolean("conta_conectada"),"Ultimo relatorio incompativel");
        check(backup.getString("ultimo_relatorio_id").equals(last.getString("id_sessao")),"Arquivo de outra sessao");
        String packed=backup.getString("memoria");
        check(packed.startsWith(CheckpointStorage.PREFIX),"Envelope ausente");
        String canonical=CheckpointStorage.unpack(packed);
        LearningMemory m=LearningMemory.decode(canonical);
        check(m.encode().equals(canonical)&&canonical.substring(0,64).equals(backup.getString("sha256_conteudo")),"Checksum da recuperacao");
        JSONObject learn=last.getJSONObject("aprendizado");
        check(LearningMemory.VERSION.equals(learn.getString("schema"))&&m.origin.equals(learn.getString("origem"))&&m.sessions==learn.getInt("sessoes_iniciadas")&&m.lastCommitted==learn.getLong("ultimo_alvo_comprometido_ms")&&m.lastResolved==learn.getLong("ultimo_alvo_resolvido_ms")&&m.observations()==learn.getLong("avaliacoes_acumuladas")&&m.selected()==learn.getLong("selecoes_acumuladas")&&m.observations()==backup.getLong("avaliacoes")&&m.selected()==backup.getLong("selecoes"),"Cabecalho da memoria divergente");
        // Latest-session outcomes must match the actual recorded OHLC and the restored time series.
        long sessionStart=last.getLong("inicio_utc_ms");
        JSONArray rounds=last.getJSONArray("rodadas");check(rounds.length()<=ProspectiveScan.MAX_ROUNDS,"Rodadas");
        ProspectiveScan.Stats[][] fresh=new ProspectiveScan.Stats[ProspectiveScan.N][];
        for(int i=0;i<ProspectiveScan.N;i++)fresh[i]=ProspectiveScan.stats();
        ProspectiveScan.Stats chosen=new ProspectiveScan.Stats();
        long prev=0,actualCommitted=0,actualResolved=0;
        for(int z=0;z<rounds.length();z++){
            JSONObject q=rounds.getJSONObject(z);long target=q.getLong("alvo_abertura_utc_ms"),persisted=q.optLong("primeira_persistencia_confirmada_utc_ms",0);
            check(target>prev&&target%60000==0&&target>=sessionStart&&q.getLong("fim_sinais_exclusivo_ms")==target-60000&&q.getLong("alvo_fechamento_utc_ms")==target+60000&&q.getLong("decisao_utc_ms")<target,"Cronologia do relatorio");prev=target;
            if(persisted!=0){check(persisted>=q.getLong("decisao_utc_ms")&&persisted+5000<target,"Decisao nao antecipada");actualCommitted=target;}
            boolean resolved="AVALIADO".equals(q.getString("estado"))||"SELECAO_SEM_RESULTADO".equals(q.getString("estado"));
            if(resolved){check(persisted!=0&&q.getLong("avaliado_utc_ms")>=target+60000,"Resultado antecipado");actualResolved=target;}
            Integer[] actual=new Integer[ProspectiveScan.N];
            JSONArray bars=q.getJSONArray("candles_alvo");
            for(int x=0;x<bars.length();x++){
                JSONObject bar=bars.getJSONObject(x);int i=ProspectiveMigration.asset(bar.getString("ativo"));
                check(actual[i]==null&&bar.getLong("abertura_utc_ms")==target,"Candle duplicado ou invalido");
                BigDecimal o=CandleCsv.price(bar.getString("open")),c=CandleCsv.price(bar.getString("close")),h=CandleCsv.price(bar.getString("high")),l=CandleCsv.price(bar.getString("low"));
                check(h.compareTo(o)>=0&&h.compareTo(c)>=0&&l.compareTo(o)<=0&&l.compareTo(c)<=0,"OHLC invalido");actual[i]=Integer.signum(c.compareTo(o));
            }
            boolean[][] seen=new boolean[ProspectiveScan.N][ProspectiveScan.K];int selected=0;
            JSONArray cs=q.getJSONArray("candidatos");check(cs.length()<=ProspectiveScan.N*ProspectiveScan.K,"Candidatos");
            for(int x=0;x<cs.length();x++){
                JSONObject c=cs.getJSONObject(x);int i=ProspectiveMigration.asset(c.getString("ativo")),k=Arrays.asList(StrategyLab.NAMES).indexOf(c.getString("regra")),d=c.getInt("direcao");
                check(k>=0&&Math.abs(d)==1&&!seen[i][k],"Candidato invalido");seen[i][k]=true;
                boolean pick=c.getBoolean("selecionado");if(pick)check(++selected<=1,"Selecao duplicada");
                if(c.isNull("resultado"))continue;
                int v=c.getInt("resultado");check(resolved&&actual[i]!=null&&v==actual[i]*d,"Resultado divergente do candle");
                boolean found=false;
                for(LearningMemory.Observation o:m.histories[i][k].recent)if(o.time==target){check(o.value==v,"Resultado divergente da memoria");found=true;}
                check(found,"Observacao ausente");fresh[i][k].add(v);if(pick)chosen.add(v);
            }
        }
        check(actualCommitted==m.lastCommitted&&actualResolved==m.lastResolved,"Ultimos alvos divergentes");
        counts(last.getJSONObject("resultado_carteira"),chosen);
        JSONArray assets=last.getJSONArray("mercados");check(assets.length()==ProspectiveScan.N,"Ativos");
        long sessionObservations=0;
        for(int i=0;i<ProspectiveScan.N;i++){
            JSONObject a=assets.getJSONObject(i);check(ProspectiveScan.SYMBOLS[i].equals(a.getString("ativo"))&&m.baseline[i]!=null&&m.baselineEnd[i]==a.getLong("fim_historico_exclusivo_ms")&&m.baselineDigest[i].equals(a.getString("sha256_historico")),"Base divergente");
            JSONArray models=a.getJSONArray("modelos");check(models.length()==ProspectiveScan.K,"Modelos");
            for(int k=0;k<ProspectiveScan.K;k++){
                JSONObject model=models.getJSONObject(k);check(StrategyLab.NAMES[k].equals(model.getString("regra")),"Regra divergente");
                LearningMemory.History hist=m.histories[i][k];
                check(hist.total.n()==hist.recent.size(),"Recuperacao exige sequencia completa");
                counts(model.getJSONObject("memoria_prospectiva_total"),hist.total);
                counts(model.getJSONObject("memoria_recente"),hist.window());
                counts(model.getJSONObject("selecionadas_acumuladas"),hist.selected);
                counts(model.getJSONObject("prospectivo_paralelo"),fresh[i][k]);
                ProspectiveScan.Stats recentSession=new ProspectiveScan.Stats();
                for(LearningMemory.Observation o:hist.recent)if(o.time>=sessionStart)recentSession.add(o.value);
                check(LearningMemory.counts(recentSession).equals(LearningMemory.counts(fresh[i][k])),"Sequencia recente divergente");
                if(k<StrategyLab.BASE)counts(model.getJSONObject("historico"),m.baseline[i][k]);
                else{
                    counts(model.getJSONObject("triagem"),hist.screen());
                    counts(model.getJSONObject("validacao_posterior"),hist.validation());
                    check(StrategyLab.gate(hist).state.equals(model.getString("estado_laboratorio")),"Estado do laboratorio");
                }
                sessionObservations+=fresh[i][k].n();
            }
        }
        check(m.observations()-sessionObservations==learn.getLong("avaliacoes_antes_sessao")&&m.selected()-chosen.n()==learn.getLong("selecoes_antes_sessao"),"Totais anteriores divergentes");
        boolean match=original!=null&&original.length()>=64&&original.substring(0,64).equals(canonical.substring(0,64));
        return new Verified(canonical,m,match);
    }
}
