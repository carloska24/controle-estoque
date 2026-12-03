# comum.ps1 - funções usadas pelos scripts do pacote (instalar, iniciar, parar...).
# Este arquivo não faz nada sozinho: os outros scripts o carregam com ". comum.ps1".

$ErrorActionPreference = 'Stop'

# ----------------------------------------------------------------------
# Mensagens na tela
# ----------------------------------------------------------------------
function Escrever-Titulo($texto) { Write-Host ""; Write-Host "=== $texto ===" -ForegroundColor Cyan }
function Escrever-Ok($texto)     { Write-Host "  [OK] $texto" -ForegroundColor Green }
function Escrever-Aviso($texto)  { Write-Host "  [!]  $texto" -ForegroundColor Yellow }
function Escrever-Info($texto)   { Write-Host "       $texto" }

# Para a execução com uma mensagem clara (quem chama mostra e sai com código 1).
function Falhar([string]$mensagem, [string]$dica = '') {
    $texto = $mensagem
    if ($dica) { $texto += "`n`n  O que fazer: $dica" }
    throw $texto
}

# ----------------------------------------------------------------------
# Programas externos (a saída de erro de um .exe não pode derrubar o script)
# ----------------------------------------------------------------------
function Executar-Programa([string]$exe, [string[]]$argumentos) {
    $anterior = $ErrorActionPreference
    $ErrorActionPreference = 'Continue'
    try {
        $saida = & $exe @argumentos 2>&1 | ForEach-Object { "$_" }
        $codigo = $LASTEXITCODE
    } finally {
        $ErrorActionPreference = $anterior
    }
    [pscustomobject]@{ Codigo = $codigo; Saida = (($saida -join "`n").Trim()) }
}

# ----------------------------------------------------------------------
# Java 21 (ou mais novo)
# ----------------------------------------------------------------------
function Obter-VersaoJava([string]$exe) {
    if (-not (Test-Path -LiteralPath $exe)) { return 0 }
    $r = Executar-Programa $exe @('-version')
    if ($r.Saida -match 'version "(\d+)') { return [int]$Matches[1] }
    return 0
}

function Achar-Java {
    $candidatos = New-Object System.Collections.Generic.List[string]
    if ($env:ESTOQUE_JAVA) { $candidatos.Add($env:ESTOQUE_JAVA) }
    if ($env:JAVA_HOME)    { $candidatos.Add((Join-Path $env:JAVA_HOME 'bin\java.exe')) }
    $noPath = Get-Command java.exe -ErrorAction SilentlyContinue
    if ($noPath) { $candidatos.Add($noPath.Source) }

    $padroes = @(
        "$env:ProgramFiles\Eclipse Adoptium\*\bin\java.exe",
        "$env:ProgramFiles\Microsoft\jdk-*\bin\java.exe",
        "$env:ProgramFiles\Java\*\bin\java.exe",
        "$env:ProgramFiles\Amazon Corretto\*\bin\java.exe",
        "$env:ProgramFiles\Zulu\*\bin\java.exe",
        "$env:ProgramFiles\BellSoft\*\bin\java.exe",
        "$env:USERPROFILE\.jdks\*\bin\java.exe"
    )
    foreach ($p in $padroes) {
        Get-ChildItem -Path $p -ErrorAction SilentlyContinue | ForEach-Object { $candidatos.Add($_.FullName) }
    }

    # Quem ganha: 1) Java fora da pasta de usuário (Arquivos de Programas), porque o início automático
    # roda como SYSTEM e não é garantido que ache um Java dentro de C:\Users; 2) a versão 21 (a que o
    # sistema foi feito para usar) antes das mais novas; 3) a versão mais nova entre as restantes.
    $validos = foreach ($exe in ($candidatos | Select-Object -Unique)) {
        $versao = Obter-VersaoJava $exe
        if ($versao -ge 21) {
            [pscustomobject]@{
                Caminho = $exe; Versao = $versao
                DentroDoPerfil = ($exe -like '*\Users\*')
            }
        }
    }
    $melhor = @($validos | Sort-Object @{ Expression = { $_.DentroDoPerfil } },
        @{ Expression = { $_.Versao -ne 21 } }, @{ Expression = { $_.Versao }; Descending = $true }) | Select-Object -First 1
    return $melhor   # $null se não houver Java 21 ou mais novo
}

# ----------------------------------------------------------------------
# PostgreSQL
# ----------------------------------------------------------------------
# Devolve a pasta "bin" do PostgreSQL mais novo instalado (onde estão psql e pg_dump).
function Achar-PastaBinPostgres {
    if ($env:ESTOQUE_PG_BIN -and (Test-Path (Join-Path $env:ESTOQUE_PG_BIN 'psql.exe'))) { return $env:ESTOQUE_PG_BIN }
    $instalados = Get-ChildItem -Path "$env:ProgramFiles\PostgreSQL\*\bin\psql.exe" -ErrorAction SilentlyContinue |
        Sort-Object { [int](($_.Directory.Parent.Name) -replace '\D', '') } -Descending
    if ($instalados) { return $instalados[0].Directory.FullName }
    $noPath = Get-Command psql.exe -ErrorAction SilentlyContinue
    if ($noPath) { return (Split-Path -Parent $noPath.Source) }
    return $null
}

# Roda um comando SQL e devolve Codigo/Saida. A senha vem da variável PGPASSWORD do processo.
function Rodar-Sql([string]$pastaBin, [int]$porta, [string]$usuario, [string]$banco, [string]$sql) {
    Executar-Programa (Join-Path $pastaBin 'psql.exe') @(
        '-h', '127.0.0.1', '-p', "$porta", '-U', $usuario, '-d', $banco,
        '-w', '-X', '-q', '-t', '-A', '-v', 'ON_ERROR_STOP=1', '-c', $sql)
}

