# backup.ps1 - faz o backup do banco e das fotos (chamado pelo 6_BACKUP.bat e pela tarefa diária).
param(
    [string]$Pasta = (Split-Path -Parent $PSScriptRoot),
    [switch]$Silencioso   # tarefa agendada: sem perguntas
)

. (Join-Path $PSScriptRoot 'sistema.ps1')
$codigoSaida = 0
$transcricao = $false

try {
    $cfg = Carregar-ConfigSistema $Pasta
    $pastaLogs = Join-Path $Pasta 'dados\logs'
    New-Item -ItemType Directory -Force -Path $pastaLogs | Out-Null
    try { Start-Transcript -Path (Join-Path $pastaLogs ("backup-{0:yyyy-MM-dd_HH-mm}.log" -f (Get-Date))) | Out-Null; $transcricao = $true } catch { }

    Escrever-Titulo "Backup do Controle de Estoque SMT"
    $r = Fazer-Backup $cfg $Pasta
    Write-Host ""
    Escrever-Ok "BACKUP CONCLUÍDO. Pasta: $(Split-Path -Parent $r.Dump)"
    if (-not $cfg['ESTOQUE_BACKUP_EXTRA']) {
        Escrever-Aviso "Os backups estão só neste PC. Se o disco falhar, perde tudo."
        Escrever-Info "Para guardar uma cópia em pendrive/disco de rede, coloque no config\estoque.env a linha:"
        Escrever-Info "     ESTOQUE_BACKUP_EXTRA=E:\BackupEstoque"
    }
}
catch {
    Write-Host ""
    Write-Host "  O BACKUP NÃO FOI CONCLUÍDO" -ForegroundColor Red
    Write-Host "  $($_.Exception.Message)" -ForegroundColor Red
    $codigoSaida = 1
}
finally { if ($transcricao) { try { Stop-Transcript | Out-Null } catch { } } }
# Apaga logs de backup com mais de 90 dias (não são dados do sistema).
Get-ChildItem (Join-Path $Pasta 'dados\logs') -Filter 'backup-*.log' -ErrorAction SilentlyContinue |
    Where-Object { $_.LastWriteTime -lt (Get-Date).AddDays(-90) } | Remove-Item -Force -ErrorAction SilentlyContinue
if ($codigoSaida) { exit $codigoSaida }
