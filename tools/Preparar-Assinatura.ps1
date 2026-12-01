# Executar localmente no Windows PowerShell. Nao requer Python ou JDK.
# Nao envia dados pela rede e nao grava a senha em disco.
$ErrorActionPreference = 'Stop'
$folder = Join-Path $env:LOCALAPPDATA 'DT-ASSINATURA-PRIVADA'
$pfx = Join-Path $folder 'DT_RELEASE.p12'
$certFile = Join-Path $folder 'DT_RELEASE.cer'
if (Test-Path $pfx) { throw 'Ja existe uma chave. Nao substitua a chave permanente.' }
New-Item -ItemType Directory -Force -Path $folder | Out-Null
$pass = Read-Host 'Crie e guarde uma senha forte (minimo 16 caracteres)' -AsSecureString
if ($pass.Length -lt 16) { throw 'Senha curta. Use no minimo 16 caracteres.' }
$cert = New-SelfSignedCertificate -Type Custom -Subject 'CN=DT Market Vision Release' -KeyAlgorithm RSA -KeyLength 3072 -HashAlgorithm SHA256 -KeyUsage DigitalSignature -KeyExportPolicy Exportable -CertStoreLocation 'Cert:\CurrentUser\My' -NotAfter (Get-Date).AddYears(30)
Export-PfxCertificate -Cert $cert -FilePath $pfx -Password $pass -ChainOption EndEntityCertOnly -NoProperties -CryptoAlgorithmOption AES256_SHA256 | Out-Null
Export-Certificate -Cert $cert -FilePath $certFile -Type CERT | Out-Null
$hash = (Get-FileHash -Algorithm SHA256 -Path $certFile).Hash.ToLowerInvariant()
[IO.File]::WriteAllText((Join-Path $folder 'DT_SIGNING_CERT_SHA256.txt'), $hash)
[IO.File]::WriteAllText((Join-Path $folder 'DT_SIGNING_P12_B64.txt'), [Convert]::ToBase64String([IO.File]::ReadAllBytes($pfx)))
Write-Host 'Chave criada localmente. A senha nao foi exibida nem salva.'
Write-Host "Pasta privada: $folder"
Write-Host 'Guarde backup do P12 e da senha em locais privados. Nao publique estes arquivos.'
Write-Host 'No GitHub Actions Secrets, use o conteudo dos dois TXT e a senha criada.'
Write-Host 'Depois de configurar, apague o TXT Base64 redundante e preserve o P12.'