function Rodar-ArquivoSql([string]$pastaBin, [int]$porta, [string]$usuario, [string]$banco, [string]$arquivo) {
    Executar-Programa (Join-Path $pastaBin 'psql.exe') @(
        '-h', '127.0.0.1', '-p', "$porta", '-U', $usuario, '-d', $banco,
        '-w', '-X', '-q', '-v', 'ON_ERROR_STOP=1', '-f', $arquivo)
}

function Testar-Porta([int]$porta, [int]$esperaMs = 2000) {
    $cliente = New-Object System.Net.Sockets.TcpClient
    try {
        $tentativa = $cliente.BeginConnect('127.0.0.1', $porta, $null, $null)
        if (-not $tentativa.AsyncWaitHandle.WaitOne($esperaMs)) { return $false }
        $cliente.EndConnect($tentativa)
        return $true
    } catch { return $false } finally { $cliente.Close() }
}

# ----------------------------------------------------------------------
# Senhas
# ----------------------------------------------------------------------
# Lê uma senha sem mostrar na tela.
function Ler-SenhaOculta([string]$pergunta) {
    $segura = Read-Host -Prompt $pergunta -AsSecureString
    $ponteiro = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($segura)
    try { return [Runtime.InteropServices.Marshal]::PtrToStringBSTR($ponteiro) }
    finally { [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($ponteiro) }
}

# Senha aleatória forte (24 caracteres, só letras e números: não quebra SQL nem .bat).
function Nova-SenhaAleatoria {
    $letras = 'abcdefghijkmnopqrstuvwxyzABCDEFGHJKLMNPQRSTUVWXYZ23456789'
    $bytes = New-Object byte[] 24
    $gerador = [Security.Cryptography.RandomNumberGenerator]::Create()
    $gerador.GetBytes($bytes)
    $gerador.Dispose()
    return (-join ($bytes | ForEach-Object { $letras[$_ % $letras.Length] }))
}

# ----------------------------------------------------------------------
# Arquivo de configuração local (config\estoque.env): CHAVE=VALOR por linha
# ----------------------------------------------------------------------
function Ler-ArquivoEnv([string]$caminho) {
    $valores = [ordered]@{}
    if (Test-Path -LiteralPath $caminho) {
        foreach ($linha in [IO.File]::ReadAllLines($caminho)) {
            if ($linha -match '^\s*([A-Za-z_][A-Za-z0-9_]*)=(.*)$') { $valores[$Matches[1]] = $Matches[2].Trim() }
        }
    }
    return $valores
}

function Gravar-ArquivoEnv([string]$caminho, $valores) {
    $linhas = @(
        '# Configuração local do Estoque SMT. NÃO compartilhe, NÃO envie por e-mail e NÃO coloque no Git:',
        '# este arquivo contém a senha do banco de dados.'
    )
    foreach ($chave in $valores.Keys) { $linhas += "$chave=$($valores[$chave])" }
    [IO.File]::WriteAllLines($caminho, $linhas, (New-Object Text.UTF8Encoding($false)))
}

# Só o usuário atual, os Administradores e o sistema conseguem ler o arquivo.
function Restringir-Acesso([string]$caminho) {
    $r = Executar-Programa 'icacls.exe' @($caminho, '/inheritance:r', '/grant:r',
        "$($env:USERNAME):(R,W)", '*S-1-5-32-544:(F)', '*S-1-5-18:(F)')
    return ($r.Codigo -eq 0)
}

function Carregar-EnvNoProcesso($valores) {
    foreach ($chave in $valores.Keys) { [Environment]::SetEnvironmentVariable($chave, $valores[$chave], 'Process') }
}

# ----------------------------------------------------------------------
# Rede
# ----------------------------------------------------------------------
# Endereços IPv4 deste PC na rede (ignora o 127.0.0.1 e os 169.254.x.x sem rede).
# Usa a biblioteca do .NET (NetworkInterface) em vez de Get-NetIPAddress: ela não depende do
# provedor WMI de rede do Windows, que em alguns PCs está com defeito ("Classe inválida"),
# e também não muda com o idioma do Windows (como mudaria o texto do ipconfig).
function Obter-EnderecosRede {
    foreach ($placa in [System.Net.NetworkInformation.NetworkInterface]::GetAllNetworkInterfaces()) {
        if ($placa.OperationalStatus -ne 'Up' -or $placa.NetworkInterfaceType -eq 'Loopback') { continue }
        foreach ($end in $placa.GetIPProperties().UnicastAddresses) {
            if ($end.Address.AddressFamily -ne 'InterNetwork') { continue }
            $ip = $end.Address.ToString()
            if ($ip -like '127.*' -or $ip -like '169.254.*') { continue }
            [pscustomobject]@{ IP = $ip; Adaptador = $placa.Name }
        }
    }
}

# IPs dos adaptadores que têm "gateway padrão" (os que saem para a rede/Internet).
function Obter-IPsComGateway {
    foreach ($placa in [System.Net.NetworkInformation.NetworkInterface]::GetAllNetworkInterfaces()) {
        if ($placa.OperationalStatus -ne 'Up') { continue }
        $props = $placa.GetIPProperties()
        $temGateway = @($props.GatewayAddresses | Where-Object { $_.Address.AddressFamily -eq 'InterNetwork' -and $_.Address.ToString() -ne '0.0.0.0' }).Count -gt 0
        if (-not $temGateway) { continue }
        foreach ($end in $props.UnicastAddresses) {
            if ($end.Address.AddressFamily -eq 'InterNetwork') { $end.Address.ToString() }
        }
    }
}
