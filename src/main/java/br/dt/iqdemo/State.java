package br.dt.iqdemo;

import android.os.SystemClock;
import org.json.*;
import java.util.*;

final class State {
    static boolean connected;
    static long until, began;
    static String target="", modality="Não informada", lastAccount=Vision.UNKNOWN;
    static int snapshots,missing,visibleNodes,ignoredSensitive,privateScreens,limitedFrames,
            demoFrames,realFrames,ambiguousFrames,unknownFrames,discardedInventory,discardedSamples;
    static String status="Ainda não iniciado";
    static final int MAX_ITEMS=300,MAX_SAMPLES=60,MAX_VALUES=16;
    static LinkedHashMap<String,JSONObject> inventory=new LinkedHashMap<>();
    static LinkedHashMap<String,JSONObject> found=new LinkedHashMap<>();
    static JSONArray samples=new JSONArray();
    static TreeMap<String,Integer> valueCounts=new TreeMap<>();

    static synchronized void start(String pkg,String selectedMode){
        if(!Labels.allowed(pkg)||!connected)throw new IllegalStateException("Serviço ou aplicativo indisponível");
        reset();target=pkg;
        modality=Arrays.asList("Digital","Blitz","Forex","Commodities","Perpétuo").contains(selectedMode)?selectedMode:"Não informada";
        began=SystemClock.elapsedRealtime();until=began+45000L;status="Observação autorizada por até 45 segundos";
    }
    private static void reset(){
        until=began=0;target="";modality="Não informada";lastAccount=Vision.UNKNOWN;
        snapshots=missing=visibleNodes=ignoredSensitive=privateScreens=limitedFrames=0;
        demoFrames=realFrames=ambiguousFrames=unknownFrames=discardedInventory=discardedSamples=0;
        inventory.clear();found.clear();samples=new JSONArray();valueCounts.clear();
    }
    static synchronized boolean active(){
        if(until>0&&SystemClock.elapsedRealtime()>=until){until=0;status="Janela de observação encerrada";}
        return connected&&until>0;
    }
    static synchronized void stop(String why){until=0;status=why;}
    static synchronized void stopIfActive(String why){if(active())stop(why);}
    static synchronized void clear(){reset();status="Relatório apagado";}
    static synchronized void frame(String account, int nodes, int sensitive, boolean truncated,
            LinkedHashMap<String,JSONObject> structure,LinkedHashMap<String,JSONObject> candidates,
            LinkedHashMap<String,JSONObject> values) throws JSONException {
        if(!active())return;
        snapshots++;visibleNodes=Math.max(visibleNodes,nodes);ignoredSensitive+=sensitive;
        if(truncated)limitedFrames++;
        lastAccount=account;
        if(Vision.REAL.equals(account)){realFrames++;stop("Indicação de conta real: observação interrompida");return;}
        if(Vision.CONFLICT.equals(account)){ambiguousFrames++;stop("Indícios conflitantes de conta: observação interrompida");return;}
        if(Vision.DEMO.equals(account))demoFrames++;else unknownFrames++;
        for(Map.Entry<String,JSONObject> e:structure.entrySet()){
            JSONObject old=inventory.get(e.getKey());
            if(old!=null){old.put("capturas_presente",old.optInt("capturas_presente")+1);}
            else if(inventory.size()<MAX_ITEMS){e.getValue().put("capturas_presente",1);inventory.put(e.getKey(),e.getValue());}
            else discardedInventory++;
        }
        for(Map.Entry<String,JSONObject> e:candidates.entrySet()){
            if(!found.containsKey(e.getKey())&&found.size()<MAX_ITEMS)found.put(e.getKey(),e.getValue());
        }
        if(Vision.DEMO.equals(account)&&!truncated&&!values.isEmpty()){
            if(samples.length()>=MAX_SAMPLES){discardedSamples++;return;}
            JSONArray list=new JSONArray();int k=0;
            for(JSONObject v:values.values()){
                if(k++>=MAX_VALUES){discardedSamples++;continue;}
                list.put(v);
                String role=v.getString("campo");
                valueCounts.put(role,valueCounts.getOrDefault(role,0)+1);
            }
            JSONObject sample=new JSONObject();
            sample.put("captura",snapshots);
            sample.put("ms_desde_inicio",SystemClock.elapsedRealtime()-began);
            sample.put("tipo_conta",Vision.DEMO);
            sample.put("campos",list);samples.put(sample);
        }
    }
    static synchronized String summary(){
        active();
        return "Capturas válidas: "+snapshots+" | elementos distintos: "+inventory.size()
                +"\nIndicação de prática: "+demoFrames+" | indefinidas: "+unknownFrames
                +"\nCampos de mercado reconhecidos: "+valueCounts.size()
                +"\nConta demo confirmada: NÃO | Ordens: 0";
    }
    static synchronized String report(){
        active();
        JSONObject j=new JSONObject();
        try{
            j.put("app","DT Demo Android 0.2 - Market Vision somente leitura");
            j.put("pacote_alvo",target);j.put("android_api",android.os.Build.VERSION.SDK_INT);
            j.put("estado",status);j.put("servico_conectado",connected);
            j.put("modalidade_declarada_usuario",modality);
            j.put("capturas_validas",snapshots);j.put("capturas_sem_raiz_alvo",missing);
            j.put("max_nos_visiveis",visibleNodes);j.put("nos_sensiveis_ignorados",ignoredSensitive);
            j.put("telas_sensiveis_bloqueadas",privateScreens);j.put("capturas_truncadas",limitedFrames);
            j.put("conta_demo_confirmada",false);j.put("ordens_enviadas",0);
            JSONObject a=new JSONObject();
            a.put("campo_observado","balanceType");a.put("ultima_indicacao",lastAccount);
            a.put("pratica_candidata",demoFrames);a.put("real_indicada",realFrames);
            a.put("ambigua",ambiguousFrames);a.put("nao_identificada",unknownFrames);
            a.put("nota","Heurística de rótulo visível, não autenticação. Nenhuma autorização de ordens.");
            j.put("evidencia_tipo_conta",a);
            j.put("nota","Somente leitura. Sem saldo, credenciais, texto bruto, imagens, coordenadas ou cliques. Campos de mercado são candidatos; dados ausentes não são estimados.");
            j.put("inventario_excedentes",discardedInventory);j.put("amostras_ou_campos_excedentes",discardedSamples);
            JSONArray c=new JSONArray();for(JSONObject n:found.values())c.put(n);j.put("controles_candidatos",c);
            JSONArray inv=new JSONArray();for(JSONObject n:inventory.values())inv.put(n);j.put("inventario_estrutura",inv);
            JSONObject counts=new JSONObject();for(Map.Entry<String,Integer> e:valueCounts.entrySet())counts.put(e.getKey(),e.getValue());
            j.put("contagem_valores_candidatos",counts);
            j.put("amostras_mercado",samples);
            j.put("candles_ohlc_confirmados",false);
            j.put("nota_ohlc","Campos OHLC isolados não confirmam um candle completo. Horários de expiração podem ser contagem ou hora exibida.");
            return j.toString(2);
        }catch(JSONException e){return "Erro ao gerar relatório";}
    }
}
