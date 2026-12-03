# iniciar.ps1 - liga o sistema em segundo plano (sem janela) e espera a tela de login responder.
param(
    [string]$Pasta = (Split-Path -Parent $PSScriptRoot),
    [switch]$Silencioso   # usado pela tarefa automática do Windows
)

. (Join-Path $PSScriptRoot 'sistema.ps1')
$codigoSaida = 0

try {
    $cfg = Carregar-ConfigSistema $Pasta
    $porta = [int]$cfg['SERVER_PORT']
    $pastaLogs = Join-Path $Pasta 'dados\logs'
    New-Item -ItemType Directory -Force -Path $pastaLogs | Out-Null

    if (-not $Silencioso) { Escrever-Titulo "Ligando o Controle de Estoque SMT" }

    if (@(Obter-ProcessoSistema $Pasta).Count -gt 0) {
        Escrever-Ok "O sistema já está ligado."
    } else {
        if (Testar-Porta $porta) {
            Falhar "A porta $porta está ocupada por outro programa." "Feche o outro programa ou mude SERVER_PORT no config\estoque.env (e rode o 5_REDE_E_AUTOSTART.bat de novo)."
        }
        Garantir-Postgres $cfg

        # A senha do banco entra só no ambiente do processo do sistema (nunca na tela nem no log).
        Carregar-EnvNoProcesso $cfg
        $logApp = Join-Path $pastaLogs 'sistema.log'
        $logErro = Join-Path $pastaLogs 'sistema-erro.log'
        if (Test-Path $logApp) { Move-Item -Force $logApp (Join-Path $pastaLogs 'sistema-anterior.log') }
        if (Test-Path $logErro) { Move-Item -Force $logErro (Join-Path $pastaLogs 'sistema-erro-anterior.log') }

        $jar = Join-Path $Pasta 'app\estoque.jar'
        $processo = Start-Process -FilePath $cfg['ESTOQUE_JAVA'] -ArgumentList @('-jar', "`"$jar`"") `
            -WorkingDirectory $Pasta -WindowStyle Hidden -PassThru `
            -RedirectStandardOutput $logApp -RedirectStandardError $logErro
        Gravar-PidSistema $Pasta $processo   # usado pelo 3_PARAR e pelo 7_ATUALIZAR se o WMI do Windows estiver com defeito

        Escrever-Info "Aguardando o sistema ligar (até 2 minutos)..."
        if (-not (Esperar-Sistema $porta 120 $processo)) {
            Falhar "O sistema não ligou." "Abra dados\logs\sistema-erro.log e dados\logs\sistema.log e envie para quem cuida do sistema."
        }
        Escrever-Ok "Sistema ligado."
    }

    if (-not $Silencioso) {
        Write-Host ""
        Mostrar-Enderecos $porta
        Write-Host ""
        Escrever-Info "Para parar: 3_PARAR.bat.   Para ver o QR do celular: 4_ENDERECO.bat."
    }
}
catch {
    Write-Host ""
    Write-Host "  NÃO FOI POSSÍVEL LIGAR O SISTEMA" -ForegroundColor Red
    Write-Host ""
    Write-Host "  $($_.Exception.Message)" -ForegroundColor Red
    $codigoSaida = 1
}
if ($codigoSaida) { exit $codigoSaida }
