# Configuração única da assinatura

Não compartilhe a senha, a chave privada ou o Base64 com ninguém. Não publique em arquivos, issues, chats ou no repositório. O repositório é público.

Em um computador Windows com PowerShell e os comandos nativos de certificado disponíveis, revise o arquivo `Preparar-Assinatura.ps1` e execute seu conteúdo localmente em uma sessão PowerShell comum. Não requer Python ou Java. Não altere a política de execução nem desative antivírus. O script foi preparado para Windows; ainda não foi testado em um Windows real. Caso não esteja disponível, utilize uma instalação local confiável do Java/keytool para gerar um PKCS12 de chave única RSA e certificado com validade de pelo menos 25 anos, exportar o certificado em DER e calcular SHA-256.

O script cria um PKCS12 protegido por senha em uma pasta privada LOCALAPPDATA, mais dois TXT. Guarde o PKCS12 e a senha em backup privado. Não recrie nem substitua a chave em atualizações futuras.

Abra https://github.com/marcosperuchi1/DT-IQ-OPTION/settings/secrets/actions e crie os três Repository secrets:
- DT_SIGNING_P12_B64: conteúdo de DT_SIGNING_P12_B64.txt
- DT_SIGNING_PASSWORD: senha escolhida
- DT_SIGNING_CERT_SHA256: conteúdo de DT_SIGNING_CERT_SHA256.txt

Copie diretamente para os campos de segredo do GitHub, não para arquivos do repositório. Use um computador confiável, evite clipboard sincronizado e exclua a cópia TXT Base64 depois de configurar os secrets. Conserve o P12 e a senha com segurança.

Depois da configuração, execute Compilar DT IQ Option APK, na branch main, uma vez. Se a verificação do certificado ou a publicação falhar, não crie outra chave; investigue o log sem divulgar segredos. Após sucesso, as próximas versões incrementadas podem ser publicadas automaticamente. A instalação inicial do DT assinado permanentemente exige substituir apenas o DT anterior; nunca desinstale a IQ Option. Mantenha Play Protect ativo. A assinatura não garante que o Android aceite a instalação.
