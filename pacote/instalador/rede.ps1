# rede.ps1 - libera a porta no firewall (só rede privada) e liga o sistema junto com o Windows.
# Precisa de administrador. Use -Remover para desfazer as duas coisas.
#
# Cada passo tenta primeiro os comandos "modernos" do PowerShell (New-NetFirewallRule,
# Register-ScheduledTask). Em alguns PCs o provedor WMI de rede do Windows está com defeito
# (erro "Classe inválida", 0x80041010) e esses comandos falham. Nesse caso o script usa
# os programas clássicos netsh e schtasks, que não dependem do WMI.
param(
    [string]$Pasta = (Split-Path -Parent $PSScriptRoot),
    [switch]$Remover
)

. (Join-Path $PSScriptRoot 'sistema.ps1')
$codigoSaida = 0
$NomeRegra  = 'Estoque SMT (acesso pela rede)'
$NomeTarefa = 'Estoque SMT - iniciar com o Windows'
$NomeTarefaBackup = 'Estoque SMT - backup diario'

# Só para testes: ESTOQUE_FORCAR_PLANO_B=1 faz o script pular os comandos modernos.
function Forcar-PlanoB { if ($env:ESTOQUE_FORCAR_PLANO_B) { throw 'Plano B forçado (teste).' } }

# ---- Firewall ----
function Remover-RegraFirewall([string]$nome) {
    try {
        Forcar-PlanoB
        Get-NetFirewallRule -DisplayName $nome -ErrorAction Stop | Remove-NetFirewallRule -ErrorAction Stop
    } catch {
        # netsh devolve erro se a regra não existe: tudo bem, o objetivo é ela não existir.
        Executar-Programa 'netsh.exe' @('advfirewall', 'firewall', 'delete', 'rule', "name=$nome") | Out-Null
    }
}

