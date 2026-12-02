package br.dt.iqdemo;
import java.util.*;
import java.math.BigDecimal;
import org.json.*;

/** Import only the prior local report, not arbitrary uploaded data. */
final class ProspectiveMigration {
    static ProspectiveScan.Stats oldStats(JSONObject j)throws JSONException{
        ProspectiveScan.Stats s=new ProspectiveScan.Stats();s.wins=j.getInt("vitorias");s.losses=j.getInt("derrotas");s.ties=j.getInt("empates");
        if(s.wins<0||s.losses<0||s.ties<0||(long)s.wins+s.losses+s.ties>240||s.n()!=j.getInt("n")||1955L*s.wins-2500L*s.losses-25L*s.ties!=j.getLong("resultado_teorico_centavos"))throw new IllegalArgumentException("Contagens antigas");
        return s;
    }
    static int asset(String s){int i=Arrays.asList(ProspectiveScan.SYMBOLS).indexOf(s);if(i<0)throw new IllegalArgumentException("Ativo");return i;}
    static int rule(String s){int k=Arrays.asList(ShortDemo.NAMES).indexOf(s);if(k<0)throw new IllegalArgumentException("Regra");return k;}
    static LearningMemory read(String old)throws JSONException{
        JSONObject j=new JSONObject(old);LearningMemory m=new LearningMemory();
        if(!"DT 0.11.1".equals(j.optString("app"))||!"0.11-prospective-v1".equals(j.optString("motor"))||!ShortDemo.VERSION.equals(j.optString("motor_sinais"))||!"ROBO_MULTIATIVO_PROSPECTIVO_LOCAL".equals(j.optString("tipo"))||j.getInt("ordens_corretora")!=0||j.getBoolean("execucao_real"))throw new IllegalArgumentException("Relatorio legado incompatível");
        JSONArray assets=j.getJSONArray("mercados");if(assets.length()!=ProspectiveScan.N)throw new IllegalArgumentException("Ativos");
        for(int i=0;i<assets.length();i++){
            JSONObject a=assets.getJSONObject(i);if(asset(a.getString("ativo"))!=i)throw new IllegalArgumentException("Ordem");
            long end=a.getLong("fim_historico_exclusivo_ms");JSONArray models=a.getJSONArray("modelos");if(models.length()!=StrategyLab.BASE)throw new IllegalArgumentException("Modelos");
            if(end==0)continue;
            String digest=a.getString("sha256_historico");if(end<0||end%60000!=0||!digest.matches("[a-f0-9]{64}"))throw new IllegalArgumentException("Base");
            m.baselineEnd[i]=end;m.baselineDigest[i]=digest;m.baseline[i]=ProspectiveScan.stats();
            for(int k=0;k<StrategyLab.BASE;k++){JSONObject model=models.getJSONObject(k);if(rule(model.getString("regra"))!=k)throw new IllegalArgumentException("Regra");m.baseline[i][k]=oldStats(model.getJSONObject("historico"));}
        }
        JSONArray rounds=j.getJSONArray("rodadas");if(rounds.length()>40)throw new IllegalArgumentException("Rodadas");
        long previous=0;
        for(int z=0;z<rounds.length();z++){
            JSONObject q=rounds.getJSONObject(z);long target=q.getLong("alvo_abertura_utc_ms"),decision=q.getLong("decisao_utc_ms"),persisted=q.optLong("primeira_persistencia_confirmada_utc_ms",0);
            if(target<=previous||target%60000!=0||q.getLong("fim_sinais_exclusivo_ms")!=target-60000||q.getLong("alvo_fechamento_utc_ms")!=target+60000||decision>=target)throw new IllegalArgumentException("Tempo antigo");
            previous=target;if(persisted==0)continue;
            if(persisted<decision||persisted+5000>=target)throw new IllegalArgumentException("Persistencia antiga");
            m.commit(target);
            String state=q.getString("estado");if(!state.equals("AVALIADO")&&!state.equals("SELECAO_SEM_RESULTADO"))continue;
            if(q.getLong("avaliado_utc_ms")<target+60000)throw new IllegalArgumentException("Resultado antes do alvo");
            m.resolve(target);
            Integer[] actual=new Integer[ProspectiveScan.N];JSONArray bars=q.getJSONArray("candles_alvo");
            for(int x=0;x<bars.length();x++){
                JSONObject b=bars.getJSONObject(x);int i=asset(b.getString("ativo"));if(actual[i]!=null||b.getLong("abertura_utc_ms")!=target)throw new IllegalArgumentException("Candle");
                BigDecimal o=CandleCsv.price(b.getString("open")),c=CandleCsv.price(b.getString("close")),h=CandleCsv.price(b.getString("high")),l=CandleCsv.price(b.getString("low"));
                if(h.compareTo(o)<0||h.compareTo(c)<0||l.compareTo(o)>0||l.compareTo(c)>0)throw new IllegalArgumentException("OHLC");
                actual[i]=Integer.signum(c.compareTo(o));
            }
            boolean[][] seen=new boolean[ProspectiveScan.N][StrategyLab.BASE];int selected=0;
            JSONArray cs=q.getJSONArray("candidatos");if(cs.length()>ProspectiveScan.N*StrategyLab.BASE)throw new IllegalArgumentException("Candidatos");
            for(int x=0;x<cs.length();x++){
                JSONObject c=cs.getJSONObject(x);int i=asset(c.getString("ativo")),k=rule(c.getString("regra")),d=c.getInt("direcao");boolean chosen=c.getBoolean("selecionado");
                if(seen[i][k]||Math.abs(d)!=1||m.baseline[i]==null||m.baselineEnd[i]>target)throw new IllegalArgumentException("Candidato");
                seen[i][k]=true;if(chosen&&++selected>1)throw new IllegalArgumentException("Selecao");
                if(c.isNull("resultado"))continue;
                int result=c.getInt("resultado");if(actual[i]==null||result!=actual[i]*d)throw new IllegalArgumentException("Resultado");
                m.histories[i][k].add(target,result,chosen);
            }
        }
        // Match the prior local report's per-model and selected counts before accepting migration.
        long chosenCount=0;
        for(int i=0;i<assets.length();i++){
            JSONObject a=assets.getJSONObject(i);JSONArray models=a.getJSONArray("modelos");ProspectiveScan.Stats chosen=new ProspectiveScan.Stats();
            for(int k=0;k<StrategyLab.BASE;k++){
                LearningMemory.History h=m.histories[i][k];
                ProspectiveScan.Stats expected=oldStats(models.getJSONObject(k).getJSONObject("prospectivo_paralelo"));
                if(!LearningMemory.counts(expected).equals(LearningMemory.counts(h.total)))throw new IllegalArgumentException("Divergencia prospectiva");
                chosen=ProspectiveScan.combined(chosen,h.selected);
            }
            if(!LearningMemory.counts(oldStats(a.getJSONObject("selecionadas"))).equals(LearningMemory.counts(chosen)))throw new IllegalArgumentException("Divergencia de selecao");
            chosenCount+=chosen.n();
        }
        if(chosenCount!=j.getInt("operacoes_liquidadas"))throw new IllegalArgumentException("Carteira antiga");
        m.origin="MIGRACAO_LOCAL_0.11.1";m.sessions=1;return LearningMemory.decode(m.encode());
    }
}
