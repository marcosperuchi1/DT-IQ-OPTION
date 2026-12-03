package br.dt.iqdemo;
import android.app.*;
import android.content.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import org.json.*;
import java.util.*;

/** Explicitly manual, separate evidence source. Never calls the accessibility service. */
public final class DemoTicketActivity extends Activity {
    static final String PREF="dt_manual_demo_ticket_v1";
    JSONArray tickets=new JSONArray();JSONObject pending;boolean blocked;String originalV1="";
    EditText asset,amount,payout,before,net,after;Spinner mode,rule,direction,chart,expiry;
    CheckBox consent,executed,configuration;Button prepare,launch,recordExecution,settle,abandon,export,correct;TextView summary,feedback;
    final String[] rules=new String[ContextMemory.RULES+1];
    static String money(int v){return String.format(Locale.US,"%.2f",v/100.0);}
    SharedPreferences prefs(){return getSharedPreferences(PREF,MODE_PRIVATE);}
    TextView text(LinearLayout p,String s,int size){TextView v=new TextView(this);v.setText(s);v.setTextSize(size);v.setPadding(0,8,0,8);p.addView(v);return v;}
    Button button(LinearLayout p,String s,View.OnClickListener l){Button b=new Button(this);b.setText(s);b.setAllCaps(false);b.setMinHeight(48);b.setOnClickListener(l);p.addView(b);return b;}
    EditText edit(LinearLayout p,String label,String initial,boolean numeric,boolean negative){text(p,label,14);EditText e=new EditText(this);e.setSingleLine(true);e.setSaveEnabled(false);e.setText(initial);if(numeric)e.setInputType(android.text.InputType.TYPE_CLASS_NUMBER|android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL|(negative?android.text.InputType.TYPE_NUMBER_FLAG_SIGNED:0));p.addView(e);return e;}
    Spinner select(LinearLayout p,String label,String[] values){text(p,label,14);Spinner s=new Spinner(this);ArrayAdapter<String> a=new ArrayAdapter<>(this,android.R.layout.simple_spinner_item,values);a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);s.setAdapter(a);p.addView(s);return s;}
    static String[] times(int[] n){String[] s=new String[n.length];for(int i=0;i<n.length;i++)s[i]=n[i]+" min";return s;}
    CheckBox check(LinearLayout p,String s){CheckBox c=new CheckBox(this);c.setText(s);c.setSaveEnabled(false);p.addView(c);return c;}
    @Override public void onCreate(Bundle b){
        super.onCreate(b);State.stopIfActive("Bancada DEMO manual");stopService(new Intent(this,WindowProjectionService.class));
        ScrollView sc=new ScrollView(this);LinearLayout p=new LinearLayout(this);p.setOrientation(1);p.setPadding(24,48,24,32);sc.addView(p);
        text(p,"DT "+AppVersion.display()+" | Bancada DEMO assistida",23);
        text(p,"Prepare uma entrada de teste, registre os parâmetros antes de abrir a IQ Option e confirme manualmente a configuração e o resultado. O DT não altera controles, não executa ordens e não verifica a conta ou o preço da corretora. Escolha você a hipótese e a direção. Não use dinheiro real.",15);
        consent=check(p,"Confirmo que utilizarei somente a conta de prática em USD virtual, sem recarga, sem outras posições e sem conta real.");
        asset=edit(p,"Ativo exibido na IQ Option","EUR/USD",false,false);
        mode=select(p,"Modalidade",DemoTicket.MODE);
        rules[0]="Teste funcional sem hipótese";for(int i=0;i<ContextMemory.RULES;i++)rules[i+1]=ContextResearch.name(i);
        rule=select(p,"Hipótese declarada (não é sinal calculado na IQ Option)",rules);
        direction=select(p,"Direção escolhida por você",new String[]{"COMPRA","VENDA"});
        chart=select(p,"Tempo gráfico",times(DemoTicket.CHART));expiry=select(p,"Expiração relativa desejada",times(DemoTicket.EXPIRY));
        amount=edit(p,"Valor virtual (USD; máximo experimental 100)","",true,false);payout=edit(p,"Payout exibido em % (ex.: 89 para 89%)","",true,false);before=edit(p,"Saldo de prática antes da entrada (USD)","",true,false);
        prepare=button(p,"Registrar configuração de teste",v->prepare());summary=text(p,"",16);
        launch=button(p,"Abrir IQ Option para ajuste manual",v->open());
        configuration=check(p,"Conferi a conta de prática, ativo, modalidade, gráfico, expiração, valor e payout; são os mesmos do registro.");
        executed=check(p,"Executei pessoalmente uma única entrada com a direção registrada. Ainda não conheço o resultado.");
        recordExecution=button(p,"Registrar execução manual agora",v->markExecution());
        text(p,"Retorne após liquidar. Use o resultado líquido e o saldo exibidos; não use a porcentagem de payout como lucro.",15);
        net=edit(p,"Resultado líquido declarado (USD, com sinal)","",true,true);after=edit(p,"Saldo virtual após liquidação (USD)","",true,false);
        settle=button(p,"Registrar resultado e reconciliar saldo",v->settle());abandon=button(p,"Encerrar registro sem resultado",v->new AlertDialog.Builder(this).setTitle("Encerrar sem resultado?").setMessage("O registro permanece no histórico como inconclusivo. Não será contado como vitória ou derrota.").setNegativeButton("Voltar",null).setPositiveButton("Encerrar",(d,w)->abandon()).show());
        correct=button(p,"Corrigir valor e payout de registro liquidado",v->chooseCorrection());
        export=button(p,"Exportar testes DEMO (JSON)",v->export());feedback=text(p,"",15);setContentView(sc);load();render();
    }
    DemoTicket.Plan plan(JSONObject j)throws JSONException{
        DemoTicket.Plan p=new DemoTicket.Plan(j.getString("id"),j.getString("ativo"),j.getString("modalidade"),j.getString("hipotese_declarada"),j.getString("direcao"),j.getInt("grafico_minutos"),j.getInt("expiracao_minutos"),j.getInt("valor_centavos"),j.getInt("saldo_antes_centavos"),j.getLong("preparado_ms"),j.has("payout_bp")?positivePayout(j.getInt("payout_bp")):-1);
        if(!Arrays.asList(rules).contains(p.rule)||!j.getBoolean("declaracao_pratica"))throw new IllegalArgumentException("Registro incompatível");
        return p;
    }
    static int positivePayout(int value){
        DemoTicket.require(value>0&&value<=10000,"Informe payout maior que zero e até 100%.");
        return value;
    }
    DemoTicket.Plan revised(JSONObject j,JSONObject c)throws JSONException{
        DemoTicket.Plan t=plan(j);
        return new DemoTicket.Plan(t.id,t.asset,t.mode,t.rule,t.direction,t.chart,t.expiry,c.getInt("valor_centavos"),t.balance,t.prepared,positivePayout(c.getInt("payout_bp")));
    }
    DemoTicket.Plan effective(JSONObject j)throws JSONException{
        JSONArray revisions=j.optJSONArray("correcoes_valor_payout");
        return revisions!=null&&revisions.length()>0?revised(j,revisions.getJSONObject(revisions.length()-1)):plan(j);
    }
    void verifySettled(JSONObject j,DemoTicket.Plan t)throws JSONException{
        t.verifyResult(j.getLong("execucao_declarada_ms"),j.getLong("liquidacao_declarada_ms"),j.getInt("liquido_centavos"),j.getInt("saldo_apos_centavos"));
    }
    void verifyRevisions(JSONObject j)throws JSONException{
        if(!j.has("correcoes_valor_payout"))return;
        JSONArray a=j.getJSONArray("correcoes_valor_payout");
        DemoTicket.require("LIQUIDADO_DECLARADO".equals(j.getString("estado"))&&a.length()>0&&a.length()<=DemoTicket.MAX_REVISIONS,"Histórico de correção inválido.");
        long last=j.getLong("liquidacao_declarada_ms");
        for(int i=0;i<a.length();i++){
            JSONObject r=a.getJSONObject(i);long when=r.getLong("corrigido_ms");
            DemoTicket.require(when>=last&&r.getInt("revisao")==i+1&&r.getBoolean("conferido_manualmente")&&"CORRECAO_MANUAL_APOS_LIQUIDACAO".equals(r.getString("origem")),"Revisão inválida.");
            verifySettled(j,revised(j,r));last=when;
        }
    }
    void load(){
        try{
            SharedPreferences p=prefs();String stored=p.getString("tickets","");
            if(stored.isEmpty()){if(p.contains("initialized"))throw new IllegalArgumentException();return;}
            if(!p.contains("initialized"))throw new IllegalArgumentException();
            String raw=CheckpointStorage.unpack(stored);
            if(!CheckpointStorage.signed(raw))throw new IllegalArgumentException();
            JSONObject root=new JSONObject(raw.substring(65));String schema=root.getString("schema");boolean legacy=DemoTicket.LEGACY_VERSION.equals(schema);if(!legacy&&!DemoTicket.VERSION.equals(schema))throw new IllegalArgumentException();
            JSONArray a=root.getJSONArray("tickets");if(a.length()>DemoTicket.MAX_TICKETS)throw new IllegalArgumentException();
            HashSet<String> ids=new HashSet<>();long last=0;JSONObject active=null;
            for(int i=0;i<a.length();i++){
                JSONObject j=a.getJSONObject(i);if(legacy&&(j.has("payout_bp")||j.has("correcoes_valor_payout")))throw new IllegalArgumentException();DemoTicket.Plan t=plan(j);if(!ids.add(t.id)||t.prepared<last||active!=null)throw new IllegalArgumentException();last=t.prepared;
                String state=j.getString("estado");long x=j.optLong("execucao_declarada_ms",0);
                if(x!=0&&x<t.prepared)throw new IllegalArgumentException();
                if("LIQUIDADO_DECLARADO".equals(state)){t.verifyResult(x,j.getLong("liquidacao_declarada_ms"),j.getInt("liquido_centavos"),j.getInt("saldo_apos_centavos"));}
                else if("INCONCLUSIVO".equals(state)){if(j.getLong("encerrado_ms")<Math.max(t.prepared,x))throw new IllegalArgumentException();}
                else if("PREPARADO".equals(state)||"EXECUTADO_DECLARADO".equals(state)){
                    if(("PREPARADO".equals(state)&&x!=0)||("EXECUTADO_DECLARADO".equals(state)&&x==0))throw new IllegalArgumentException();active=j;
                }else throw new IllegalArgumentException();
                verifyRevisions(j);
            }
            tickets=a;pending=active;if(legacy)originalV1=stored;
        }catch(Exception e){blocked=true;feedback.setText("Memória dos testes DEMO incompatível. Nenhum registro existente será sobrescrito.");}
    }
    boolean save(){
        if(blocked)return false;
        try{
            String body=new JSONObject().put("schema",DemoTicket.VERSION).put("tickets",tickets).toString();
            SharedPreferences p=prefs();SharedPreferences.Editor edit=p.edit().putString("tickets",CheckpointStorage.pack(RecentM1.sha(body)+"\n"+body)).putBoolean("initialized",true);
            if(!originalV1.isEmpty()&&!p.contains("backup_v1"))edit.putString("backup_v1",originalV1);
            if(!edit.commit())throw new IllegalStateException();
            originalV1="";
            return true;
        }catch(Exception e){blocked=true;feedback.setText("Falha de gravação; novos registros bloqueados. Exporte o relatório anterior se disponível.");return false;}
    }
    void prepare(){
        if(blocked||pending!=null||tickets.length()>=DemoTicket.MAX_TICKETS||!consent.isChecked()){feedback.setText("Confirme a conta de prática e encerre qualquer registro anterior.");return;}
        try{
            DemoTicket.Plan t=new DemoTicket.Plan(UUID.randomUUID().toString(),asset.getText().toString().trim().toUpperCase(Locale.ROOT),String.valueOf(mode.getSelectedItem()),String.valueOf(rule.getSelectedItem()),String.valueOf(direction.getSelectedItem()),DemoTicket.CHART[chart.getSelectedItemPosition()],DemoTicket.EXPIRY[expiry.getSelectedItemPosition()],DemoJournal.cents(amount.getText().toString(),false),DemoJournal.cents(before.getText().toString(),false),System.currentTimeMillis(),positivePayout(DemoJournal.cents(payout.getText().toString(),false)));
            if(tickets.length()>0&&t.prepared<tickets.getJSONObject(tickets.length()-1).getLong("preparado_ms"))throw new IllegalArgumentException("Relógio retrocedeu");
            JSONObject j=new JSONObject().put("id",t.id).put("ativo",t.asset).put("modalidade",t.mode).put("hipotese_declarada",t.rule).put("direcao",t.direction).put("grafico_minutos",t.chart).put("expiracao_minutos",t.expiry).put("valor_centavos",t.amount).put("payout_bp",t.payout).put("saldo_antes_centavos",t.balance).put("preparado_ms",t.prepared).put("declaracao_pratica",true).put("estado","PREPARADO");
            tickets.put(j);pending=j;if(!save()){tickets.remove(tickets.length()-1);pending=null;render();return;}
            configuration.setChecked(false);executed.setChecked(false);feedback.setText("Configuração registrada. Abra a IQ Option e confira manualmente os parâmetros.");
        }catch(Exception e){feedback.setText(e instanceof IllegalArgumentException?e.getMessage():"Não foi possível registrar.");}render();
    }
    void open(){
        if(pending==null||blocked)return;
        new AlertDialog.Builder(this).setTitle("Confira manualmente a conta de prática").setItems(new String[]{"IQ Option","IQ Option Trading Online"},(d,w)->{
            try{Intent i=getPackageManager().getLaunchIntentForPackage(w==0?"com.iqoption":"com.iqoption.twa");if(i==null)feedback.setText("Aplicativo indisponível.");else startActivity(i);}catch(Exception e){feedback.setText("Não foi possível abrir.");}
        }).setNegativeButton("Cancelar",null).show();
    }
    void markExecution(){
        if(blocked||pending==null||!"PREPARADO".equals(pending.optString("estado"))||!configuration.isChecked()||!executed.isChecked()){feedback.setText("Confirme manualmente a configuração e a execução, antes de conhecer o resultado.");return;}
        try{
            long now=System.currentTimeMillis();if(now<pending.getLong("preparado_ms"))throw new IllegalArgumentException("Relógio alterado");
            pending.put("execucao_declarada_ms",now).put("estado","EXECUTADO_DECLARADO");
            if(!save()){pending.remove("execucao_declarada_ms");pending.put("estado","PREPARADO");render();return;}
            feedback.setText("Execução declarada registrada. Aguarde o vencimento; o DT não observa posições nem confirma o clique.");
        }catch(Exception e){feedback.setText("Não foi possível registrar execução.");}render();
    }
    void settle(){
        if(blocked||pending==null||!"EXECUTADO_DECLARADO".equals(pending.optString("estado")))return;
        try{
            DemoTicket.Plan t=plan(pending);int n=DemoJournal.cents(net.getText().toString(),true),b=DemoJournal.cents(after.getText().toString(),false);long now=System.currentTimeMillis();
            t.verifyResult(pending.getLong("execucao_declarada_ms"),now,n,b);
            pending.put("liquido_centavos",n).put("saldo_apos_centavos",b).put("liquidacao_declarada_ms",now).put("estado","LIQUIDADO_DECLARADO");
            if(!save()){pending.remove("liquido_centavos");pending.remove("saldo_apos_centavos");pending.remove("liquidacao_declarada_ms");pending.put("estado","EXECUTADO_DECLARADO");render();return;}
            pending=null;consent.setChecked(false);net.setText("");after.setText("");before.setText(money(b));feedback.setText("Resultado declarado reconciliado aritmeticamente. Não é verificação da corretora.");
        }catch(Exception e){feedback.setText(e instanceof IllegalArgumentException?e.getMessage():"Resultado inválido.");}render();
    }
    void abandon(){
        if(blocked||pending==null)return;
        try{long now=System.currentTimeMillis();if(now<Math.max(pending.getLong("preparado_ms"),pending.optLong("execucao_declarada_ms",0)))throw new IllegalArgumentException();
            String old=pending.getString("estado");pending.put("estado","INCONCLUSIVO").put("encerrado_ms",now);
            if(!save()){pending.remove("encerrado_ms");pending.put("estado",old);render();return;}
            pending=null;consent.setChecked(false);feedback.setText("Registro encerrado sem resultado.");
        }catch(Exception e){feedback.setText("Não foi possível encerrar.");}render();
    }
    void chooseCorrection(){
        if(blocked||pending!=null)return;
        final ArrayList<JSONObject> choices=new ArrayList<>();ArrayList<String> labels=new ArrayList<>();
        for(int i=0;i<tickets.length();i++){
            JSONObject j=tickets.optJSONObject(i);if(j==null||!"LIQUIDADO_DECLARADO".equals(j.optString("estado")))continue;
            JSONArray r=j.optJSONArray("correcoes_valor_payout");if(r!=null&&r.length()>=DemoTicket.MAX_REVISIONS)continue;
            try{DemoTicket.Plan t=effective(j);choices.add(j);labels.add("#"+(i+1)+" "+t.asset+" "+t.direction+" | US$ "+money(t.amount)+" | líquido US$ "+money(j.getInt("liquido_centavos"))+(t.payout<0?" | revisar payout":" | "+money(t.payout)+"%"));}
            catch(Exception e){feedback.setText("Registro inválido.");return;}
        }
        if(choices.isEmpty()){feedback.setText("Nenhum registro liquidado disponível para revisão.");return;}
        new AlertDialog.Builder(this).setTitle("Escolha o registro liquidado").setItems(labels.toArray(new String[0]),(d,i)->correctionDialog(choices.get(i))).setNegativeButton("Cancelar",null).show();
    }
    void correctionDialog(JSONObject j){
        if(blocked||pending!=null)return;
        try{
            DemoTicket.Plan t=effective(j);
            LinearLayout p=new LinearLayout(this);p.setOrientation(1);p.setPadding(24,8,24,8);
            text(p,"Corrija somente o valor efetivamente utilizado e o payout exibido. O saldo, resultado líquido, horários e dados originais não serão alterados.",15);
            text(p,"Original: US$ "+money(j.getInt("valor_centavos"))+" | líquido US$ "+money(j.getInt("liquido_centavos")),14);
            EditText a=edit(p,"Entrada virtual correta (USD)",money(t.amount),true,false);
            EditText q=edit(p,"Payout correto (%)",t.payout<0?"":money(t.payout),true,false);
            CheckBox confirm=check(p,"Conferi estes valores na conta de prática. Esta correção é posterior à liquidação.");
            TextView msg=text(p,"",14);
            AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Revisão auditável").setView(p).setNegativeButton("Cancelar",null).setPositiveButton("Salvar correção",null).create();
            dialog.setOnShowListener(x->dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
                try{
                    DemoTicket.require(!blocked&&pending==null&&confirm.isChecked(),"Confirme os valores corrigidos.");
                    JSONArray old=j.optJSONArray("correcoes_valor_payout");JSONArray next=old==null?new JSONArray():new JSONArray(old.toString());
                    DemoTicket.require(next.length()<DemoTicket.MAX_REVISIONS,"Limite de revisões atingido.");
                    long now=System.currentTimeMillis(),last=old==null?j.getLong("liquidacao_declarada_ms"):old.getJSONObject(old.length()-1).getLong("corrigido_ms");
                    DemoTicket.require(now>=last,"Relógio retrocedeu.");
                    JSONObject r=new JSONObject().put("revisao",next.length()+1).put("corrigido_ms",now).put("origem","CORRECAO_MANUAL_APOS_LIQUIDACAO").put("conferido_manualmente",true).put("valor_centavos",DemoJournal.cents(a.getText().toString(),false)).put("payout_bp",positivePayout(DemoJournal.cents(q.getText().toString(),false)));
                    verifySettled(j,revised(j,r));next.put(r);j.put("correcoes_valor_payout",next);
                    if(!save()){if(old==null)j.remove("correcoes_valor_payout");else j.put("correcoes_valor_payout",old);msg.setText("Falha de gravação; original preservado.");render();return;}
                    dialog.dismiss();feedback.setText("Correção registrada sem alterar o original. Exporte o JSON atualizado.");render();
                }catch(Exception e){msg.setText(e instanceof IllegalArgumentException?e.getMessage():"Correção inválida.");}
            }));dialog.show();
        }catch(Exception e){feedback.setText("Registro indisponível para correção.");}
    }
    void render(){
        boolean free=!blocked&&pending==null;for(View v:new View[]{asset,amount,payout,before,mode,rule,direction,chart,expiry,consent})v.setEnabled(free);
        prepare.setEnabled(free&&tickets.length()<DemoTicket.MAX_TICKETS);boolean active=!blocked&&pending!=null;boolean ready=active&&"PREPARADO".equals(pending.optString("estado")),done=active&&"EXECUTADO_DECLARADO".equals(pending.optString("estado"));
        launch.setEnabled(active);configuration.setEnabled(ready);executed.setEnabled(ready);recordExecution.setEnabled(ready);net.setEnabled(done);after.setEnabled(done);settle.setEnabled(done);abandon.setEnabled(active);export.setEnabled(tickets.length()>0);correct.setEnabled(free&&tickets.length()>0);
        int w=0,l=0,e=0,review=0,revised=0;long total=0;for(int i=0;i<tickets.length();i++){JSONObject j=tickets.optJSONObject(i);if(j!=null&&"LIQUIDADO_DECLARADO".equals(j.optString("estado"))){try{DemoTicket.Plan t=effective(j);if(t.payout<0){review++;continue;}verifySettled(j,t);if(j.has("correcoes_valor_payout"))revised++;int n=j.getInt("liquido_centavos");total+=n;if(n>0)w++;else if(n<0)l++;else e++;}catch(Exception ex){review++;}}}
        String s="Registros: "+tickets.length()+" | aguardando revisão: "+review+" | corrigidos: "+revised+"\nResultados declarados compatíveis com payout: "+w+" V / "+l+" D / "+e+" E\nResultado líquido declarado acumulado: US$ "+String.format(Locale.US,"%.2f",total/100.0)+"\n";
        if(pending!=null)s+="\n"+pending.optString("estado")+"\n"+pending.optString("ativo")+" | "+pending.optString("modalidade")+"\n"+pending.optString("hipotese_declarada")+"\nM"+pending.optInt("grafico_minutos")+" | "+pending.optInt("expiracao_minutos")+" min | "+pending.optString("direcao")+" | US$ "+money(pending.optInt("valor_centavos"))+(pending.has("payout_bp")?" | payout "+money(pending.optInt("payout_bp"))+"%":" | payout não informado (revisar após liquidação)");
        else s+="Nenhuma entrada registrada em aberto.";
        summary.setText(s);
    }
    void export(){
        try{
            JSONObject j=new JSONObject().put("app","DT "+AppVersion.name()).put("tipo","BANCADA_DEMO_MANUAL").put("schema",DemoTicket.VERSION).put("conta_demo_autenticada",false).put("ordens_enviadas_pelo_dt",0).put("execucao_automatica",false).put("origem","DECLARACOES_MANUAIS_SEM_VERIFICACAO").put("nota","Hipotese declarada e parametros congelados antes da abertura manual. Horarios sao registros do usuario, nao timestamps autenticados da corretora. O limite de espera conta desde a declaracao de execucao. Reconciliacao aritmetica nao comprova conta, ativo, preco ou operacao. Modelo de payout fixo, perda integral ou empate reembolsado; arredondamento limitado a piso/teto em centavos. payout_bp representa centesimos de percentual (8900=89%). Registros v1 sem payout exigem revisao; correcao posterior anexada em correcoes_valor_payout, original intacto, ultima revisao e valor efetivo. Nao e evidencia prospectiva. Memoria independente dos laboratorios Binance; sem sinal automatico e sem treinamento automatico.").put("tickets",tickets);
            android.net.Uri u=ReportProvider.create(this,j.toString(2));Intent i=new Intent(Intent.ACTION_SEND).setType("application/json").putExtra(Intent.EXTRA_STREAM,u).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);i.setClipData(ClipData.newRawUri("DT_IQ_DIAGNOSTICO.json",u));startActivity(Intent.createChooser(i,"Exportar testes DEMO"));
        }catch(Exception e){feedback.setText("Não foi possível exportar.");}
    }
}
