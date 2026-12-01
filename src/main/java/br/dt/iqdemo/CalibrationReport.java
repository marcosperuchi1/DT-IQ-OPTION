package br.dt.iqdemo;
import org.json.*;
final class CalibrationReport {
    static JSONObject grid(ChartCalibration.Grid g)throws JSONException{
        JSONObject j=new JSONObject();j.put("grade_candidata",g.valid);j.put("estado",g.reason);
        if(g.valid){
            j.put("passo_px_amostra",g.step);j.put("desvio_maximo_px",g.maxResidual);
            j.put("formas_alinhadas",g.slots.length);j.put("posicoes_estimadas_entre_primeira_e_ultima",g.slots[g.slots.length-1]+1);
            j.put("posicoes_ocupadas_indice_relativo",new JSONArray(g.slots));j.put("posicoes_ausentes_indice_relativo",new JSONArray(g.missing));
            j.put("posicoes_ausentes_estimadas",g.missing.length);
        }
        j.put("nota","Grade geométrica candidata, não sequência OHLC confirmada. Lacunas podem ser velas de corpo pequeno ou não detectadas. Não são preenchidas.");
        return j;
    }
    static JSONObject estimate(ChartPixels.Result r,ChartCalibration.Grid g,ChartCalibration.PriceScale p,ChartCalibration.TimeScale t,int y0,int ch)throws JSONException{
        if(!g.valid||r.bodies.size()!=g.slots.length||!t.compatible)throw new IllegalArgumentException("GRADE_OU_TEMPO_INCONSISTENTE");
        JSONObject j=new JSONObject();j.put("estado","ESTIMATIVA_VISUAL_NAO_VERIFICADA");
        j.put("metodo","Escala linear informada pelo usuário; coordenadas de pixels decodificados, duas âncoras de preço e duas de tempo. Sem OCR, sem data absoluta, sem confirmação de fechamento.");
        j.put("ancoras_y_px",new JSONArray(new double[]{p.yTop,p.yBottom}));j.put("ancoras_preco_declarado",new JSONArray(new double[]{p.high,p.low}));
        j.put("preco_por_pixel_imagem",p.perPixel);j.put("incerteza_geometrica_minima_indicativa",p.minimumUncertainty);
        j.put("nota_incerteza","Piso indicativo de resolução e posicionamento; erros de reconhecimento ou de âncoras podem ser muito maiores. Não é intervalo de confiança.");
        j.put("segundos_por_posicao_estimados",t.secondsPerSlot);j.put("intervalo_declarado_segundos",t.declared);j.put("erro_relativo_intervalo",t.error);
        j.put("intervalo_geometricamente_compativel",t.compatible);j.put("horarios_absolutos_confirmados",false);
        j.put("ohlc_confirmados",false);j.put("habilitado_para_backtest",false);
        JSONArray a=new JSONArray();
        for(int i=0;i<r.bodies.size();i++){
            double[] v=ChartCalibration.estimate(r.bodies.get(i),p,y0,ch,r.height);
            JSONObject b=new JSONObject();b.put("posicao_relativa",g.slots[i]);b.put("abertura_estimada",v[0]);b.put("maxima_estimada",v[1]);b.put("minima_estimada",v[2]);b.put("fechamento_geometrico_estimado",v[3]);
            b.put("corpo_pequeno_recuperado_candidato",r.bodies.get(i).small);b.put("candle_encerrado_confirmado",false);b.put("ultima_forma",i==r.bodies.size()-1);a.put(b);
        }
        j.put("formas_com_precos_estimados",a);return j;
    }
}
