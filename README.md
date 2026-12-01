# DT-IQ-OPTION

## DT IQ Option Android 0.5 — Strategy Engine

Protótipo somente leitura. Não envia ordens, não comprova que a conta demo está selecionada e não possui permissão INTERNET. Não é certificado pela IQ Option. O acesso aos controles é temporário, voluntário e limitado aos pacotes autorizados. Nenhum texto bruto, valor de saldo, senha, imagem ou coordenada é exportado. Apenas valores de mercado reconhecidos por regras restritas podem ser registrados, e somente em capturas com rótulo candidato de prática no campo balanceType. Isso não autentica a conta.

## Compilação e distribuição assinada

O workflow testa e compila automaticamente em main. Sem os três secrets de assinatura permanente, disponibiliza apenas a validação, sem APK instalável. Não usa mais chaves descartáveis. Após a configuração dos secrets, execute o workflow uma vez em main. Builds seguintes com versionName e versionCode incrementados publicam automaticamente em Releases, sem sobrescrever versão existente. A publicação compara o certificado com a versão anterior. O endereço permanente será https://github.com/marcosperuchi1/DT-IQ-OPTION/releases/latest/download/DT_IQ_OPTION.apk . O DT abre esse endereço pelo navegador, sem INTERNET e sem instalar sozinho. Download em segundo plano não está implementado. O repositório é público: releases também são públicas.