# Devolve 'cmdlet' ou 'netsh' (qual caminho funcionou).
function Criar-RegraFirewall([string]$nome, [int]$porta) {
    try {
        Forcar-PlanoB
        Get-NetFirewallRule -DisplayName $nome -ErrorAction SilentlyContinue | Remove-NetFirewallRule -ErrorAction Stop
        New-NetFirewallRule -DisplayName $nome -Direction Inbound -Action Allow -Protocol TCP -LocalPort $porta `
            -Profile Private, Domain -ErrorAction Stop | Out-Null
        return 'cmdlet'
    } catch {
        Executar-Programa 'netsh.exe' @('advfirewall', 'firewall', 'delete', 'rule', "name=$nome") | Out-Null
        $r = Executar-Programa 'netsh.exe' @('advfirewall', 'firewall', 'add', 'rule', "name=$nome", 'dir=in',
            'action=allow', 'protocol=TCP', "localport=$porta", 'profile=private,domain')
        if ($r.Codigo -ne 0) { Falhar "Não consegui liberar a porta $porta no firewall: $($r.Saida)" }
        return 'netsh'
    }
}

# ---- Tarefas agendadas ----
function Remover-Tarefa([string]$nome) {
    try {
        Forcar-PlanoB
        if (Get-ScheduledTask -TaskName $nome -ErrorAction Stop) { Unregister-ScheduledTask -TaskName $nome -Confirm:$false -ErrorAction Stop }
    } catch {
        Executar-Programa 'schtasks.exe' @('/Delete', '/TN', $nome, '/F') | Out-Null
    }
}

# $quando: 'inicio' (1 minuto depois de o Windows ligar) ou 'diario' (todo dia em $hora).
# Roda como SYSTEM, sem precisar de ninguém logado. Devolve 'cmdlet' ou 'schtasks'.
function Criar-Tarefa([string]$nome, [string]$script, [string]$quando, [string]$hora = '22:00') {
    $argumentoPs = "-NoProfile -ExecutionPolicy Bypass -WindowStyle Hidden -File `"$script`" -Silencioso"
    try {
        Forcar-PlanoB
        $acao = New-ScheduledTaskAction -Execute 'powershell.exe' -Argument $argumentoPs
        $principal = New-ScheduledTaskPrincipal -UserId 'SYSTEM' -LogonType ServiceAccount -RunLevel Highest
        if ($quando -eq 'inicio') {
            $gatilho = New-ScheduledTaskTrigger -AtStartup
            $gatilho.Delay = 'PT1M'    # espera 1 minuto: dá tempo do PostgreSQL e da rede subirem
            $config = New-ScheduledTaskSettingsSet -StartWhenAvailable -AllowStartIfOnBatteries -DontStopIfGoingOnBatteries `
                -ExecutionTimeLimit (New-TimeSpan -Minutes 10) -RestartCount 3 -RestartInterval (New-TimeSpan -Minutes 1)
        } else {
            $gatilho = New-ScheduledTaskTrigger -Daily -At $hora
            $config = New-ScheduledTaskSettingsSet -StartWhenAvailable -AllowStartIfOnBatteries -DontStopIfGoingOnBatteries `
                -ExecutionTimeLimit (New-TimeSpan -Hours 1)
        }
        Register-ScheduledTask -TaskName $nome -Action $acao -Trigger $gatilho -Principal $principal -Settings $config -Force -ErrorAction Stop | Out-Null
        return 'cmdlet'
    } catch {
        # As aspas de dentro do /TR precisam de barra invertida: o PowerShell 5.1 não as escapa sozinho.
        $comando = "powershell.exe " + $argumentoPs.Replace('"', '\"')
        $args = @('/Create', '/TN', $nome, '/TR', $comando, '/RU', 'SYSTEM', '/RL', 'HIGHEST', '/F')
        if ($quando -eq 'inicio') { $args += @('/SC', 'ONSTART', '/DELAY', '0001:00') }
        else {
            $partes = $hora.Split(':')
            $args += @('/SC', 'DAILY', '/ST', ('{0:00}:{1:00}' -f [int]$partes[0], [int]$partes[1]))
        }
        $r = Executar-Programa 'schtasks.exe' $args
        if ($r.Codigo -ne 0) { Falhar "Não consegui criar a tarefa '$nome': $($r.Saida)" }
        return 'schtasks'
    }
}

# Confere se a tarefa existe de verdade (o schtasks é o que enxerga mesmo com o WMI com defeito).
function Tarefa-Existe([string]$nome) {
    $r = Executar-Programa 'schtasks.exe' @('/Query', '/TN', $nome)
    return ($r.Codigo -eq 0)
}

try {
    $admin = ([Security.Principal.WindowsPrincipal][Security.Principal.WindowsIdentity]::GetCurrent()).IsInRole([Security.Principal.WindowsBuiltInRole]::Administrator)
    if (-not $admin) { Falhar "Este passo precisa de administrador." "Clique com o botão direito no 5_REDE_E_AUTOSTART.bat e escolha 'Executar como administrador'." }

    if ($Remover) {
        Escrever-Titulo "Removendo firewall e início automático"
        Remover-RegraFirewall $NomeRegra
        Escrever-Ok "Regra de firewall removida."
        Remover-Tarefa $NomeTarefa
        Remover-Tarefa $NomeTarefaBackup
        Escrever-Ok "Início automático e backup diário removidos."
        return
    }

    $cfg = Carregar-ConfigSistema $Pasta
    $porta = [int]$cfg['SERVER_PORT']

    # ---- Firewall ----
    Escrever-Titulo "1/3  Liberando a porta $porta no firewall"
    $como = Criar-RegraFirewall $NomeRegra $porta
    Escrever-Ok "Porta $porta liberada para a rede PRIVADA e de domínio (não para redes públicas)."
    if ($como -eq 'netsh') { Escrever-Info "(Feito pelo netsh: o recurso de rede do Windows deste PC está com defeito, mas o firewall foi configurado.)" }

    try {
        Forcar-PlanoB
        $publicas = @(Get-NetConnectionProfile -ErrorAction Stop | Where-Object { $_.NetworkCategory -eq 'Public' })
        foreach ($rede in $publicas) {
            Escrever-Aviso "A rede '$($rede.Name)' está como PÚBLICA: celulares e outros PCs não vão conseguir acessar."
            Escrever-Info "Para mudar: Configurações > Rede e Internet > (sua rede) > Perfil de rede > Privada."
            Escrever-Info "Só faça isso se for a rede da empresa. Em caso de dúvida, pergunte à TI."
        }
    } catch {
        Escrever-Aviso "Não consegui conferir se a sua rede está como Privada ou Pública (recurso do Windows indisponível)."
        Escrever-Info "Confira à mão: Configurações > Rede e Internet > (sua rede) > Perfil de rede. Precisa estar como Privada,"
        Escrever-Info "senão celulares e outros PCs não conseguem acessar. Em caso de dúvida, pergunte à TI."
    }

    # ---- Início automático ----
    Escrever-Titulo "2/3  Ligar o sistema junto com o Windows"
    $como = Criar-Tarefa $NomeTarefa (Join-Path $PSScriptRoot 'iniciar.ps1') 'inicio'
    if (-not (Tarefa-Existe $NomeTarefa)) { Falhar "A tarefa de início automático não aparece na lista do Windows." "Rode este passo de novo; se repetir, avise o responsável pelo sistema." }
    Escrever-Ok "Pronto: o sistema liga sozinho 1 minuto depois do Windows iniciar (ninguém precisa entrar)."
    if ($como -eq 'schtasks') { Escrever-Info "(Criada pelo schtasks: o recurso de tarefas do PowerShell não funcionou neste PC.)" }

    $javaCaminho = $cfg['ESTOQUE_JAVA']
    if ($javaCaminho -like '*\Users\*') {
        Escrever-Aviso "O Java está dentro da pasta de um usuário (C:\Users\...); o início automático pode não achá-lo."
        Escrever-Info "Prefira instalar o Java 21 em 'Arquivos de Programas' e rodar o 1_INSTALAR.bat de novo."
    }

    # ---- Backup diário ----
    Escrever-Titulo "3/3  Backup automático todo dia"
    $hora = if ($cfg['ESTOQUE_BACKUP_HORA'] -match '^\d{1,2}:\d{2}$') { $cfg['ESTOQUE_BACKUP_HORA'] } else { '22:00' }
    $como = Criar-Tarefa $NomeTarefaBackup (Join-Path $PSScriptRoot 'backup.ps1') 'diario' $hora
    if (-not (Tarefa-Existe $NomeTarefaBackup)) { Falhar "A tarefa de backup diário não aparece na lista do Windows." "Rode este passo de novo; se repetir, avise o responsável pelo sistema." }
    Escrever-Ok "Backup todo dia às $hora (se o PC estiver desligado, roda assim que ligar). Guarda os últimos $(if ($cfg['ESTOQUE_BACKUP_DIAS']) { $cfg['ESTOQUE_BACKUP_DIAS'] } else { 30 }) dias."
    if ($como -eq 'schtasks') { Escrever-Info "(Criada pelo schtasks. Se o PC estiver desligado às $hora, ela roda no próximo dia, no mesmo horário.)" }

    Write-Host ""
    Escrever-Info "Para desfazer: execute  powershell -File instalador\rede.ps1 -Remover  (como administrador)."
}
catch {
    Write-Host ""
    Write-Host "  $($_.Exception.Message)" -ForegroundColor Red
    $codigoSaida = 1
}
if ($codigoSaida) { exit $codigoSaida }
