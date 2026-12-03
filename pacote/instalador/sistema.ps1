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

# Acha o processo Java que está rodando o estoque.jar DESTA pasta (e só ele).
function Obter-ProcessoSistema([string]$pasta) {
    $jar = Join-Path $pasta 'app\estoque.jar'
    @(Get-CimInstance Win32_Process -Filter "Name='java.exe'" -ErrorAction SilentlyContinue |
        Where-Object { $_.CommandLine -and $_.CommandLine.IndexOf($jar, [StringComparison]::OrdinalIgnoreCase) -ge 0 })
}

# Qualquer resposta HTTP (200, 302...) significa que o sistema está de pé.
function Sistema-Respondendo([int]$porta) {
    try {
        Invoke-WebRequest -Uri "http://localhost:$porta/login" -UseBasicParsing -TimeoutSec 3 | Out-Null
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
    $comGateway = @(Get-NetIPConfiguration -ErrorAction SilentlyContinue |
        Where-Object { $_.IPv4DefaultGateway -and $_.IPv4Address } | ForEach-Object { $_.IPv4Address.IPAddress })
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
