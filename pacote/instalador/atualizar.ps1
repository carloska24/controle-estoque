# atualizar.ps1 - troca o estoque.jar por uma versão nova, com backup antes e volta automática se não ligar.
param(
    [string]$Pasta = (Split-Path -Parent $PSScriptRoot),
    [string]$Jar = ''     # caminho do jar novo (padrão: atualizacao\estoque.jar)
)

. (Join-Path $PSScriptRoot 'sistema.ps1')
$codigoSaida = 0

try {
    $cfg = Carregar-ConfigSistema $Pasta
    $porta = [int]$cfg['SERVER_PORT']
    if (-not $Jar) { $Jar = Join-Path $Pasta 'atualizacao\estoque.jar' }
    $jarAtual = Join-Path $Pasta 'app\estoque.jar'
    Escrever-Titulo "Atualizar o Controle de Estoque SMT"

    if (-not (Test-Path -LiteralPath $Jar)) {
        Falhar "Não achei a versão nova em: $Jar" "Copie o arquivo 'estoque.jar' recebido para a pasta 'atualizacao' e rode de novo."
    }
    # Confere se parece um jar do sistema (um arquivo corrompido ou errado não pode entrar).
    Add-Type -AssemblyName System.IO.Compression.FileSystem
    try {
        $zip = [IO.Compression.ZipFile]::OpenRead($Jar)
        try { $ok = @($zip.Entries | Where-Object { $_.FullName -like 'BOOT-INF/classes/*' }).Count -gt 0 } finally { $zip.Dispose() }
    } catch { $ok = $false }
    if (-not $ok) { Falhar "O arquivo '$Jar' não é uma versão válida do sistema." "Peça o arquivo de novo a quem enviou." }
    Escrever-Ok "Arquivo novo conferido ($([Math]::Round((Get-Item $Jar).Length / 1MB, 1)) MB)."

    Escrever-Titulo "1/4  Backup de segurança"
    $backup = Fazer-Backup $cfg $Pasta 'antes-atualizar'

    Escrever-Titulo "2/4  Desligando o sistema"
    $p = Rodar-Script 'parar.ps1' @('-Pasta', $Pasta)
    if (@(Obter-ProcessoSistema $Pasta).Count -gt 0) { Falhar "Não consegui desligar o sistema." "Rode o 7_ATUALIZAR.bat como administrador." }
    Escrever-Ok "Sistema desligado."

    Escrever-Titulo "3/4  Trocando o programa"
    $pastaAnteriores = Join-Path $Pasta 'app\anteriores'
    New-Item -ItemType Directory -Force -Path $pastaAnteriores | Out-Null
    $guardado = Join-Path $pastaAnteriores ("estoque-{0:yyyy-MM-dd_HH-mm-ss}.jar" -f (Get-Date))
    Copy-Item -LiteralPath $jarAtual -Destination $guardado -Force
    Copy-Item -LiteralPath $Jar -Destination $jarAtual -Force
    Escrever-Ok "Versão anterior guardada em app\anteriores\$(Split-Path -Leaf $guardado)"

    Escrever-Titulo "4/4  Ligando a versão nova"
    Rodar-Script 'iniciar.ps1' @('-Pasta', $Pasta, '-Silencioso') | Out-Null
    if (Sistema-Respondendo $porta) {
        Remove-Item -LiteralPath $Jar -Force -ErrorAction SilentlyContinue
        Write-Host ""
        Escrever-Ok "ATUALIZAÇÃO CONCLUÍDA. O sistema novo está no ar."
        Escrever-Info "Se algo estiver errado, a versão anterior está em app\anteriores."
    } else {
        Escrever-Aviso "A versão nova não ligou. Voltando para a versão anterior..."
        Rodar-Script 'parar.ps1' @('-Pasta', $Pasta) | Out-Null
        Copy-Item -LiteralPath $guardado -Destination $jarAtual -Force
        Rodar-Script 'iniciar.ps1' @('-Pasta', $Pasta, '-Silencioso') | Out-Null
        if (Sistema-Respondendo $porta) {
            Falhar "A versão nova NÃO ligou. O sistema voltou para a versão anterior e está funcionando." "Envie dados\logs\sistema-erro-anterior.log para quem fez a atualização."
        }
        Falhar "A versão nova não ligou e a anterior também não." "Abra dados\logs e envie os arquivos .log. Seu backup está em dados\backup ($(Split-Path -Leaf $backup.Dump))."
    }
}
catch {
    Write-Host ""
    Write-Host "  A ATUALIZAÇÃO NÃO FOI CONCLUÍDA" -ForegroundColor Red
    Write-Host "  $($_.Exception.Message)" -ForegroundColor Red
    $codigoSaida = 1
}
if ($codigoSaida) { exit $codigoSaida }
