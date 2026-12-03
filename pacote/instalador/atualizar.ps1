# atualizar.ps1 - instala uma versão nova com backup antes e volta automática se não ligar.
#
# Na pasta "atualizacao" pode vir:
#   - estoque.jar        : a versão nova do sistema;
#   - instalador\ (pasta): os scripts novos (correções do instalador, rede, backup...);
#   - arquivos .bat      : atalhos novos (o 7_ATUALIZAR.bat não é trocado: ele está rodando agora).
# Pode vir só uma dessas coisas ou todas juntas.
param(
    [string]$Pasta = (Split-Path -Parent $PSScriptRoot),
    [string]$Jar = ''     # caminho do jar novo (padrão: atualizacao\estoque.jar)
)

. (Join-Path $PSScriptRoot 'sistema.ps1')
$codigoSaida = 0

# Devolve os scripts e atalhos antigos (guardados antes da troca).
function Voltar-Scripts([string]$guardado, [string]$pasta) {
    if (-not $guardado) { return }
    Copy-Item -Path (Join-Path $guardado 'instalador\*') -Destination (Join-Path $pasta 'instalador') -Recurse -Force
    Get-ChildItem -LiteralPath (Join-Path $guardado 'bat') -Filter '*.bat' -File -ErrorAction SilentlyContinue |
        ForEach-Object { Copy-Item -LiteralPath $_.FullName -Destination (Join-Path $pasta $_.Name) -Force }
}

