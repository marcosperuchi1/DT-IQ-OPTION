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
    JSONArray tickets=new JSONArray();JSONObject pending;boolean blocked;
    EditText asset,amount,before,net,after;Spinner mode,rule,direction,chart,expiry;
    CheckBox consent,executed,configuration;Button prepare,launch,recordExecution,settle,abandon,export;TextView summary,feedback;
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
        amount=edit(p,"Valor virtual (USD; máximo experimental 25)","",true,false);before=edit(p,"Saldo de prática antes da entrada (USD)","",true,false);
        prepare=button(p,"Registrar configuração de teste",v->prepare());summary=text(p,"",16);
        launch=button(p,"Abrir IQ Option para ajuste manual",v->open());
        configuration=check(p,"Conferi a conta de prática, ativo, modalidade, gráfico, expiração e valor; são os mesmos do registro.");
        executed=check(p,"Executei pessoalmente uma única entrada com a direção registrada. Ainda não conheço o resultado.");
        recordExecution=button(p,"Registrar execução manual agora",v->markExecution());
        text(p,"Retorne após liquidar. Use o resultado líquido e o saldo exibidos; não use a porcentagem de payout como lucro.",15);
        net=edit(p,"Resultado líquido declarado (USD, com sinal)","",true,true);after=edit(p,"Saldo virtual após liquidação (USD)","",true,false);
        settle=button(p,"Registrar resultado e reconciliar saldo",v->settle());abandon=button(p,"Encerrar registro sem resultado",v->new AlertDialog.Builder(this).setTitle("Encerrar sem resultado?").setMessage("O registro permanece no histórico como inconclusivo. Não será contado como vitória ou derrota.").setNegativeButton("Voltar",null).setPositiveButton("Encerrar",(d,w)->abandon()).show());
        export=button(p,"Exportar testes DEMO (JSON)",v->export());feedback=text(p,"",15);setContentView(sc);load();render();
    }
    DemoTicket.Plan plan(JSONObject j)throws JSONException{
        DemoTicket.Plan p=new DemoTicket.Plan(j.getString("id"),j.getString("ativo"),j.getString("modalidade"),j.getString("hipotese_declarada"),j.getString("direcao"),j.getInt("grafico_minutos"),j.getInt("expiracao_minutos"),j.getInt("valor_centavos"),j.getInt("saldo_antes_centavos"),j.getLong("preparado_ms"));
        if(!Arrays.asList(rules).contains(p.rule)||!j.getBoolean("declaracao_pratica"))throw new IllegalArgumentException("Registro incompatível");
        return p;
    }
    void load(){
        try{
            SharedPreferences p=prefs();String stored=p.getString("tickets","");
            if(stored.isEmpty()){if(p.contains("initialized"))throw new IllegalArgumentException();return;}
            if(!p.contains("initialized"))throw new IllegalArgumentException();
            String raw=CheckpointStorage.unpack(stored);
            if(!CheckpointStorage.signed(raw))throw new IllegalArgumentException();
            JSONObject root=new JSONObject(raw.substring(65));if(!DemoTicket.VERSION.equals(root.getString("schema")))throw new IllegalArgumentException();
            JSONArray a=root.getJSONArray("tickets");if(a.length()>DemoTicket.MAX_TICKETS)throw new IllegalArgumentException();
            HashSet<String> ids=new HashSet<>();long last=0;JSONObject active=null;
            for(int i=0;i<a.length();i++){
                JSONObject j=a.getJSONObject(i);DemoTicket.Plan t=plan(j);if(!ids.add(t.id)||t.prepared<last||active!=null)throw new IllegalArgumentException();last=t.prepared;
                String state=j.getString("estado");long x=j.optLong("execucao_declarada_ms",0);
                if(x!=0&&x<t.prepared)throw new IllegalArgumentException();
                if("LIQUIDADO_DECLARADO".equals(state)){t.verifyResult(x,j.getLong("liquidacao_declarada_ms"),j.getInt("liquido_centavos"),j.getInt("saldo_apos_centavos"));}
                else if("INCONCLUSIVO".equals(state)){if(j.getLong("encerrado_ms")<Math.max(t.prepared,x))throw new IllegalArgumentException();}
                else if("PREPARADO".equals(state)||"EXECUTADO_DECLARADO".equals(state)){
                    if(("PREPARADO".equals(state)&&x!=0)||("EXECUTADO_DECLARADO".equals(state)&&x==0))throw new IllegalArgumentException();active=j;
                }else throw new IllegalArgumentException();
            }
            tickets=a;pending=active;
        }catch(Exception e){blocked=true;feedback.setText("Memória dos testes DEMO incompatível. Nenhum registro existente será sobrescrito.");}
    }
    boolean save(){
        if(blocked)return false;
        try{
            String body=new JSONObject().put("schema",DemoTicket.VERSION).put("tickets",tickets).toString();
            if(!prefs().edit().putString("tickets",CheckpointStorage.pack(RecentM1.sha(body)+"\n"+body)).putBoolean("initialized",true).commit())throw new IllegalStateException();
            return true;
        }catch(Exception e){blocked=true;feedback.setText("Falha de gravação; novos registros bloqueados. Exporte o relatório anterior se disponível.");return false;}
    }
    void prepare(){
        if(blocked||pending!=null||tickets.length()>=DemoTicket.MAX_TICKETS||!consent.isChecked()){feedback.setText("Confirme a conta de prática e encerre qualquer registro anterior.");return;}
        try{
            DemoTicket.Plan t=new DemoTicket.Plan(UUID.randomUUID().toString(),asset.getText().toString().trim().toUpperCase(Locale.ROOT),String.valueOf(mode.getSelectedItem()),String.valueOf(rule.getSelectedItem()),String.valueOf(direction.getSelectedItem()),DemoTicket.CHART[chart.getSelectedItemPosition()],DemoTicket.EXPIRY[expiry.getSelectedItemPosition()],DemoJournal.cents(amount.getText().toString(),false),DemoJournal.cents(before.getText().toString(),false),System.currentTimeMillis());
            if(tickets.length()>0&&t.prepared<tickets.getJSONObject(tickets.length()-1).getLong("preparado_ms"))throw new IllegalArgumentException("Relógio retrocedeu");
            JSONObject j=new JSONObject().put("id",t.id).put("ativo",t.asset).put("modalidade",t.mode).put("hipotese_declarada",t.rule).put("direcao",t.direction).put("grafico_minutos",t.chart).put("expiracao_minutos",t.expiry).put("valor_centavos",t.amount).put("saldo_antes_centavos",t.balance).put("preparado_ms",t.prepared).put("declaracao_pratica",true).put("estado","PREPARADO");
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
    void render(){
        boolean free=!blocked&&pending==null;for(View v:new View[]{asset,amount,before,mode,rule,direction,chart,expiry,consent})v.setEnabled(free);
        prepare.setEnabled(free&&tickets.length()<DemoTicket.MAX_TICKETS);boolean active=!blocked&&pending!=null;boolean ready=active&&"PREPARADO".equals(pending.optString("estado")),done=active&&"EXECUTADO_DECLARADO".equals(pending.optString("estado"));
        launch.setEnabled(active);configuration.setEnabled(ready);executed.setEnabled(ready);recordExecution.setEnabled(ready);net.setEnabled(done);after.setEnabled(done);settle.setEnabled(done);abandon.setEnabled(active);export.setEnabled(tickets.length()>0);
        int w=0,l=0,e=0;long total=0;for(int i=0;i<tickets.length();i++){JSONObject j=tickets.optJSONObject(i);if(j!=null&&"LIQUIDADO_DECLARADO".equals(j.optString("estado"))){int n=j.optInt("liquido_centavos");total+=n;if(n>0)w++;else if(n<0)l++;else e++;}}
        String s="Registros: "+tickets.length()+" | resultados declarados: "+w+" V / "+l+" D / "+e+" E\nResultado líquido declarado acumulado: US$ "+String.format(Locale.US,"%.2f",total/100.0)+"\n";
        if(pending!=null)s+="\n"+pending.optString("estado")+"\n"+pending.optString("ativo")+" | "+pending.optString("modalidade")+"\n"+pending.optString("hipotese_declarada")+"\nM"+pending.optInt("grafico_minutos")+" | "+pending.optInt("expiracao_minutos")+" min | "+pending.optString("direcao")+" | US$ "+money(pending.optInt("valor_centavos"));
        else s+="Nenhuma entrada registrada em aberto.";
        summary.setText(s);
    }
    void export(){
        try{
            JSONObject j=new JSONObject().put("app","DT "+AppVersion.name()).put("tipo","BANCADA_DEMO_MANUAL").put("schema",DemoTicket.VERSION).put("conta_demo_autenticada",false).put("ordens_enviadas_pelo_dt",0).put("execucao_automatica",false).put("origem","DECLARACOES_MANUAIS_SEM_VERIFICACAO").put("nota","Hipotese declarada e parametros congelados antes da abertura manual. Horarios sao registros do usuario, nao timestamps autenticados da corretora. O limite de espera conta desde a declaracao de execucao. Reconciliacao aritmetica nao comprova conta, ativo, preco ou operacao. Memoria independente dos laboratorios Binance; sem sinal automatico e sem treinamento automatico.").put("tickets",tickets);
            android.net.Uri u=ReportProvider.create(this,j.toString(2));Intent i=new Intent(Intent.ACTION_SEND).setType("application/json").putExtra(Intent.EXTRA_STREAM,u).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);i.setClipData(ClipData.newRawUri("DT_IQ_DIAGNOSTICO.json",u));startActivity(Intent.createChooser(i,"Exportar testes DEMO"));
        }catch(Exception e){feedback.setText("Não foi possível exportar.");}
    }
}
