# rede.ps1 - libera a porta no firewall (só rede privada) e liga o sistema junto com o Windows.
# Precisa de administrador. Use -Remover para desfazer as duas coisas.
param(
    [string]$Pasta = (Split-Path -Parent $PSScriptRoot),
    [switch]$Remover
)

. (Join-Path $PSScriptRoot 'sistema.ps1')
$codigoSaida = 0
$NomeRegra  = 'Estoque SMT (acesso pela rede)'
$NomeTarefa = 'Estoque SMT - iniciar com o Windows'
$NomeTarefaBackup = 'Estoque SMT - backup diario'

try {
    $admin = ([Security.Principal.WindowsPrincipal][Security.Principal.WindowsIdentity]::GetCurrent()).IsInRole([Security.Principal.WindowsBuiltInRole]::Administrator)
    if (-not $admin) { Falhar "Este passo precisa de administrador." "Clique com o botão direito no 5_REDE_E_AUTOSTART.bat e escolha 'Executar como administrador'." }

    if ($Remover) {
        Escrever-Titulo "Removendo firewall e início automático"
        Get-NetFirewallRule -DisplayName $NomeRegra -ErrorAction SilentlyContinue | Remove-NetFirewallRule
        Escrever-Ok "Regra de firewall removida."
        if (Get-ScheduledTask -TaskName $NomeTarefa -ErrorAction SilentlyContinue) { Unregister-ScheduledTask -TaskName $NomeTarefa -Confirm:$false }
        if (Get-ScheduledTask -TaskName $NomeTarefaBackup -ErrorAction SilentlyContinue) { Unregister-ScheduledTask -TaskName $NomeTarefaBackup -Confirm:$false }
        Escrever-Ok "Início automático e backup diário removidos."
        return
    }

    $cfg = Carregar-ConfigSistema $Pasta
    $porta = [int]$cfg['SERVER_PORT']

    # ---- Firewall ----
    Escrever-Titulo "1/3  Liberando a porta $porta no firewall"
    Get-NetFirewallRule -DisplayName $NomeRegra -ErrorAction SilentlyContinue | Remove-NetFirewallRule
    New-NetFirewallRule -DisplayName $NomeRegra -Direction Inbound -Action Allow -Protocol TCP -LocalPort $porta -Profile Private, Domain | Out-Null
    Escrever-Ok "Porta $porta liberada para a rede PRIVADA e de domínio (não para redes públicas)."

    $publicas = @(Get-NetConnectionProfile -ErrorAction SilentlyContinue | Where-Object { $_.NetworkCategory -eq 'Public' })
    foreach ($rede in $publicas) {
        Escrever-Aviso "A rede '$($rede.Name)' está como PÚBLICA: celulares e outros PCs não vão conseguir acessar."
        Escrever-Info "Para mudar: Configurações > Rede e Internet > (sua rede) > Perfil de rede > Privada."
        Escrever-Info "Só faça isso se for a rede da empresa. Em caso de dúvida, pergunte à TI."
    }

    # ---- Início automático ----
    Escrever-Titulo "2/3  Ligar o sistema junto com o Windows"
    $script = Join-Path $PSScriptRoot 'iniciar.ps1'
    $acao = New-ScheduledTaskAction -Execute 'powershell.exe' `
        -Argument "-NoProfile -ExecutionPolicy Bypass -WindowStyle Hidden -File `"$script`" -Silencioso"
    $gatilho = New-ScheduledTaskTrigger -AtStartup
    $gatilho.Delay = 'PT1M'    # espera 1 minuto: dá tempo do PostgreSQL e da rede subirem
    $principal = New-ScheduledTaskPrincipal -UserId 'SYSTEM' -LogonType ServiceAccount -RunLevel Highest
    $config = New-ScheduledTaskSettingsSet -StartWhenAvailable -AllowStartIfOnBatteries -DontStopIfGoingOnBatteries `
        -ExecutionTimeLimit (New-TimeSpan -Minutes 10) -RestartCount 3 -RestartInterval (New-TimeSpan -Minutes 1)
    Register-ScheduledTask -TaskName $NomeTarefa -Action $acao -Trigger $gatilho -Principal $principal -Settings $config -Force | Out-Null
    Escrever-Ok "Pronto: o sistema liga sozinho 1 minuto depois do Windows iniciar (ninguém precisa entrar)."

    $javaCaminho = $cfg['ESTOQUE_JAVA']
    if ($javaCaminho -like "$env:USERPROFILE*") {
        Escrever-Aviso "O Java está dentro da pasta do seu usuário; o início automático pode não achá-lo."
        Escrever-Info "Prefira instalar o Java 21 em 'Arquivos de Programas' e rodar o 1_INSTALAR.bat de novo."
    }
    # ---- Backup diário ----
    Escrever-Titulo "3/3  Backup automático todo dia"
    $hora = if ($cfg['ESTOQUE_BACKUP_HORA'] -match '^\d{1,2}:\d{2}$') { $cfg['ESTOQUE_BACKUP_HORA'] } else { '22:00' }
    $scriptBackup = Join-Path $PSScriptRoot 'backup.ps1'
    $acaoBackup = New-ScheduledTaskAction -Execute 'powershell.exe' `
        -Argument "-NoProfile -ExecutionPolicy Bypass -WindowStyle Hidden -File `"$scriptBackup`" -Silencioso"
    $gatilhoBackup = New-ScheduledTaskTrigger -Daily -At $hora
    $configBackup = New-ScheduledTaskSettingsSet -StartWhenAvailable -AllowStartIfOnBatteries -DontStopIfGoingOnBatteries `
        -ExecutionTimeLimit (New-TimeSpan -Hours 1)
    Register-ScheduledTask -TaskName $NomeTarefaBackup -Action $acaoBackup -Trigger $gatilhoBackup -Principal $principal -Settings $configBackup -Force | Out-Null
    Escrever-Ok "Backup todo dia às $hora (se o PC estiver desligado, roda assim que ligar). Guarda os últimos $(if ($cfg['ESTOQUE_BACKUP_DIAS']) { $cfg['ESTOQUE_BACKUP_DIAS'] } else { 30 }) dias."

    Write-Host ""
    Escrever-Info "Para desfazer: execute  powershell -File instalador\rede.ps1 -Remover  (como administrador)."
}
catch {
    Write-Host ""
    Write-Host "  $($_.Exception.Message)" -ForegroundColor Red
    $codigoSaida = 1
}
if ($codigoSaida) { exit $codigoSaida }
