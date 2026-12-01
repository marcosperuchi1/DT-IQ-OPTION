package br.dt.iqdemo;
import java.util.*;
import org.json.*;

final class StrategyReport {
    private StrategyReport(){}
    static Object ratio(int a,int b){return b==0?JSONObject.NULL:(double)a/b;}
    static JSONArray counts(int[] a){JSONArray j=new JSONArray();for(int n:a)j.put(n);return j;}
    static JSONArray amounts(double[] a)throws JSONException{JSONArray j=new JSONArray();for(double n:a)j.put(StrategyEngine.money(n));return j;}
    static JSONObject make(CandleCsv.Series series,StrategyEngine.Study study,StrategyEngine.Config cfg,String symbol,String mode,boolean synthetic)throws JSONException{
        JSONObject j=new JSONObject();
        j.put("app","DT 0.5 - Strategy Engine offline");j.put("motor",StrategyEngine.VERSION);
        j.put("origem",synthetic?"EXEMPLO_SINTETICO":"CSV_EXTERNO_NAO_VERIFICADO");j.put("ativo_declarado",symbol);j.put("modalidade_declarada",mode);
        j.put("dados_corretora_verificados",false);j.put("conta_demo_confirmada",false);j.put("ordens_enviadas",0);
        j.put("candles",series.rows.size());j.put("intervalo_segundos",series.seconds);j.put("lacunas",series.gapCount);
        j.put("inicio_utc",series.rows.get(0).time.toString());j.put("inicio_avaliacao_utc",series.rows.get(study.split).time.toString());j.put("fim_utc",series.rows.get(series.rows.size()-1).time.toString());
        j.put("candles_referencia",study.split);j.put("candles_avaliacao",series.rows.size()-study.split);
        j.put("nota","Pesquisa hipotética. Não representa operações da IQ Option nem prova rentabilidade. Parâmetros fixos, sem otimização. Avaliação cronológica 30% final não é teste prospectivo independente; repetir escolhas pode superajustar. Resultados não recomendam estratégias.");
        JSONObject c=new JSONObject();c.put("capital_virtual_inicial_por_cenario",StrategyEngine.INITIAL);c.put("stake_base",StrategyEngine.BASE);c.put("stake_maximo",StrategyEngine.STAKE_CAP);c.put("exposicao_linear_fixa",StrategyEngine.LINEAR_NOTIONAL);
        c.put("payout_hipotetico",cfg.payout);c.put("taxa_por_stake",cfg.fee);c.put("custo_linear_ida_volta_bps",cfg.bps);
        c.put("limite_drawdown_no_fechamento",StrategyEngine.DD_LIMIT);c.put("aquecimento_por_segmento",StrategyEngine.WARMUP);c.put("minimo_operacoes_ranking",StrategyEngine.MIN_TRADES);c.put("gales_maximos",2);
        c.put("execucao","Sinal no fechamento de t; entrada na abertura de t+1, saída no fechamento de t+1. Uma posição por vez. Lacunas não são negociadas; indicadores e ciclo reiniciam.");
        c.put("linear","Variação direcional do preço vezes exposição fixa, custo em bps; perda bruta limitada à exposição por hipótese. Sem modelagem intrabar, margem, financiamento, slippage adicional ou liquidação real.");
        c.put("pagamento","Acerto: stake*payout; erro: -stake; empate: devolução; taxa sobre stake em todos os casos. Resultado líquido determina estágio. G1/G2 calculados para recuperar perdas líquidas anteriores mais lucro-base hipotético. Próximo sinal elegível, não entrada imediata; limite excedido interrompe cenário. Ciclos fixos também são rastreados para comparação.");
        c.put("risco","Cada cenário e fase reinicia capital e ciclos; limite de drawdown observado apenas no fechamento, pode ser ultrapassado no último negócio. Sem execução real.");
        j.put("premissas",c);
        JSONArray definitions=new JSONArray();
        String[] rules={"Cruzamento EMA 9/21","RSI Wilder 14 cruza 30 para cima ou 70 para baixo","Cruzamento MACD EMA12-26 e sinal EMA9","Fechamento retorna para dentro da banda de 20 períodos, 2 desvios-padrão","Fechamento supera máxima/mínima das 20 barras anteriores mais filtro de 0,1 ATR14 anterior","Momentum 5 cruza +/- ATR14 na direção da EMA21"};
        for(int i=0;i<rules.length;i++){JSONObject d=new JSONObject();d.put("id",StrategyEngine.NAMES[i]);d.put("regra",rules[i]);definitions.put(d);}j.put("estrategias",definitions);
        JSONArray runs=new JSONArray();for(StrategyEngine.Run r:study.runs){
            JSONObject x=new JSONObject();x.put("estrategia",r.strategy);x.put("modelo",r.policy);x.put("fase",r.phase);x.put("sinais",r.signals);x.put("operacoes",r.trades);
            x.put("acertos_liquidos",r.wins);x.put("perdas_liquidas",r.losses);x.put("empates_liquidos",r.ties);x.put("taxa_acerto_liquido",ratio(r.wins,r.trades));
            x.put("saldo_virtual_final",r.equity);x.put("lucro_liquido",r.net());x.put("retorno_liquido",r.net()/StrategyEngine.INITIAL);x.put("drawdown_max_fechamento",r.maxDD);
            x.put("soma_ganhos_liquidos",StrategyEngine.money(r.grossWins));x.put("soma_perdas_liquidas_abs",StrategyEngine.money(r.grossLosses));x.put("profit_factor_liquido",r.grossLosses==0?JSONObject.NULL:r.grossWins/r.grossLosses);
            x.put("custos_modelados",StrategyEngine.money(r.costs));x.put("exposicao_maxima",r.maxStake);x.put("exposicao_acumulada",StrategyEngine.money(r.totalStake));x.put("max_perdas_seguidas",r.maxLossStreak);
            x.put("apos_uma_ou_mais_perdas_n",r.afterLoss);x.put("apos_uma_ou_mais_perdas_acertos",r.winAfterLoss);x.put("p_acerto_apos_perda",ratio(r.winAfterLoss,r.afterLoss));
            x.put("apos_duas_ou_mais_perdas_n",r.afterTwoLoss);x.put("apos_duas_ou_mais_perdas_acertos",r.winAfterTwoLoss);x.put("p_acerto_apos_duas_perdas",ratio(r.winAfterTwoLoss,r.afterTwoLoss));
            x.put("sinais_pulados_lacuna",r.skippedGap);x.put("sinais_pulados_risco",r.skippedRisk);x.put("encerramento",r.stop);x.put("amostra_minima_ranking",r.sufficient());
            if(!"LINEAR_FIXO".equals(r.policy)){
                x.put("g0_g1_g2_operacoes",counts(r.stageTrades));x.put("g0_g1_g2_acertos",counts(r.stageWins));x.put("g0_g1_g2_perdas",counts(r.stageLosses));x.put("g0_g1_g2_empates",counts(r.stageTies));x.put("g0_g1_g2_liquido",amounts(r.stageNet));
                x.put("ciclos_positivos",r.cyclesWon);x.put("ciclos_negativos",r.cyclesLost);x.put("ciclos_neutros",r.cyclesNeutral);x.put("ciclos_incompletos",r.cyclesInterrupted);
            }
            JSONArray sample=new JSONArray();for(StrategyEngine.Trade t:r.samples){
                JSONObject q=new JSONObject();q.put("sinal_utc",series.rows.get(t.index-1).time.toString());q.put("entrada_utc",series.rows.get(t.index).time.toString());q.put("direcao",t.direction>0?"ALTA":"BAIXA");q.put("estagio",t.stage);q.put("exposicao_virtual",t.stake);q.put("abertura",t.entry);q.put("fechamento",t.exit);q.put("liquido",t.net);q.put("custo",StrategyEngine.money(t.cost));q.put("saldo",t.equity);sample.put(q);
            }
            x.put("primeiras_operacoes_amostra",sample);x.put("operacoes_amostra_omitidas",r.trades-r.samples.size());
            JSONArray equity=new JSONArray();for(double v:r.curve)equity.put(v);x.put("curva_saldo_por_operacao",equity);runs.put(x);
        }j.put("cenarios",runs);
        JSONArray ranking=new JSONArray();
        for(String policy:StrategyEngine.POLICIES){
            List<StrategyEngine.Run> sorted=rank(study,policy);JSONArray rows=new JSONArray();
            for(StrategyEngine.Run r:sorted){JSONObject x=new JSONObject();x.put("estrategia",r.strategy);x.put("liquido",r.net());x.put("operacoes",r.trades);x.put("drawdown",r.maxDD);rows.put(x);}
            JSONObject group=new JSONObject();group.put("modelo",policy);group.put("criterio","30% final, >=30 operações, lucro líquido decrescente. Descritivo, não valida vantagem.");group.put("ranking",rows);ranking.put(group);
        }j.put("rankings_descritivos",ranking);
        return j;
    }
    static List<StrategyEngine.Run> rank(StrategyEngine.Study s,String policy){
        List<StrategyEngine.Run> rows=new ArrayList<>();for(StrategyEngine.Run r:s.runs)if(r.policy.equals(policy)&&r.phase.equals("AVALIACAO_30")&&r.sufficient())rows.add(r);
        rows.sort((a,b)->{int c=Double.compare(b.net(),a.net());return c==0?a.strategy.compareTo(b.strategy):c;});return rows;
    }
    static String summary(StrategyEngine.Study s,boolean synthetic){
        StringBuilder b=new StringBuilder(synthetic?"TESTE SINTÉTICO - NÃO É MERCADO REAL\n":"CSV EXTERNO - ORIGEM NÃO VERIFICADA\n");
        b.append("Referência: ").append(s.split).append(" candles | Avaliação: ").append(s.indicators.n-s.split).append("\n");
        b.append("Cada cenário inicia com 1.000 unidades virtuais.\nResultados dos 30% finais; * = menos de 30 operações.\n");
        for(String p:StrategyEngine.POLICIES){
            b.append("\n").append(p).append("\n");
            List<StrategyEngine.Run> rows=new ArrayList<>();for(StrategyEngine.Run r:s.runs)if(r.policy.equals(p)&&r.phase.equals("AVALIACAO_30"))rows.add(r);
            rows.sort((a,z)->Double.compare(z.net(),a.net()));
            for(StrategyEngine.Run r:rows)b.append(String.format(Locale.ROOT,"%s: %+.2f | %d op%s | DD %.1f%%\n",r.strategy,r.net(),r.trades,r.sufficient()?"":"*",r.maxDD*100));
            if(rank(s,p).isEmpty())b.append("Sem ranking elegível por tamanho de amostra.\n");
        }
        b.append("\nComparação de recuperação: consulte estágios, custos, ciclos e probabilidades condicionais no JSON. Resultados não são recomendações.");
        return b.toString();
    }
}
