package br.dt.iqdemo;
import org.json.*;
import java.util.*;

final class ScannerReport{
    static JSONObject make(MultiScanner.Study s)throws JSONException{
        JSONObject j=new JSONObject();
        j.put("app","DT 0.7 - Multi Market Scanner");j.put("motor",MultiScanner.VERSION);
        j.put("origem",s.markets.get(0).synthetic?"EXEMPLO_SINTETICO":"CSV_EXTERNO_NAO_VERIFICADO");
        j.put("cotacoes_iq_option_verificadas",false);j.put("conta_demo_confirmada",false);j.put("ordens_enviadas",0);j.put("tempo_real",false);
        j.put("nota","Replay offline de modelos hipotéticos, não contratos reais. Não recomenda entradas. Dados sintéticos não demonstram rentabilidade. Reutilização da avaliação e dependência entre estratégias podem gerar superajuste.");
        j.put("calibracao_barras",s.split);j.put("avaliacao_barras",s.end-s.split);j.put("intervalo_segundos",s.seconds);
        j.put("duracao_historica_segundos",(s.end-s.split)*s.seconds);
        j.put("inicio_avaliacao_utc",s.markets.get(0).series.rows.get(s.split).time.toString());j.put("fim_avaliacao_utc",s.markets.get(0).series.rows.get(s.end-1).time.plusSeconds(s.seconds).toString());
        j.put("capital_virtual_inicial",MultiScanner.INITIAL);j.put("exposicao_base_por_operacao",MultiScanner.RISK);j.put("limite_drawdown_global",MultiScanner.DD);
        j.put("criterio","Seis sinais fixos V0.5 por série. Pontuação = média líquida por entrada de 5 unidades menos 2 erros-padrão descritivos, não intervalo de confiança. Mínimo 60 sinais e 15 por metade na referência 70%, ambas as metades positivas. Pontuações congeladas antes da avaliação. Conflitos de direção no mesmo mercado excluídos. Escolhe um candidato por instante, ou nenhum. Empates por chave. Entrada na abertura seguinte e saída no fechamento; barra de um mesmo intervalo em todas as séries.");
        j.put("limite_modelos","Blitz/Binárias: proxy de pagamento fixo por direção, empate devolve menos custo. Forex/Commodities/Criptomoedas/Ações/Índices/ETFs: proxy linear sem alavancagem, com custo ida-volta, perda bruta limitada à exposição por hipótese. Sem spread observado, execução real, financiamento ou liquidação. Digital e Perpétuos bloqueados. G0/G1/G2 permanece apenas no laboratório separado.");
        JSONArray markets=new JSONArray();
        for(MultiScanner.Market m:s.markets){
            JSONObject x=new JSONObject();x.put("ativo_declarado",m.asset);x.put("modalidade_declarada",m.mode);x.put("candles",m.series.rows.size());x.put("modelo",MultiScanner.fixed(m.mode)?"PAGAMENTO_HIPOTETICO":"LINEAR_HIPOTETICO");
            x.put("payout_hipotetico",m.cfg.payout);x.put("taxa_stake",m.cfg.fee);x.put("custo_linear_bps",m.cfg.bps);markets.put(x);
        }j.put("mercados",markets);
        JSONArray scores=new JSONArray();int eligible=0;
        for(MultiScanner.Score score:s.scores){
            JSONObject x=new JSONObject();x.put("mercado",score.market.key());x.put("estrategia",StrategyEngine.NAMES[score.strategy]);
            x.put("n_referencia",score.n);x.put("n_primeira_metade",score.n1);x.put("n_segunda_metade",score.n2);x.put("acertos_liquidos",score.wins);
            x.put("liquido_primeira_metade",StrategyEngine.money(score.sum1));x.put("liquido_segunda_metade",StrategyEngine.money(score.sum2));
            x.put("media_liquida",score.mean);x.put("pontuacao_descritiva",score.score);x.put("elegivel",score.eligible);if(score.eligible)eligible++;scores.put(x);
        }j.put("candidatos_referencia",scores);j.put("candidatos_elegiveis",eligible);
        JSONArray entries=new JSONArray();for(MultiScanner.Entry e:s.entries){
            JSONObject x=new JSONObject();x.put("mercado",e.market);x.put("estrategia",e.strategy);x.put("sinal_disponivel_utc",e.signalTime);x.put("entrada_utc",e.entryTime);x.put("saida_utc",e.exitTime);
            x.put("direcao_simulada",e.direction>0?"ALTA":"BAIXA");x.put("pontuacao_referencia",e.score);x.put("liquido_virtual",e.net);x.put("saldo_virtual",e.balance);entries.put(x);
        }j.put("operacoes_simuladas",entries);j.put("total_operacoes_simuladas",s.entries.size());j.put("sem_entrada",s.skipped);j.put("bloqueios_apos_limite",s.stoppedSteps);
        j.put("acertos_liquidos",s.wins);j.put("perdas_liquidas",s.losses);j.put("empates_liquidos",s.ties);
        j.put("saldo_virtual_final",s.equity);j.put("liquido_virtual",StrategyEngine.money(s.equity-MultiScanner.INITIAL));j.put("drawdown_global",s.dd);j.put("encerramento",s.stop);
        return j;
    }
    static String summary(MultiScanner.Study s){
        int eligible=0;for(MultiScanner.Score score:s.scores)if(score.eligible)eligible++;
        StringBuilder b=new StringBuilder(s.markets.get(0).synthetic?"EXEMPLO FICTÍCIO — não é mercado real\n":"DADOS EXTERNOS — origem não verificada\n");
        b.append("Mercados: ").append(s.markets.size()).append(" | Candidatos: ").append(s.scores.size()).append(" | Elegíveis na referência: ").append(eligible).append('\n');
        b.append("Sessão histórica: ").append((s.end-s.split)*s.seconds).append(" segundos\n");
        b.append("Entradas virtuais: ").append(s.entries.size()).append(" | Sem entrada: ").append(s.skipped).append(" | Bloqueios: ").append(s.stoppedSteps).append('\n');
        b.append(String.format(Locale.ROOT,"Capital final virtual: %.4f | Líquido: %+.4f | DD: %.2f%%\n",s.equity,s.equity-MultiScanner.INITIAL,s.dd*100));
        b.append("Encerramento: ").append(s.stop).append("\n");
        TreeMap<String,Integer> counts=new TreeMap<>();for(MultiScanner.Entry e:s.entries)counts.put(e.market,counts.getOrDefault(e.market,0)+1);
        for(MultiScanner.Market m:s.markets)b.append(m.key()).append(": ").append(counts.getOrDefault(m.key(),0)).append(" entradas virtuais\n");
        b.append("Digital e Perpétuos: aguardam dados de contrato. Nenhuma ordem na corretora.");
        return b.toString();
    }
}