try {
    $cfg = Carregar-ConfigSistema $Pasta
    $porta = [int]$cfg['SERVER_PORT']
    $pastaAtualizacao = Join-Path $Pasta 'atualizacao'
    if (-not $Jar) { $Jar = Join-Path $pastaAtualizacao 'estoque.jar' }
    $jarAtual = Join-Path $Pasta 'app\estoque.jar'
    $pastaScriptsNovos = Join-Path $pastaAtualizacao 'instalador'
    Escrever-Titulo "Atualizar o Controle de Estoque SMT"

    $temJar = Test-Path -LiteralPath $Jar
    $temScripts = Test-Path -LiteralPath $pastaScriptsNovos
    $batsNovos = @(Get-ChildItem -LiteralPath $pastaAtualizacao -Filter '*.bat' -File -ErrorAction SilentlyContinue |
        Where-Object { $_.Name -ne '7_ATUALIZAR.bat' })
    if (-not $temJar -and -not $temScripts -and $batsNovos.Count -eq 0) {
        Falhar "Não achei nada para atualizar em: $pastaAtualizacao" "Copie para a pasta 'atualizacao' o arquivo 'estoque.jar' e/ou a pasta 'instalador' recebidos e rode de novo."
    }
    $itens = @()
    if ($temJar) { $itens += 'o sistema (estoque.jar)' }
    if ($temScripts) { $itens += 'os scripts (pasta instalador)' }
    if ($batsNovos.Count -gt 0) { $itens += "$($batsNovos.Count) atalho(s) .bat" }
    Escrever-Info ("Vou atualizar: " + ($itens -join ', '))

    # Confere se parece um jar do sistema (um arquivo corrompido ou errado não pode entrar).
    if ($temJar) {
        Add-Type -AssemblyName System.IO.Compression.FileSystem
        try {
            $zip = [IO.Compression.ZipFile]::OpenRead($Jar)
            try { $ok = @($zip.Entries | Where-Object { $_.FullName -like 'BOOT-INF/classes/*' }).Count -gt 0 } finally { $zip.Dispose() }
        } catch { $ok = $false }
        if (-not $ok) { Falhar "O arquivo '$Jar' não é uma versão válida do sistema." "Peça o arquivo de novo a quem enviou." }
        Escrever-Ok "Sistema novo conferido ($([Math]::Round((Get-Item $Jar).Length / 1MB, 1)) MB)."
    }

    # Confere os scripts novos: pasta completa e sem erro de sintaxe (um script quebrado não pode entrar).
    if ($temScripts) {
        foreach ($nome in 'comum.ps1', 'sistema.ps1', 'iniciar.ps1', 'parar.ps1', 'atualizar.ps1') {
            if (-not (Test-Path -LiteralPath (Join-Path $pastaScriptsNovos $nome))) {
                Falhar "A pasta 'atualizacao\instalador' está incompleta (falta $nome)." "Copie a pasta 'instalador' inteira, sem tirar nenhum arquivo."
            }
        }
        foreach ($arquivo in Get-ChildItem -LiteralPath $pastaScriptsNovos -Filter '*.ps1' -File) {
            $erros = $null
            [void][System.Management.Automation.Language.Parser]::ParseFile($arquivo.FullName, [ref]$null, [ref]$erros)
            if (@($erros).Count -gt 0) {
                Falhar "O script '$($arquivo.Name)' recebido está com defeito: $(@($erros)[0].Message)" "Peça a pasta 'instalador' de novo a quem enviou. Nada foi alterado."
            }
        }
        Escrever-Ok "Scripts novos conferidos."
    }

    Escrever-Titulo "1/4  Backup de segurança"
    $backup = Fazer-Backup $cfg $Pasta 'antes-atualizar'

    if ($temJar) {
        Escrever-Titulo "2/4  Desligando o sistema"
        $p = Rodar-Script 'parar.ps1' @('-Pasta', $Pasta)
        if (@(Obter-ProcessoSistema $Pasta).Count -gt 0) { Falhar "Não consegui desligar o sistema." "Rode o 7_ATUALIZAR.bat como administrador." }
        Escrever-Ok "Sistema desligado."
    }

    Escrever-Titulo "3/4  Trocando o que foi enviado"
    $carimbo = Get-Date -Format 'yyyy-MM-dd_HH-mm-ss'
    $pastaAnteriores = Join-Path $Pasta 'app\anteriores'
    New-Item -ItemType Directory -Force -Path $pastaAnteriores | Out-Null
    $guardadoJar = $null
    $guardadoScripts = $null

    if ($temScripts -or $batsNovos.Count -gt 0) {
        # Guarda os scripts e atalhos de agora, para poder voltar atrás.
        $guardadoScripts = Join-Path $pastaAnteriores "scripts-$carimbo"
        New-Item -ItemType Directory -Force -Path (Join-Path $guardadoScripts 'instalador'), (Join-Path $guardadoScripts 'bat') | Out-Null
        Copy-Item -Path (Join-Path $Pasta 'instalador\*') -Destination (Join-Path $guardadoScripts 'instalador') -Recurse -Force
        Get-ChildItem -LiteralPath $Pasta -Filter '*.bat' -File | ForEach-Object { Copy-Item -LiteralPath $_.FullName -Destination (Join-Path $guardadoScripts 'bat') -Force }
        if ($temScripts) { Copy-Item -Path (Join-Path $pastaScriptsNovos '*') -Destination (Join-Path $Pasta 'instalador') -Recurse -Force }
        foreach ($b in $batsNovos) { Copy-Item -LiteralPath $b.FullName -Destination (Join-Path $Pasta $b.Name) -Force }
        Escrever-Ok "Scripts trocados. Os antigos estão em app\anteriores\scripts-$carimbo"
    }
    if ($temJar) {
        $guardadoJar = Join-Path $pastaAnteriores "estoque-$carimbo.jar"
        Copy-Item -LiteralPath $jarAtual -Destination $guardadoJar -Force
        Copy-Item -LiteralPath $Jar -Destination $jarAtual -Force
        Escrever-Ok "Versão anterior do sistema guardada em app\anteriores\$(Split-Path -Leaf $guardadoJar)"
    }

    if ($temJar) {
        Escrever-Titulo "4/4  Ligando a versão nova"
        Rodar-Script 'iniciar.ps1' @('-Pasta', $Pasta, '-Silencioso') | Out-Null
        if (-not (Sistema-Respondendo $porta)) {
            Escrever-Aviso "A versão nova não ligou. Voltando para a versão anterior..."
            Rodar-Script 'parar.ps1' @('-Pasta', $Pasta) | Out-Null
            Copy-Item -LiteralPath $guardadoJar -Destination $jarAtual -Force
            Voltar-Scripts $guardadoScripts $Pasta
            Rodar-Script 'iniciar.ps1' @('-Pasta', $Pasta, '-Silencioso') | Out-Null
            if (Sistema-Respondendo $porta) {
                Falhar "A versão nova NÃO ligou. O sistema voltou para a versão anterior e está funcionando." "Envie dados\logs\sistema-erro-anterior.log para quem fez a atualização."
            }
            Falhar "A versão nova não ligou e a anterior também não." "Abra dados\logs e envie os arquivos .log. Seu backup está em dados\backup ($(Split-Path -Leaf $backup.Dump))."
        }
    }

    # Deu certo: limpa o que já foi instalado da pasta atualizacao.
    if ($temJar) { Remove-Item -LiteralPath $Jar -Force -ErrorAction SilentlyContinue }
    if ($temScripts) { Remove-Item -LiteralPath $pastaScriptsNovos -Recurse -Force -ErrorAction SilentlyContinue }
    foreach ($b in $batsNovos) { Remove-Item -LiteralPath $b.FullName -Force -ErrorAction SilentlyContinue }

    Write-Host ""
    Escrever-Ok $(if ($temJar) { "ATUALIZAÇÃO CONCLUÍDA. O sistema novo está no ar." } else { "ATUALIZAÇÃO CONCLUÍDA." })
    Escrever-Info "Se algo estiver errado, a versão anterior está em app\anteriores."
    if ($temScripts) {
        Escrever-Info "Os scripts novos já valem daqui para frente. Se a atualização trouxe mudanças de rede ou de backup,"
        Escrever-Info "dê dois cliques em 5_REDE_E_AUTOSTART.bat de novo para aplicá-las."
    }
}
catch {
    Write-Host ""
    Write-Host "  A ATUALIZAÇÃO NÃO FOI CONCLUÍDA" -ForegroundColor Red
    Write-Host "  $($_.Exception.Message)" -ForegroundColor Red
    $codigoSaida = 1
}
if ($codigoSaida) { exit $codigoSaida }
