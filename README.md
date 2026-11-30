# DT-IQ-OPTION

## DT IQ Option Android 0.1.1 — Diagnóstico

Protótipo somente leitura. Não envia ordens, não comprova que a conta demo está selecionada e não possui permissão INTERNET. Não é certificado pela IQ Option. O acesso aos controles é temporário, voluntário e limitado aos pacotes autorizados. Nenhum texto bruto, valor de saldo, preço ou senha é registrado.

## Compilar no GitHub Actions

1. Na aba Actions, abra **Compilar DT IQ Option APK**. Uma compilação é iniciada por alterações nos arquivos do projeto na branch main. Também é possível usar **Run workflow** para iniciar manualmente.
2. Quando a execução estiver verde, baixe o artefato **DT_IQ_OPTION_ANDROID_0_1_1_DIAGNOSTICO** em Artifacts.
3. Extraia o ZIP: ele contém o APK, SHA256SUMS.txt e permissoes.txt. O artefato expira em 14 dias.
4. A assinatura é descartável, criada no runner para teste. Uma nova compilação usa uma chave diferente; não é possível atualizar por cima de uma instalação anterior com assinatura diferente.
5. Instale somente se confiar no código e o Android permitir. Não contorne as proteções do aparelho. O GitHub Actions está sujeito às regras, limites e possíveis custos do seu plano.

## Diagnóstico no Android

Selecione manualmente a conta de prática na IQ Option e abra o DT. Leia o aviso e, se concordar, habilite o serviço DT Demo em acessibilidade. Autorize a observação de até 45 segundos, abra a variante instalada da IQ Option e mantenha a tela de prática aberta. Volte ao DT e toque em **Compartilhar relatório JSON** para abrir o menu nativo do Android. Escolha o destinatário e o aplicativo (WhatsApp, e-mail etc.). Também é possível salvar o JSON localmente. Desative o serviço de acessibilidade ao terminar. O DT não envia dados automaticamente: o provedor local não é exportado e concede apenas acesso de leitura ao arquivo escolhido. Cópias temporárias antigas são removidas na próxima exportação; Apagar relatório remove as cópias locais. A exclusão não apaga arquivos já enviados a outros aplicativos.

Não publique relatórios, capturas de tela, tokens, chaves ou credenciais neste repositório. Recomenda-se torná-lo privado para o desenvolvimento futuro.

## Limitações

Os testes Java de rótulos não substituem a verificação em um aparelho real. Nenhuma operação real ou demo é executada. O martingale G0/G1/G2 e demais estratégias permanecem no planejamento. Qualquer integração de ordens depende de autorização da plataforma e de isolamento confiável da conta real.