Secrets necessários: DT_SIGNING_P12_B64 (PKCS#12 em Base64, gerado fora do repositório), DT_SIGNING_PASSWORD (senha do PKCS#12), DT_SIGNING_CERT_SHA256 (SHA-256 do certificado público). Gere a chave em ambiente sob seu controle, conserve backup privado e nunca cole os valores em chats, arquivos do repositório, issues ou logs. As três entradas ficam em Settings > Secrets and variables > Actions > New repository secret. A chave precisa ter validade longa e um único certificado de assinatura. Use sempre a mesma chave. Não desative proteções do Android.

## Diagnóstico no Android

Selecione manualmente a conta de prática na IQ Option e abra o DT. Leia o aviso e, se concordar, habilite o serviço DT Demo em acessibilidade. Autorize a observação de até 45 segundos, abra a variante instalada da IQ Option e mantenha a tela de prática aberta. Volte ao DT e toque em **Compartilhar relatório JSON** para abrir o menu nativo do Android. Escolha o destinatário e o aplicativo (WhatsApp, e-mail etc.). Também é possível salvar o JSON localmente. Desative o serviço de acessibilidade ao terminar. O DT não envia dados automaticamente: o provedor local não é exportado e concede apenas acesso de leitura ao arquivo escolhido. Cópias temporárias antigas são removidas na próxima exportação; Apagar relatório remove as cópias locais. A exclusão não apaga arquivos já enviados a outros aplicativos.

Não publique relatórios, capturas de tela, tokens, chaves ou credenciais neste repositório. Recomenda-se torná-lo privado para o desenvolvimento futuro.

## Limitações

Os testes Java de rótulos não substituem a verificação em um aparelho real. Nenhuma operação real ou demo é executada. O martingale G0/G1/G2 e demais estratégias permanecem no planejamento. Qualquer integração de ordens depende de autorização da plataforma e de isolamento confiável da conta real.

## Market Vision — escopo 0.2

- O modo selecionado no DT é declarado pelo usuário, não inferido da IQ Option.
- Inventário limitado de IDs de recursos e classes genéricas visíveis, sem texto bruto. IDs relacionados a credenciais, contas, pagamentos, depósitos e dados pessoais são descartados, salvo os rótulos específicos de tipo de conta e a existência do controle de saldo (sem ler seu valor).
- A indicação de prática exige rótulo exato em balanceType; indicação de conta real ou conflito interrompe a leitura. Sem indicação inequívoca para essa heurística, apenas a estrutura é registrada. conta_demo_confirmada permanece sempre false.
- Os campos de ativo, modalidade, retorno percentual, expiração, cotação e OHLC são somente candidatos de interface: ID semântico e formato restrito. Um número não é verificação de preço, nem os quatro campos OHLC demonstram que correspondem ao mesmo candle. Nenhuma reconstrução do gráfico ou captura de tela.
- Amostras de mercado são limitadas por sessão, com tempo relativo. Sem ordens, ações de acessibilidade, internet ou credenciais. Se a plataforma não expuser os dados, o relatório indicará a ausência; não há tentativa de contornar restrições da plataforma.
- A compilação testa os classificadores Java e os IDs de compartilhamento; não substitui teste em aparelho real. Mantenha Play Protect ativo.

## Market Vision 0.3

- Notificação nativa com contador regressivo e progresso de 45 segundos; canal silencioso durante a leitura e canal configurável de conclusão. Requer autorização de notificações em Android 13+. Não usa sobreposição nem abre a tela automaticamente. O usuário pode acompanhar no painel de notificações. Voltar ao DT encerra a sessão.
- Registra o estado selecionado do ativo e modalidade, sem inferir seleção pelo nome. Detecta lista de ativos visível pelos IDs observados. Compara modalidade declarada com candidatos visíveis e selecionados; divergência ou ambiguidade impede exportação de valores não categóricos. Sem dados de preço verificados, sem ordens.
- O contador é baseado no relógio monotônico; o JSON registra a duração observada. Testes de classificação não validam o funcionamento no aparelho.

## Market Vision 0.4 — Laboratório offline

- Novo canal de progresso silencioso, com texto de segundos restantes e barra no painel de notificações. O Android controla o modo de exibição; não há sobreposição. Aviso final preservado. Botão de teste do contador no DT sem leitura.
- Laboratório não exportado como Activity, sem internet ou necessidade de acessibilidade. Escolha um CSV UTF-8 (máximo 1 MiB e 5000 candles), com cabeçalho timestamp,open,high,low,close. UTC ISO 8601 em segundos, números positivos com ponto decimal, horários crescentes e intervalo múltiplo do informado. OHLC incoerente, duplicatas, formato inválido ou intervalo incompatível rejeitam o arquivo inteiro. Lacunas são relatadas, não preenchidas. Ativo, modalidade e intervalo são declarados, não autenticados. Fonte externa não verificada. Exemplo incorporado é inteiramente sintético.
- Imagem recortada escolhida pelo usuário serve apenas para referência visual local (limite 8 MiB, amostragem reduzida). Nenhum OCR ou captura automática. Transcrição manual gera relatório distinto de candles. Imagem não é incluída em exportações; não selecione tela com dados pessoais. Não há acesso amplo ao armazenamento. Dados do laboratório são temporários, compartilhe explicitamente antes de sair.
- Atualização permanece pelo link de Releases e instalação confirmada pelo Android. Não há download automático em segundo plano nem conexão de dados de mercado. A seleção visual da conta permanece candidata e todas as ordens desativadas.

## Strategy Engine 0.5

Pesquisa exclusivamente virtual offline, sem novas permissões e sem integração de ordens. Gráfico dos últimos 60 candles (eixo horizontal por barra, separador de lacunas). Exemplo de 1200 candles determinísticos totalmente sintéticos, distinto do teste de 4 candles. Mínimo de 200 candles, aquecimento de 60 por segmento contínuo. Seis regras fixas: EMA9/21, RSI14, MACD12/26/9, Bollinger20/2, rompimento20 com ATR14 e momentum5 com ATR14/EMA21. Sinal calculado apenas até o fechamento anterior; entrada na abertura seguinte e saída no fechamento da mesma barra. Não atravessa lacunas. Sem otimização; referência 70% e avaliação cronológica 30%, cada cenário com capital independente de 1000 unidades fictícias. Não constitui teste prospectivo.

Modelos separados: linear direcional com exposição fixa 100, perda bruta limitada à exposição por hipótese e custo ida-volta em bps; pagamento hipotético com stake 5 fixo ou recuperação de até dois estágios, teto de stake 30 e drawdown de fechamento 10%. Pagamento padrão 80%, custo stake 0%, custo linear 10 bps são hipóteses editáveis, não tarifas observadas. Não modela execução intrabar, financiamento, margem, liquidação, cotação da corretora ou slippage adicional. O estágio usa o resultado líquido; recuperação no próximo sinal elegível, sem ordem real. O teto ou capital insuficiente encerra o cenário; drawdown pode ultrapassar limite no último negócio. Ciclos interrompidos não são acertos. Probabilidades condicionais incluem denominador, sem inferência causal. Ranking descritivo somente por modelo e na avaliação, com 30 operações mínimas, não evidência de vantagem. JSON tem premissas, agregados, curva de saldo por operação e primeiras 40 operações por cenário; resultados sintéticos não avaliam rentabilidade. Dados importados continuam não verificados. Nenhum download automático em segundo plano.

## V0.6 — Central de oportunidades (replay offline)

Acesso ao scanner, laboratório e atualização no topo da tela principal. Sem novas permissões. O scanner recebe 2 a 8 séries de CSV autorizados, 600–5000 candles por série, horários UTC de abertura idênticos, intervalo comum de 1–3600 segundos, sem lacunas. Dados externos e sintéticos não podem ser misturados. Exemplo incorporado: seis séries de 2400 candles fictícios de 30 s. Digital e Perpétuos bloqueados por falta de modelo contratual. Os demais rótulos identificam apenas proxies: Blitz/Binárias usam pagamento hipotético por direção; Forex, Commodities, Criptomoedas, Ações, Índices e ETFs usam retorno linear hipotético sem alavancagem. Nenhum prazo, custo ou contrato da IQ Option é confirmado.

Seis regras fixas do motor V0.5 por série. Referência cronológica 70%, pontuações congeladas; cada regra exige 60 sinais, 15 em cada metade da referência e ambas positivas. Pontuação descritiva = média líquida por entrada menos dois erros-padrão estimados, não intervalo de confiança válido em séries dependentes. Avaliação nos 30% finais, até 240 minutos de tempo histórico. Escolhe no máximo uma entrada por barra, com maior pontuação positiva entre sinais elegíveis, excluindo direções conflitantes no mesmo mercado; pode não escolher nenhuma. Preço de saída só usado após a escolha. Risco compartilhado: 1000 unidades virtuais, exposição 5 fixa por entrada, verificação prévia da pior perda modelada, drawdown de fechamento 10%. Sem martingale no scanner; estudo separado no laboratório. Relatório inclui candidatos, bloqueios, todas as entradas virtuais, horários e saldo global. Não é teste prospectivo independente; nem sinal em tempo real, nem recomendação, nem integração com corretora. Importação de ticks, múltiplos horizontes assíncronos, payout dinâmico, bid/ask e coleta autorizada em tempo real ainda pendentes.
