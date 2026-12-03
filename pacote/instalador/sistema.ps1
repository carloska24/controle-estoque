# sistema.ps1 - funções para ligar, desligar e achar o sistema (usado por iniciar, parar, endereço).
. (Join-Path $PSScriptRoot 'comum.ps1')

# Lê config\estoque.env e confere se está completo.
function Carregar-ConfigSistema([string]$pasta) {
    $arquivo = Join-Path $pasta 'config\estoque.env'
    if (-not (Test-Path -LiteralPath $arquivo)) {
        Falhar "O sistema ainda não foi instalado (não achei config\estoque.env)." "Rode primeiro o 1_INSTALAR.bat."
    }
    $cfg = Ler-ArquivoEnv $arquivo
    foreach ($chave in 'DB_PASSWORD', 'SERVER_PORT', 'ESTOQUE_JAVA') {
        if (-not $cfg[$chave]) { Falhar "O arquivo config\estoque.env está incompleto (falta $chave)." "Rode o 1_INSTALAR.bat de novo: ele não apaga seus dados." }
    }
    if (-not (Test-Path -LiteralPath $cfg['ESTOQUE_JAVA'])) {
        Falhar "O Java não está mais em $($cfg['ESTOQUE_JAVA'])." "Instale o Java 21 e rode o 1_INSTALAR.bat de novo."
    }
    return $cfg
}

# Arquivo onde o iniciar.ps1 anota o número (PID) e a hora de início do Java do sistema.
function Caminho-PidSistema([string]$pasta) { Join-Path $pasta 'dados\sistema.pid' }

function Gravar-PidSistema([string]$pasta, $processo) {
    New-Item -ItemType Directory -Force -Path (Join-Path $pasta 'dados') | Out-Null
    $inicio = $processo.StartTime.ToUniversalTime().Ticks
    [IO.File]::WriteAllText((Caminho-PidSistema $pasta), "$($processo.Id)|$inicio")
}

# Plano B para achar o sistema sem WMI: confere o PID anotado. Só vale se ainda for um "java"
# que começou na hora anotada (evita parar outro programa que tenha reaproveitado o número).
function Obter-ProcessoPeloPid([string]$pasta) {
    $arquivo = Caminho-PidSistema $pasta
    if (-not (Test-Path -LiteralPath $arquivo)) { return @() }
    try {
        $partes = ([IO.File]::ReadAllText($arquivo)).Trim().Split('|')
        $p = Get-Process -Id ([int]$partes[0]) -ErrorAction Stop
        $diferenca = [math]::Abs($p.StartTime.ToUniversalTime().Ticks - [long]$partes[1])
        if ($p.ProcessName -eq 'java' -and $diferenca -lt 50000000) {   # 5 segundos (em "ticks")
            return @([pscustomobject]@{ ProcessId = $p.Id })
        }
    } catch { }
    return @()
}

# Acha o processo Java que está rodando o estoque.jar DESTA pasta (e só ele).
# Primeiro pela linha de comando (WMI); se o WMI estiver com defeito ou não enxergar, pelo PID anotado.
function Obter-ProcessoSistema([string]$pasta) {
    $jar = Join-Path $pasta 'app\estoque.jar'
    $achados = @()
    try {
        $achados = @(Get-CimInstance Win32_Process -Filter "Name='java.exe'" -ErrorAction Stop |
            Where-Object { $_.CommandLine -and $_.CommandLine.IndexOf($jar, [StringComparison]::OrdinalIgnoreCase) -ge 0 })
    } catch { }
    if ($achados.Count -gt 0) { return $achados }
    return @(Obter-ProcessoPeloPid $pasta)
}

