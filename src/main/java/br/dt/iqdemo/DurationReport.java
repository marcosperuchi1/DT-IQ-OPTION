package br.dt.iqdemo;
import java.util.*;
import org.json.*;

/** Compact structured audit: raw candle archive once, signal and expiry matrix once per round. */
final class DurationReport {
    static JSONObject build(DurationResearch d)throws JSONException{
        DurationResearch.Memory m=d.memory;
        JSONArray horizons=new JSONArray(),names=new JSONArray(),models=new JSONArray(),bars=new JSONArray(),trials=new JSONArray();
        for(int k=0;k<DurationResearch.K;k++)names.put(ContextResearch.name(k));
        for(int h=0;h<DurationResearch.H;h++)
            horizons.put(new JSONObject().put("minutos",DurationResearch.MINUTES[h]).put("emitidos_acumulados",m.issued[h]).put("avaliados_acumulados",m.resolved[h]).put("sem_dados_acumulados",m.missing[h]).put("censurados_acumulados",m.censored[h]).put("pendentes",m.pending(h)).put("emitidos_sessao",m.issued[h]-d.beforeIssued[h]).put("avaliados_sessao",m.resolved[h]-d.beforeResolved[h]).put("sem_dados_sessao",m.missing[h]-d.beforeMissing[h]).put("censurados_sessao",m.censored[h]-d.beforeCensored[h]));
        for(Map.Entry<Integer,DurationResearch.Pair> e:m.records.entrySet()){
            int k=e.getKey();DurationResearch.Pair v=e.getValue();
            models.put(new JSONArray().put(DurationResearch.horizon(k)).put(DurationResearch.asset(k)).put(DurationResearch.rule(k)).put(DurationResearch.regime(k)).put(v.last).put(v.result.wins).put(v.result.losses).put(v.result.ties).put(v.m1.wins).put(v.m1.losses).put(v.m1.ties));
        }
        for(int a=0;a<DurationResearch.A;a++)for(DurationResearch.Bar x:d.archive.get(a).values()){
            CandleCsv.Candle b=x.candle;
            bars.put(new JSONArray().put(a).put(b.time.toEpochMilli()).put(b.o.toPlainString()).put(b.h.toPlainString()).put(b.l.toPlainString()).put(b.c.toPlainString()).put(x.traded).put(x.observed));
        }
        for(DurationResearch.Trial t:d.trials){
            JSONArray signals=new JSONArray(),codes=new JSONArray(),times=new JSONArray();
            for(DurationResearch.Signal s:t.signals)signals.put(new JSONArray().put(s.asset).put(s.rule).put(s.direction).put(s.regime));
            for(int h=0;h<DurationResearch.H;h++){
                JSONArray row=new JSONArray(),clock=new JSONArray();
                for(int a=0;a<DurationResearch.A;a++){row.put(t.codes[h][a]);clock.put(t.assessedAt[h][a]==0?JSONObject.NULL:t.assessedAt[h][a]);}
                codes.put(row);times.put(clock);
            }
            trials.put(new JSONObject().put("entrada_ms",t.target).put("decisao_ms",t.decision).put("persistida_ms",t.persistedAt).put("sinais",signals).put("direcoes_realizadas_por_prazo_ativo",codes).put("avaliado_utc_ms_por_prazo_ativo",times));
        }
        JSONArray assets=new JSONArray();for(String s:ProspectiveScan.SYMBOLS)assets.put(s);
        JSONArray regimes=new JSONArray();for(String s:MarketContext.NAMES)regimes.put(s);regimes.put("DESCONHECIDO");
        return new JSONObject().put("schema",DurationResearch.VERSION).put("modo","SOMBRA_SEM_SELECAO")
            .put("grafico_minutos",1).put("combinacoes",DurationResearch.H*DurationResearch.A*DurationResearch.K).put("inicio_apos_alvo_legado_ms",m.since)
            .put("nota","Sinais M1 identicos, entrada teorica na abertura do alvo futuro; saida no fechamento da vela com abertura entrada+(prazo-1) minutos. M1 pareado somente nos mesmos sinais avaliados. Sem aproximar, sem preencher dados ausentes, sem misturar memoria antiga. Candles fechados disponiveis na sessao, primeira observacao congelada; endpoint sem negocios ou ausente na primeira consulta elegivel fica sem dados. Encerramento/interrupcao censura pendencias, nao retoma depois. Prazos sobrepostos, resultados correlacionados, sem carteira ou ordens. Payout hipotetico 80%/72% pode ser calculado por V*2000-D*2500 ou V*1800-D*2500 centavos; nao somar como saldo.")
            .put("ativos",assets).put("regras",names).put("contextos",regimes).put("prazos",horizons)
            .put("colunas_memoria",new JSONArray(Arrays.asList("indice_prazo","indice_ativo","indice_regra","indice_contexto","ultimo_alvo_ms","v","d","e","v_m1_pareado","d_m1_pareado","e_m1_pareado")))
            .put("memoria_por_contexto",models)
            .put("colunas_candles",new JSONArray(Arrays.asList("indice_ativo","abertura_ms","open","high","low","close","negociado","observado_ms")))
            .put("candles_m1_sessao",bars).put("colunas_sinais",new JSONArray(Arrays.asList("indice_ativo","indice_regra","direcao","indice_contexto")))
            .put("legenda_direcoes","-1=queda,0=igual,1=alta (multiplicar pela direcao do sinal),2=sem dados,3=pendente,4=censurado,5=sem sinal")
            .put("rodadas",trials);
    }
}
