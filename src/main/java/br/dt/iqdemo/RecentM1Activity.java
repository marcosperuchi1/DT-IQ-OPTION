package br.dt.iqdemo;

import android.app.*;
import android.content.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.time.Instant;
import java.util.*;
import org.json.*;

public final class RecentM1Activity extends Activity{
    private final Handler h=new Handler(Looper.getMainLooper());
    private Spinner symbol;
    private Button start,cancel,share,history,details,updates,iqVisual;
    private TextView status,summary;
    private ProgressBar progress;
    private Thread worker;
    private int generation;
    private String report="";
    private M1Store current;
    private final CheckBox[] autoAssets=new CheckBox[3];
    private Spinner autoDuration;
    private Button autoStart,shareAll;
    private TextView autoStatus;
    private M1AutoSession auto;
    private int activeAutoAsset=-1;
    private String lastAutoSummary="";
    private boolean resumed;
    private final Runnable autoTicker=new Runnable(){
        @Override public void run(){
            M1AutoSession session=auto;
            if(session==null)return;
            long now=SystemClock.elapsedRealtime();
            if(session.expired(now)){finishAuto("Duração encerrada");return;}
            renderAuto();
            if(worker==null&&session.beginRound(now))autoNext();
            if(auto==session)h.postDelayed(this,1000);
        }
    };
    private int dp(int n){return (int)(n*getResources().getDisplayMetrics().density+.5f);}
    private TextView text(LinearLayout p,String s,int size){TextView v=new TextView(this);v.setText(s);v.setTextSize(size);v.setPadding(0,dp(7),0,dp(7));p.addView(v);return v;}
    private Spinner spinner(LinearLayout p,String[] items){Spinner v=new Spinner(this);ArrayAdapter<String> a=new ArrayAdapter<>(this,android.R.layout.simple_spinner_item,items);a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);v.setAdapter(a);p.addView(v);return v;}
    private Button button(LinearLayout p,String s,View.OnClickListener listener){Button b=new Button(this);b.setAllCaps(false);b.setText(s);b.setMinHeight(dp(48));b.setOnClickListener(listener);p.addView(b);return b;}
    @Override public void onCreate(Bundle saved){
        super.onCreate(saved);
        ScrollView sc=new ScrollView(this);LinearLayout p=new LinearLayout(this);p.setOrientation(LinearLayout.VERTICAL);p.setPadding(dp(20),dp(48),dp(20),dp(28));sc.addView(p);
        text(p,"DT "+AppVersion.display(),28);
        text(p,"Versão lida diretamente do Android • "+getPackageName(),13);
        updates=button(p,"Baixar versão mais recente (navegador)",v->openRelease());
        text(p,"Prioridade IQ Option • multiativo • M1 / 1H",20);
        button(p,"IQ Option — inventário e leitura M1/1H",v->{if(worker==null&&auto==null)startActivity(new Intent(this,IqVisualActivity.class));});
        text(p,"Mapear os ativos visíveis na conta de prática e observar o gráfico do mercado escolhido em M1/1H. Sem preços de outra fonte nesse fluxo.",14);
        text(p,"Robô multiativo • prospectivo",20);
        button(p,"Pesquisa Contextual M1 (6 ativos / 8 vencimentos)",v->{if(worker==null&&auto==null)startActivity(new Intent(this,ProspectiveActivity.class));});
        button(p,"Pesquisa multitemporal (M5 / M15 / M30)",v->{if(worker==null&&auto==null)startActivity(new Intent(this,FrameStudyActivity.class));});
        text(p,"IQ Option • testes DEMO assistidos",18);
        button(p,"Bancada DEMO — registrar entrada e resultado",v->{if(worker==null&&auto==null)startActivity(new Intent(this,DemoTicketActivity.class));});
        iqVisual=button(p,"Diagnosticar conta de prática IQ Option",v->{if(worker==null&&auto==null)startActivity(new Intent(this,IqVisualActivity.class));});
        text(p,"Laboratório Binance • histórico separado (não usado no estudo IQ Option)",18);
        button(p,"Simulação M1 ETH — laboratório Binance separado",v->{if(worker==null&&auto==null){State.stopIfActive("Simulacao M1 local");startActivity(new Intent(this,FocusedM1Activity.class));}});
        text(p,"Simulação histórica local. Sem conexão à corretora, cliques externos ou ordens. Fonte: candles públicos Binance Spot.",14);
        text(p,"Pesquisa automática M1",20);
        LinearLayout choices=new LinearLayout(this);choices.setOrientation(LinearLayout.HORIZONTAL);p.addView(choices);
        for(int i=0;i<autoAssets.length;i++){
            CheckBox c=new CheckBox(this);c.setText(RecentM1.SYMBOLS[i].replace("USDT",""));c.setChecked(true);
            choices.addView(c,new LinearLayout.LayoutParams(0,ViewGroup.LayoutParams.WRAP_CONTENT,1));autoAssets[i]=c;
        }
        text(p,"Duração da coleta com o DT aberto",14);
        autoDuration=spinner(p,new String[]{"5 minutos","15 minutos","30 minutos","60 minutos"});autoDuration.setSelection(1);
        autoStart=button(p,"Iniciar pesquisa automática",v->confirmAuto());
        autoStatus=text(p,"Coleta automática parada.",14);
        text(p,"Pesquisa manual / ativo exibido",18);symbol=spinner(p,RecentM1.SYMBOLS);
        text(p,"Replay M1 em blocos de 5 minutos • até 240 candles por pesquisa • apenas candles novos afetam o saldo",14);
        start=button(p,"Pesquisar candles recentes",v->confirm());
        cancel=button(p,"Parar pesquisa / sessão automática",v->cancel("Pesquisa interrompida pelo usuário"));cancel.setEnabled(false);
        progress=new ProgressBar(this);p.addView(progress);progress.setVisibility(View.GONE);
        status=text(p,"Pronto.",15);
        share=button(p,"Exportar último relatório do ativo",v->share());
        shareAll=button(p,"Exportar diagnóstico dos 3 ativos",v->confirmShareAll());
        history=button(p,"Histórico de pesquisas",v->showHistory());
        details=button(p,"Comparar modelos e pesquisa adaptativa",v->showDetails());
        text(p,"Carteiras G0 • saldo persistente",20);
        summary=text(p,"Carregando histórico...",15);
        text(p,"Cada estratégia e modelo começa com US$ 10.000 fictícios. Limite acumulado de perda e drawdown de US$ 200 por carteira. Candles repetidos não alteram o saldo. Payout e custo são hipóteses. Não somar carteiras, nem interpretar como rendimento real.",14);
        setContentView(sc);
        symbol.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener(){
            public void onItemSelected(android.widget.AdapterView<?> parent,View view,int position,long id){if(worker==null&&auto==null)loadSelected();}
            public void onNothingSelected(android.widget.AdapterView<?> parent){}
        });
        lastAutoSummary=getSharedPreferences("dt_auto_v1",MODE_PRIVATE).getString("last_session","");
        if(!lastAutoSummary.isEmpty()){
            try{
                JSONObject previous=new JSONObject(lastAutoSummary);
                autoStatus.setText("Última sessão: "+previous.optString("motivo")+" | "+previous.optInt("ciclos_iniciados")+" ciclos. Consulte o diagnóstico dos 3 ativos.");
            }catch(JSONException ignored){lastAutoSummary="";}
        }
        loadSelected();
    }
    private void openRelease(){
        if(worker!=null||auto!=null)return;
        final String base="https://github.com/marcosperuchi1/DT-IQ-OPTION/releases/latest";
        new AlertDialog.Builder(this).setTitle("Atualizações do DT")
            .setMessage("Versão instalada: "+AppVersion.display()+". O navegador abrirá a distribuição oficial no GitHub. Confira a versão publicada e instale sobre o DT existente, sem desinstalá-lo, para preservar os históricos. O Android solicitará confirmação da instalação.")
            .setPositiveButton("Abrir versão publicada",(d,w)->openReleaseUrl(base))
            .setNegativeButton("Cancelar",null).show();
    }
    private void openReleaseUrl(String url){
        try{startActivity(new Intent(Intent.ACTION_VIEW,android.net.Uri.parse(url)));}
        catch(ActivityNotFoundException|SecurityException e){
            new AlertDialog.Builder(this).setTitle("Navegador indisponível")
                .setMessage(url).setPositiveButton("Fechar",null).show();
        }
    }
    private String selected(){return RecentM1.SYMBOLS[symbol.getSelectedItemPosition()];}
    private void loadSelected(){
        current=null;report="";
        try{
            current=new M1Store(this,selected());report=current.report;
            summary.setText(overview(current,false));status.setText(current.ledger.batches==0?"Pronto para primeira pesquisa deste ativo.":"Histórico local restaurado.\n"+lastBatch(current));
        }catch(Exception e){summary.setText("Histórico indisponível. Nenhum saldo foi reiniciado.");status.setText("Falha ao carregar histórico; pesquisa bloqueada para preservar os dados.");}
        setBusy(false);
    }
    private static String overview(M1Store data,boolean all){
        M1Ledger l=data.ledger;StringBuilder b=new StringBuilder();
        b.append(l.symbol).append(" | ").append(l.batches).append(" lotes | ").append(l.minutes).append(" candles únicos\n");
        if(l.next>0)b.append("Último fim UTC: ").append(Instant.ofEpochMilli(l.next)).append("\n");
        b.append("Minutos sem cobertura: ").append(l.gaps).append("\n");
        for(int s=0;s<8;s++){
            b.append("\n").append(ShortDemo.NAMES[s]).append("\n");
            for(int g=0;g<(all?3:1);g++){
                DemoJournal.Study w=l.books[s][g].book;
                b.append("G").append(g).append(" ").append(usd(w.balance)).append(" | resultado ").append(usd(w.balance-DemoJournal.INITIAL))
                .append("\n").append(w.processed).append(" ops | ").append(w.win).append("V/").append(w.loss).append("D/").append(w.tie).append("E")
                .append(" | DD ").append(usd(w.drawdown)).append(w.stopped?" | LIMITE ATINGIDO":"").append("\n");
            }
        }return b.toString();
    }
    private void dialog(String title,String body){
        ScrollView sc=new ScrollView(this);TextView t=new TextView(this);t.setText(body);t.setTextSize(15);t.setPadding(dp(20),dp(12),dp(20),dp(12));sc.addView(t);
        new AlertDialog.Builder(this).setTitle(title).setView(sc).setPositiveButton("Fechar",null).show();
    }
    private static String batchText(JSONObject d){
        if(d==null)return "Diagnóstico detalhado disponível nos lotes novos da versão 0.9.7.";
        StringBuilder b=new StringBuilder();
        b.append("Candles novos: ").append(d.optInt("candles_novos"))
            .append(" | sem sinal: ").append(d.optInt("candles_sem_sinal"))
            .append("\nSinais por regra: ").append(d.optInt("sinais_por_regra"));
        JSONArray a=d.optJSONArray("modelos");
        if(a!=null)for(int g=0;g<a.length();g++){
            JSONObject m=a.optJSONObject(g);if(m==null)continue;
            b.append("\n").append(m.optString("modelo")).append(": ").append(m.optInt("novas_operacoes_virtuais"))
                .append(" ops virtuais | ").append(m.optInt("bloqueios_risco")).append(" bloqueios");
        }return b.toString();
    }
    private static String lastBatch(M1Store s){
        if(s.history.length()==0)return "";
        JSONObject j=s.history.optJSONObject(s.history.length()-1);
        return j==null?"":batchText(j.optJSONObject("diagnostico_lote"));
    }
    private static String researchText(M1Research r){
        StringBuilder b=new StringBuilder("\nPESQUISA ADAPTATIVA EXPERIMENTAL\n");
        b.append(r.candles).append(" candles inéditos desde a atualização; ").append(r.picked.n())
            .append(" seleções históricas sem execução.\n");
        b.append("Aquecimento: mínimo de 50 sinais por regra, resultado positivo e score nominal acima de 56,12%. A janela recente é apenas descritiva. Escolha retrospectiva usa resultados anteriores. Sem alteração das carteiras, nem ordens.\n");
        for(int s=0;s<8;s++){
            M1Research.Stats t=r.rules[s];
            b.append("\n").append(ShortDemo.NAMES[s]).append(": ").append(t.n()).append(" sinais | ")
                .append(t.win).append("V/").append(t.loss).append("D/").append(t.tie).append("E")
                .append(" | ").append(t.eligible()?"heurística elegível":t.n()<M1Research.MIN_SIGNALS?"coletando amostra":"heurística não atingida")
                .append(" | seleções: ").append(r.selections[s]);
            M1Research.Stats recent=r.recentStats(s);
            b.append("\n  Desde 0.10.0, últimos até 100 sinais: ").append(recent.n()).append(" | ")
                .append(recent.win).append("V/").append(recent.loss).append("D/").append(recent.tie).append("E")
                .append(" | ").append(usd(recent.net())).append(" descritivos, não saldo");
            b.append("\n  Filtro acumulado: ").append(t.reason().replace('_',' '))
                .append(" | score nominal ").append(String.format(Locale.ROOT,"%.1f%%",100*t.score()));
        }
        b.append("\nResultado descritivo das seleções (sem limite, não é saldo): ").append(usd(r.picked.net()))
            .append("\nA avaliação não prova rentabilidade futura.");
        return b.toString();
    }
    private void showDetails(){if(current!=null)dialog("Comparação e pesquisa",researchText(current.ledger.research)+"\n\nCARTEIRAS VIRTUAIS\n"+overview(current,true)+"\nG1/G2 são cenários contrafactuais. Nenhuma execução na corretora.");}
    private void showHistory(){
        if(current==null)return;StringBuilder b=new StringBuilder("Últimos 100 lotes resumidos por ativo. O relatório mais recente contém os detalhes.\n");
        for(int i=current.history.length()-1;i>=0;i--){
            JSONObject j=current.history.optJSONObject(i);if(j==null)continue;
            b.append("\n").append(j.optString("inicio_utc")).append(" até ").append(j.optString("fim_exclusivo_utc"))
                .append("\nNovos: ").append(j.optInt("candles_novos")).append(" | repetidos: ").append(j.optInt("candles_duplicados_ignorados"))
                .append(" | lacuna: ").append(j.optLong("minutos_sem_cobertura")).append(" min\n")
                .append(batchText(j.optJSONObject("diagnostico_lote"))).append("\n");
        }
        if(current.history.length()==0)b.append("\nNenhuma pesquisa registrada.");
        dialog("Histórico de "+selected(),b.toString());
    }
    private void confirm(){
        if(worker!=null||auto!=null||current==null||!resumed)return;
        final String s=selected();final int m=5;
        new AlertDialog.Builder(this).setTitle("Consultar dados públicos?")
            .setMessage("O DT fará duas consultas HTTPS ao domínio público data-api.binance.vision: horário da fonte e 600 candles M1 de "+s+". A fonte recebe a conexão de rede e o símbolo, mas não recebe saldo, histórico, credenciais ou dados da IQ Option. As operações serão apenas simulações locais.")
            .setNegativeButton("Cancelar",null).setPositiveButton("Baixar e pesquisar",(d,w)->runStudy(s,m)).show();
    }
    private void setBusy(boolean busy){
        boolean locked=busy||auto!=null;
        iqVisual.setEnabled(!locked);updates.setEnabled(!locked);start.setEnabled(!locked&&current!=null);symbol.setEnabled(!locked);cancel.setEnabled(locked);
        autoStart.setEnabled(!locked);autoDuration.setEnabled(!locked);
        for(CheckBox c:autoAssets)c.setEnabled(!locked);
        share.setEnabled(!locked&&!report.isEmpty());shareAll.setEnabled(!locked);
        history.setEnabled(!locked&&current!=null);details.setEnabled(!locked&&current!=null);
        progress.setVisibility(busy?View.VISIBLE:View.GONE);
    }
    private void confirmAuto(){
        if(worker!=null||auto!=null||!resumed)return;
        final boolean[] enabled=new boolean[3];StringBuilder names=new StringBuilder();
        for(int i=0;i<enabled.length;i++){
            enabled[i]=autoAssets[i].isChecked();
            if(enabled[i]){if(names.length()>0)names.append(", ");names.append(RecentM1.SYMBOLS[i]);}
        }
        if(names.length()==0){autoStatus.setText("Selecione pelo menos um ativo.");return;}
        final int minutes=M1AutoSession.DURATIONS[autoDuration.getSelectedItemPosition()];
        new AlertDialog.Builder(this).setTitle("Iniciar coleta automática?")
            .setMessage("Ativos: "+names+". Duração: "+minutes+" min. Consultas públicas HTTPS à Binance aproximadamente a cada minuto, sequenciais. O primeiro ciclo pode recuperar candles anteriores ainda não avaliados. O DT mantém a tela ligada e para ao sair da tela, ao cancelar ou ao terminar o prazo. Em caso de limite de requisições, a sessão será interrompida. Somente replay de candles fechados; nenhum acesso à conta ou ordem na corretora.")
            .setNegativeButton("Cancelar",null).setPositiveButton("Iniciar",(d,w)->startAuto(minutes,enabled)).show();
    }
    private void startAuto(int minutes,boolean[] enabled){
        if(!resumed||worker!=null||auto!=null)return;
        auto=new M1AutoSession(SystemClock.elapsedRealtime(),System.currentTimeMillis(),minutes,enabled);
        activeAutoAsset=-1;
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        status.setText("Coleta automática em execução. A carteira exibida será atualizada quando o ativo correspondente for pesquisado.");
        setBusy(false);renderAuto();h.post(autoTicker);
    }
    private void renderAuto(){
        M1AutoSession s=auto;if(s==null)return;
        long remaining=Math.max(0,(s.deadline-SystemClock.elapsedRealtime()+999)/1000);
        StringBuilder b=new StringBuilder(String.format(Locale.ROOT,"Tempo restante: %02d:%02d",remaining/60,remaining%60));
        b.append(" | ciclos iniciados: ").append(s.rounds);
        if(activeAutoAsset>=0)b.append("\nConsultando ").append(RecentM1.SYMBOLS[activeAutoAsset]);
        else b.append("\nAguardando próximo ciclo");
        for(int i=0;i<3;i++)if(s.enabled[i]){
            M1AutoSession.Counts c=s.counts[i];
            b.append("\n").append(RecentM1.SYMBOLS[i]).append(": ").append(c.candles).append(" novos (").append(c.prior.candles).append(" anteriores / ").append(c.during.candles).append(" durante) | ").append(c.signals).append(" sinais | G0 ").append(c.ops[0]).append(" ops | ").append(c.errors).append(" erros");
        }
        autoStatus.setText(b.toString());
    }
    private void autoNext(){
        M1AutoSession s=auto;if(s==null||worker!=null)return;
        long now=SystemClock.elapsedRealtime();
        if(s.expired(now)){finishAuto("Duração encerrada");return;}
        int index=s.takeNext(now);
        if(index<0){activeAutoAsset=-1;setBusy(false);renderAuto();return;}
        activeAutoAsset=index;renderAuto();
        runBatch(RecentM1.SYMBOLS[index],5,index,s);
    }
    private static JSONObject cohortJson(M1AutoSession.Counts.Cohort c)throws JSONException{
        JSONArray modes=new JSONArray();
        for(int g=0;g<3;g++)modes.put(new JSONObject().put("modelo","G"+g).put("operacoes_virtuais",c.ops[g])
            .put("bloqueios_risco",c.blocks[g]).put("variacao_somada_carteiras_usd",c.net[g]/100.0));
        return new JSONObject().put("candles",c.candles).put("sinais_por_regra",c.signals)
            .put("candles_sem_sinal",c.noSignal).put("modelos",modes);
    }
    private static JSONObject sessionJson(M1AutoSession s)throws JSONException{
        JSONArray list=new JSONArray();
        for(int i=0;i<3;i++)if(s.enabled[i]){
            M1AutoSession.Counts c=s.counts[i];JSONArray modes=new JSONArray();
            for(int g=0;g<3;g++)modes.put(new JSONObject().put("modelo","G"+g)
                .put("operacoes_virtuais",c.ops[g]).put("bloqueios_risco",c.blocks[g]));
            list.put(new JSONObject().put("ativo",RecentM1.SYMBOLS[i]).put("consultas_iniciadas",c.attempts)
                .put("lotes_salvos",c.saved).put("consultas_sem_novos_candles",c.empty)
                .put("erros",c.errors).put("consultas_interrompidas",c.interrupted)
                .put("candles_novos",c.candles).put("candles_sem_sinal",c.noSignal)
                .put("sinais_por_regra",c.signals).put("minutos_sem_cobertura",c.gaps).put("modelos",modes)
                .put("candles_abertos_antes_da_sessao",cohortJson(c.prior))
                .put("candles_abertos_durante_sessao",cohortJson(c.during)));
        }
        return new JSONObject().put("id",s.id).put("inicio_utc",Instant.ofEpochMilli(s.startedUtc).toString())
            .put("fim_utc",Instant.ofEpochMilli(s.endedUtc).toString()).put("duracao_configurada_minutos",s.duration)
            .put("duracao_decorrida_segundos",Math.max(0,(s.ended-s.started)/1000))
            .put("ciclos_iniciados",s.rounds).put("motivo",s.reason).put("ativos",list)
            .put("nota","Contagens desta sessão de coleta, não duração do replay. Coortes separadas pelo início UTC do candle em relação ao início UTC da sessão (candle já aberto antes do início pertence à coorte anterior). Ambas são retrospectivas. Variações somam carteiras independentes. Sessão só com tela ativa; sem ordens, sem garantia de captura de todos os minutos.");
    }
    private void finishAuto(String reason){
        M1AutoSession s=auto;if(s==null)return;
        h.removeCallbacks(autoTicker);
        if(worker!=null&&activeAutoAsset>=0)s.counts[activeAutoAsset].interrupted++;
        ++generation;Thread t=worker;worker=null;if(t!=null)t.interrupt();
        s.finish(SystemClock.elapsedRealtime(),System.currentTimeMillis(),reason);
        auto=null;activeAutoAsset=-1;
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        StringBuilder b=new StringBuilder("Sessão encerrada: ").append(reason).append("\nCiclos iniciados: ").append(s.rounds);
        for(int i=0;i<3;i++)if(s.enabled[i]){
            M1AutoSession.Counts c=s.counts[i];
            b.append("\n").append(RecentM1.SYMBOLS[i]).append(": ").append(c.candles).append(" novos (").append(c.prior.candles).append(" anteriores / ").append(c.during.candles).append(" durante) | ").append(c.signals).append(" sinais | G0 ").append(c.ops[0]).append(" ops | ").append(c.errors).append(" erros");
        }
        try{
            lastAutoSummary=sessionJson(s).toString();
            getSharedPreferences("dt_auto_v1",MODE_PRIVATE).edit().putString("last_session",lastAutoSummary).apply();
        }catch(JSONException e){b.append("\nResumo da sessão indisponível; carteiras já salvas permanecem.");}
        autoStatus.setText(b.toString());setBusy(false);
        status.setText("Sessão encerrada. Lotes concluídos permanecem salvos; exporte o diagnóstico.");
    }
    private void runStudy(String s,int minutes){
        if(worker!=null||auto!=null||current==null||!resumed)return;
        runBatch(s,minutes,-1,null);
    }
    private boolean validBatch(int ticket,M1AutoSession session){
        if(generation!=ticket||worker==null||auto!=session||!resumed)return false;
        if(session!=null&&session.expired(SystemClock.elapsedRealtime())){finishAuto("Duração encerrada");return false;}
        return true;
    }
    private void runBatch(String s,int minutes,int index,M1AutoSession session){
        if(worker!=null||!resumed||auto!=session)return;
        final int ticket=++generation;setBusy(true);
        status.setText("Obtendo candles encerrados de "+s+"...");
        final int cycle=session==null?0:session.rounds;
        worker=new Thread(()->{
            try{
                // Verify the persisted ledger before requesting more data. No writes on this worker.
                M1Store staged;
                try{staged=new M1Store(this,s);}
                catch(Exception e){
                    h.post(()->batchError(ticket,session,index,s,"Histórico local indisponível",true));return;
                }
                RecentM1.Snapshot data=RecentM1Public.fetch(s);
                h.post(()->{if(validBatch(ticket,session))status.setText(s+": amostra validada. Simulando M1...");});
                RecentM1.Result r=new RecentM1.Result(data,minutes);
                M1Ledger.Change change=staged.ledger.append(r);
                JSONObject full=change.count>0?json(r):null;
                if(full!=null&&session!=null)full.put("coleta_automatica",new JSONObject()
                    .put("id_sessao",session.id).put("ciclo",cycle).put("duracao_configurada_minutos",session.duration));
                h.post(()->{
                    if(!validBatch(ticket,session))return;worker=null;
                    try{
                        // Serialize commits on the activity thread; canceled workers cannot write.
                        if(change.count>0)staged.record(r,change,full);
                        if(session!=null)session.counts[index].accept(change,session.startedUtc);
                        if(s.equals(selected())){
                            current=staged;report=staged.report;summary.setText(overview(staged,false));
                        }
                        status.setText(s+": "+(change.count==0?"Sem candles novos. Saldo preservado; o JSON continua sendo o último lote salvo.":("Pesquisa salva. "+change.skipped+" candles repetidos ignorados.\n"+lastBatch(staged)+"\nNenhuma ordem na corretora.")));
                        setBusy(false);
                        if(session!=null){activeAutoAsset=-1;autoNext();}
                    }catch(Exception e){
                        if(session!=null){session.counts[index].errors++;activeAutoAsset=-1;finishAuto("Falha ao salvar "+s);loadSelected();}
                        else{loadSelected();status.setText("Falha ao salvar; verifique o histórico antes de repetir.");}
                    }
                });
            }catch(Exception e){
                final boolean stop=e instanceof RecentM1Public.HttpStatusException&&((RecentM1Public.HttpStatusException)e).stopAutomatic();
                h.post(()->batchError(ticket,session,index,s,stop?"Fonte restringiu as consultas (HTTP "+((RecentM1Public.HttpStatusException)e).status+")":"Pesquisa não concluída",stop));
            }
        },"DT-RecentM1");worker.start();
    }
    private void batchError(int ticket,M1AutoSession session,int index,String s,String message,boolean fatal){
        if(!validBatch(ticket,session))return;
        worker=null;status.setText(s+": "+message+". Histórico preservado.");
        if(session!=null){
            session.counts[index].errors++;activeAutoAsset=-1;
            if(fatal){finishAuto(message+" - "+s);return;}
        }
        setBusy(false);if(session!=null)autoNext();
    }
    private void cancel(String message){
        if(auto!=null){finishAuto(message);return;}
        if(worker==null)return;++generation;Thread t=worker;worker=null;t.interrupt();setBusy(false);status.setText(message);
    }
    @Override protected void onResume(){super.onResume();resumed=true;}
    @Override protected void onPause(){resumed=false;cancel("Pesquisa interrompida ao sair da tela");super.onPause();}
    @Override protected void onDestroy(){cancel("Pesquisa interrompida");h.removeCallbacksAndMessages(null);super.onDestroy();}
    private void confirmShareAll(){
        if(worker!=null||auto!=null||!resumed)return;
        new AlertDialog.Builder(this).setTitle("Exportar diagnóstico dos três ativos")
            .setMessage("Inclui o último relatório salvo de cada ativo, seus históricos resumidos e o resumo da última sessão automática encerrada, se disponível. Os dados ficam locais até você escolher o destinatário. Não inclui dados da conta da corretora.")
            .setNegativeButton("Cancelar",null).setPositiveButton("Exportar",(d,w)->shareAllReports()).show();
    }
    private void shareAllReports(){
        if(worker!=null||auto!=null||!resumed)return;
        final int ticket=++generation;final String session=lastAutoSummary;setBusy(true);
        status.setText("Preparando diagnóstico dos três ativos...");
        worker=new Thread(()->{
            try{
                JSONArray reports=new JSONArray();
                for(String s:RecentM1.SYMBOLS){
                    if(Thread.currentThread().isInterrupted())return;
                    JSONObject item=new JSONObject().put("ativo",s);
                    try{
                        M1Store saved=new M1Store(this,s);
                        if(saved.report.isEmpty())item.put("estado","sem_pesquisas");
                        else item.put("estado","disponivel").put("ultimo_relatorio",new JSONObject(saved.report));
                    }catch(Exception e){item.put("estado","historico_indisponivel");}
                    reports.put(item);
                }
                JSONObject bundle=new JSONObject().put("app","DT "+AppVersion.name()+" - Pesquisa M1").put("tipo","diagnostico_multiativo")
                    .put("exportado_utc",Instant.now().toString()).put("ordens_enviadas_corretora",0)
                    .put("ultima_sessao_automatica_encerrada",session.isEmpty()?JSONObject.NULL:new JSONObject(session))
                    .put("ativos",reports).put("nota","Último relatório completo por ativo e respectivos resumos de até 100 lotes; não contém todos os candles históricos de todos os lotes. Sessão abruptamente encerrada pelo sistema pode não ter resumo final.");
                android.net.Uri u=ReportProvider.create(this,bundle.toString(2));
                h.post(()->{
                    if(!validBatch(ticket,null))return;
                    worker=null;setBusy(false);status.setText("Diagnóstico dos três ativos preparado.");
                    try{
                        Intent i=new Intent(Intent.ACTION_SEND).setType("application/json").putExtra(Intent.EXTRA_STREAM,u).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                        i.setClipData(ClipData.newRawUri("DT_DIAGNOSTICO_MULTIATIVO.json",u));
                        startActivity(Intent.createChooser(i,"Diagnóstico M1"));
                    }catch(Exception e){status.setText("Não foi possível compartilhar o diagnóstico.");}
                });
            }catch(Exception e){h.post(()->{if(!validBatch(ticket,null))return;worker=null;setBusy(false);status.setText("Não foi possível preparar o diagnóstico.");});}
        },"DT-ExportM1");worker.start();
    }
    private static String usd(double cents){return String.format(new Locale("pt","BR"),"US$ %,.2f",cents/100.0);}
    private static JSONObject json(RecentM1.Result r)throws JSONException{
        JSONObject j=new JSONObject().put("app","DT "+AppVersion.name()+" - Pesquisa M1").put("motor",RecentM1.VERSION).put("motor_sinais",ShortDemo.VERSION)
          .put("origem","BINANCE_SPOT_DADOS_PUBLICOS_REPLAY_ENCERRADO").put("ativo",r.data.symbol).put("fonte",RecentM1.url(r.data.symbol,r.data.serverMs))
          .put("horario_fonte_utc",Instant.ofEpochMilli(r.data.serverMs).toString()).put("relatorio_utc",Instant.now().toString())
          .put("inicio_amostra_utc",r.data.series.rows.get(0).time.toString()).put("inicio_avaliacao_utc",r.data.series.rows.get(RecentM1.WARMUP).time.toString()).put("fim_exclusivo_utc",Instant.ofEpochMilli(r.data.end).toString())
          .put("sha256_csv_canonico",r.data.digest).put("csv_canonico",r.data.csv).put("integridade_nota","SHA-256 local dos dados usados, não assinatura da fonte.")
          .put("candles_totais",RecentM1.ROWS).put("candles_aquecimento",RecentM1.WARMUP).put("candles_avaliacao",RecentM1.EVAL).put("duracao_sessao_minutos",r.minutes).put("sessoes",r.windows.size())
          .put("capital_inicial_por_carteira_sessao_usd",10000).put("payout_hipotetico_pct",80).put("risco_base_usd",25).put("custo_base_usd",0.25).put("limite_perda_e_drawdown_por_carteira_sessao_usd",200)
          .put("cliques_android",0).put("ordens_enviadas_corretora",0).put("conta_conectada",false).put("tempo_real_mercado",false).put("amostra_independente_garantida",false).put("aprendizado_online",false)
          .put("nota","Cada janela e estratégia usa capital virtual reiniciado. Somas de resultados não são saldo acumulado. Preço USDT do mercado Spot não é cotação da IQ Option. Modelo direcional de duração fixa, não negociação Spot, Forex, CFD ou Digital. Entrada idealizada na abertura seguinte ao sinal de candle fechado. Payout/custo hipotéticos, não observados. G1/G2 contrafactuais com multiplicador 2, custo proporcional, interrupção antes de perda potencial acima do limite. Sem recuperação automática, sem recomendação de valor. As duas metades são avaliações descritivas, não treino e validação independente.");
        JSONArray aggregates=new JSONArray();
        for(int s=0;s<8;s++){
            JSONObject k=new JSONObject().put("estrategia",ShortDemo.NAMES[s]).put("regra",ShortDemo.RULES[s]);
            JSONArray modes=new JSONArray();
            for(int g=0;g<3;g++){RecentM1.Total t=r.totals[s][g];
                modes.put(new JSONObject().put("modelo","G"+g).put("resultado_somado_usd",t.net/100.0).put("media_resultado_por_sessao_usd",t.net/100.0/t.windows)
                  .put("operacoes",t.n).put("vitorias",t.wins).put("derrotas",t.losses).put("empates",t.ties).put("taxa_acerto_pct",t.n==0?JSONObject.NULL:100.0*t.wins/t.n)
                  .put("sinais",t.signals).put("abstencoes",t.abstain).put("bloqueios_risco",t.blocked).put("custos_hipoteticos_usd",t.costs/100.0).put("drawdown_maximo_por_sessao_usd",t.maxDrawdown/100.0)
                  .put("melhor_sessao_usd",t.bestWindow/100.0).put("pior_sessao_usd",t.worstWindow/100.0).put("sessoes_positivas",t.positiveWindows).put("sessoes_negativas",t.negativeWindows).put("sessoes_neutras",t.zeroWindows)
                  .put("operacoes_metade_inicial",t.firstN).put("resultado_metade_inicial_usd",t.firstNet/100.0).put("operacoes_metade_final",t.lastN).put("resultado_metade_final_usd",t.lastNet/100.0));
            }k.put("modelos",modes);aggregates.put(k);
        }
        j.put("comparacao_estrategias",aggregates);
        JSONArray windows=new JSONArray();
        for(RecentM1.Window w:r.windows){
            JSONObject q=new JSONObject().put("inicio_utc",r.data.series.rows.get(w.start).time.toString()).put("fim_exclusivo_utc",r.data.series.rows.get(w.start+w.minutes-1).time.plusSeconds(60).toString());
            JSONArray books=new JSONArray();
            for(int s=0;s<8;s++)for(int g=0;g<3;g++){
                RecentM1.Trial t=w.trials[s][g];DemoJournal.Study b=t.book;
                books.put(new JSONObject().put("estrategia",ShortDemo.NAMES[s]).put("modelo","G"+g).put("saldo_final_virtual_usd",b.balance/100.0).put("resultado_usd",(b.balance-ShortDemo.INITIAL)/100.0)
                  .put("operacoes",b.processed).put("vitorias",b.win).put("derrotas",b.loss).put("empates",b.tie).put("bloqueios",b.blocked).put("abstencoes",w.abstain[s]).put("custos_usd",t.costs/100.0).put("drawdown_usd",b.drawdown/100.0));
            }q.put("carteiras",books);windows.put(q);
        }j.put("janelas",windows);
        JSONArray signals=new JSONArray();for(int[] row:r.directions){JSONArray a=new JSONArray();for(int v:row)a.put(v);signals.put(a);}j.put("sinais_por_candle_ordinal",signals).put("nota_sinais","240 linhas consecutivas desde inicio_avaliacao_utc. Colunas na ordem comparacao_estrategias; -1 venda, 0 abstenção, +1 compra, somente no replay.");
        return j;
    }
    private void share(){
        if(worker!=null||auto!=null||report.isEmpty())return;
        new AlertDialog.Builder(this).setTitle("Compartilhar pesquisa M1").setMessage("Inclui os candles públicos utilizados, parâmetros e resultados fictícios. Não inclui dados da conta IQ Option. Escolha o destinatário.")
          .setNegativeButton("Cancelar",null).setPositiveButton("Compartilhar",(d,w)->{
            try{android.net.Uri u=ReportProvider.create(this,report);Intent i=new Intent(Intent.ACTION_SEND).setType("application/json").putExtra(Intent.EXTRA_STREAM,u).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);i.setClipData(ClipData.newRawUri("DT_PESQUISA_M1.json",u));startActivity(Intent.createChooser(i,"Pesquisa M1"));}
            catch(Exception e){status.setText("Não foi possível compartilhar o relatório.");}
          }).show();
    }
}