# Roda outro script .ps1 deste pacote e espera terminar, devolvendo o código de saída.
# (Não usa pipe: o sistema, ao ligar, herdaria o pipe e a chamada nunca terminaria.)
function Rodar-Script([string]$nome, [string[]]$parametros) {
    $argumentos = @('-NoProfile', '-ExecutionPolicy', 'Bypass', '-File', "`"$(Join-Path $PSScriptRoot $nome)`"") +
        @($parametros | ForEach-Object { if ($_ -match '\s') { "`"$_`"" } else { $_ } })
    $p = Start-Process -FilePath 'powershell.exe' -ArgumentList $argumentos -WindowStyle Hidden -PassThru
    $p.WaitForExit()   # espera só este script (o -Wait esperaria também o sistema, que fica ligado)
    return $p.ExitCode
}

# Qualquer resposta HTTP (200, 302...) significa que o sistema está de pé.
# Usa HttpWebRequest (.NET) em vez de Invoke-WebRequest: no instalador, que grava um log da tela,
# uma tentativa que dá "tempo esgotado" enquanto o sistema sobe não aparece no log como se fosse erro.
function Sistema-Respondendo([int]$porta) {
    if (-not (Testar-Porta $porta 500)) { return $false }   # porta fechada: responde na hora
    try {
        $pedido = [System.Net.HttpWebRequest]::Create("http://localhost:$porta/login")
        $pedido.Timeout = 3000
        $pedido.AllowAutoRedirect = $false
        $resposta = $pedido.GetResponse()
        $resposta.Close()
        return $true
    } catch [System.Net.WebException] {
        return ($null -ne $_.Exception.Response)
    } catch { return $false }
}

function Esperar-Sistema([int]$porta, [int]$segundos, $processo = $null) {
    for ($i = 0; $i -lt $segundos; $i++) {
        if ($processo -and $processo.HasExited) { return $false }
        if (Sistema-Respondendo $porta) { return $true }
        Start-Sleep -Seconds 1
    }
    return $false
}

# Liga o serviço do PostgreSQL se estiver parado e espera a porta responder.
function Garantir-Postgres($cfg) {
    $porta = [int]$(if ($cfg['ESTOQUE_PG_PORTA']) { $cfg['ESTOQUE_PG_PORTA'] } else { 5432 })
    if (Testar-Porta $porta) { return }
    $servico = Get-Service -Name 'postgresql*' -ErrorAction SilentlyContinue | Select-Object -First 1
    if ($servico -and $servico.Status -ne 'Running') {
        Escrever-Info "Ligando o PostgreSQL ($($servico.Name))..."
        try { Start-Service -Name $servico.Name } catch { }
    }
    for ($i = 0; $i -lt 60; $i++) {
        if (Testar-Porta $porta) { return }
        Start-Sleep -Seconds 1
    }
    Falhar "O PostgreSQL não respondeu na porta $porta." "Abra 'Serviços' do Windows, procure 'postgresql-x64-18' e clique em Iniciar."
}

# Endereços de rede "de verdade" (Wi-Fi/cabo), deixando de fora adaptadores virtuais (WSL, VirtualBox...).
function Obter-EnderecosUteis {
    $todos = @(Obter-EnderecosRede)
    $reais = @($todos | Where-Object { $_.Adaptador -notmatch 'WSL|Virtual|VMware|Hyper-V|Bluetooth|Loopback|vEthernet' -and $_.IP -notlike '192.168.56.*' })
    if ($reais.Count -eq 0) { $reais = $todos }
    # O adaptador que tem "gateway padrão" é o que sai para a rede/Internet: vai primeiro (é o do QR code).
    $comGateway = @(Obter-IPsComGateway)
    return @($reais | Sort-Object { if ($comGateway -contains $_.IP) { 0 } else { 1 } })
}

function Mostrar-Enderecos([int]$porta) {
    Escrever-Info "Neste PC:                  http://localhost:$porta"
    $uteis = @(Obter-EnderecosUteis)
    if ($uteis.Count -eq 0) {
        Escrever-Aviso "Não achei rede neste PC. Conecte o cabo ou o Wi-Fi para outros aparelhos acessarem."
        return
    }
    Escrever-Info "Outros PCs e celulares (mesma rede/Wi-Fi):"
    foreach ($e in $uteis) { Escrever-Info "     http://$($e.IP):$porta    ($($e.Adaptador))" }
}

# ----------------------------------------------------------------------
# Backup
# ----------------------------------------------------------------------
function Achar-Programa-Postgres($cfg, [string]$nome) {
    $bin = $cfg['ESTOQUE_PG_BIN']
    if (-not $bin -or -not (Test-Path (Join-Path $bin $nome))) { $bin = Achar-PastaBinPostgres }
    if (-not $bin) { Falhar "Não achei o programa $nome do PostgreSQL." "Confira se o PostgreSQL está instalado." }
    return (Join-Path $bin $nome)
}

function Valor-Config($cfg, [string]$chave, [string]$padrao) {
    if ($cfg[$chave]) { return $cfg[$chave] } else { return $padrao }
}

# Faz o backup do banco (pg_dump) e das fotos. Devolve os caminhos dos arquivos criados.
# $prefixo: 'estoque' no backup normal; outro nome nos backups de segurança.
function Fazer-Backup($cfg, [string]$pasta, [string]$prefixo = 'estoque') {
    $pgDump    = Achar-Programa-Postgres $cfg 'pg_dump.exe'
    $pgRestore = Achar-Programa-Postgres $cfg 'pg_restore.exe'
    $porta   = Valor-Config $cfg 'ESTOQUE_PG_PORTA' '5432'
    $banco   = Valor-Config $cfg 'ESTOQUE_DB_NOME' 'estoque'
    $usuario = Valor-Config $cfg 'ESTOQUE_DB_USUARIO' 'estoque_app'
    $dias    = [int](Valor-Config $cfg 'ESTOQUE_BACKUP_DIAS' '30')

    $pastaBackup = Join-Path $pasta 'dados\backup'
    New-Item -ItemType Directory -Force -Path $pastaBackup | Out-Null
    $carimbo = Get-Date -Format 'yyyy-MM-dd_HH-mm-ss'
    $dump = Join-Path $pastaBackup "$prefixo-$carimbo.dump"

    Garantir-Postgres $cfg
    $env:PGPASSWORD = $cfg['DB_PASSWORD']
    try {
        $r = Executar-Programa $pgDump @('-h', '127.0.0.1', '-p', $porta, '-U', $usuario, '-d', $banco, '-w', '-Fc', '--no-owner', '-f', $dump)
        if ($r.Codigo -ne 0) {
            Remove-Item -LiteralPath $dump -Force -ErrorAction SilentlyContinue
            Falhar "O backup do banco falhou: $($r.Saida)"
        }
        # Confere se o arquivo é legível (um backup que não abre não serve).
        $lista = Executar-Programa $pgRestore @('--list', $dump)
        if ($lista.Codigo -ne 0 -or -not (Test-Path -LiteralPath $dump) -or (Get-Item -LiteralPath $dump).Length -lt 1024) {
            Falhar "O arquivo de backup foi criado, mas não passou na conferência." "Rode de novo e, se repetir, envie dados\logs para quem cuida do sistema."
        }
    } finally { Remove-Item Env:PGPASSWORD -ErrorAction SilentlyContinue }
    Escrever-Ok ("Banco salvo: {0}  ({1:N1} MB)" -f (Split-Path -Leaf $dump), ((Get-Item -LiteralPath $dump).Length / 1MB))

    # Fotos
    $pastaFotos = Valor-Config $cfg 'ESTOQUE_FOTOS_PASTA' (Join-Path $pasta 'dados\fotos')
    $zip = $null
    if ((Test-Path -LiteralPath $pastaFotos) -and @(Get-ChildItem -LiteralPath $pastaFotos -Recurse -File -ErrorAction SilentlyContinue).Count -gt 0) {
        $zip = Join-Path $pastaBackup "$prefixo-$carimbo-fotos.zip"
        Compress-Archive -Path (Join-Path $pastaFotos '*') -DestinationPath $zip -CompressionLevel Optimal
        Escrever-Ok ("Fotos salvas: {0}  ({1:N1} MB)" -f (Split-Path -Leaf $zip), ((Get-Item -LiteralPath $zip).Length / 1MB))
    } else {
        Escrever-Info "Ainda não há fotos para guardar."
    }

    # Cópia em outro local (pendrive, disco de rede...), se configurada.
    $extra = $cfg['ESTOQUE_BACKUP_EXTRA']
    if ($extra) {
        try {
            New-Item -ItemType Directory -Force -Path $extra | Out-Null
            Copy-Item -LiteralPath $dump -Destination $extra -Force
            if ($zip) { Copy-Item -LiteralPath $zip -Destination $extra -Force }
            Escrever-Ok "Cópia extra feita em: $extra"
        } catch {
            Escrever-Aviso "Não consegui copiar para '$extra': $($_.Exception.Message)"
        }
    }

    # Limpeza: apaga o que passou de $dias dias, mas nunca o backup mais recente.
    $limite = (Get-Date).AddDays(-$dias)
    $dumps = @(Get-ChildItem -LiteralPath $pastaBackup -Filter '*.dump' | Sort-Object LastWriteTime -Descending)
    if ($dumps.Count -gt 1) {
        foreach ($velho in ($dumps | Select-Object -Skip 1 | Where-Object { $_.LastWriteTime -lt $limite })) {
            $base = $velho.BaseName
            Remove-Item -LiteralPath $velho.FullName -Force -ErrorAction SilentlyContinue
            Remove-Item -LiteralPath (Join-Path $pastaBackup "$base-fotos.zip") -Force -ErrorAction SilentlyContinue
            Escrever-Info "Backup antigo apagado: $($velho.Name)"
        }
    }
    return [pscustomobject]@{ Dump = $dump; Fotos = $zip }
}
