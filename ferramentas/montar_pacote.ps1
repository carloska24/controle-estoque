# montar_pacote.ps1 - gera o ZIP que será entregue ao técnico (roda no PC de desenvolvimento).
param(
    [switch]$SemTestes   # pula os testes automáticos (use só se acabou de rodá-los)
)

$ErrorActionPreference = 'Stop'
. (Join-Path (Split-Path -Parent $PSScriptRoot) 'pacote\instalador\comum.ps1')

$raiz     = Split-Path -Parent $PSScriptRoot
$projeto  = Join-Path $raiz 'estoque'
$origem   = Join-Path $raiz 'pacote'
$saida    = Join-Path $raiz 'pacote-pronto'
$nomePasta = 'EstoqueSMT'
$stage    = Join-Path $saida $nomePasta
$data     = Get-Date -Format 'yyyy-MM-dd'
$zip      = Join-Path $saida "EstoqueSMT-$data.zip"
$codigoSaida = 0

try {
    # ------------------------------------------------------------------
    Escrever-Titulo "1/5  Compilando o sistema"
    $java = Achar-Java
    if (-not $java) { Falhar "Não achei o Java 21 neste PC." "Instale o JDK 21 para compilar." }
    $env:JAVA_HOME = Split-Path -Parent (Split-Path -Parent $java.Caminho)
    $env:Path = "$($env:JAVA_HOME)\bin;$env:Path"
    if (-not $env:DB_PASSWORD) { $env:DB_PASSWORD = [Environment]::GetEnvironmentVariable('DB_PASSWORD', 'User') }

    Push-Location $projeto
    try {
        $alvo = if ($SemTestes) { @('-q', 'clean', 'package', '-DskipTests') } else { @('-q', 'clean', 'package') }
        if ($SemTestes) { Escrever-Aviso "Testes automáticos PULADOS (-SemTestes)." } else { Escrever-Info "Rodando os testes e compilando (alguns minutos)..." }
        & .\mvnw.cmd @alvo
        if ($LASTEXITCODE -ne 0) { Falhar "A compilação ou os testes falharam. O ZIP NÃO foi gerado." "Corrija os erros mostrados acima." }
    } finally { Pop-Location }
    $jarNovo = Get-ChildItem (Join-Path $projeto 'target') -Filter 'estoque-*.jar' | Where-Object { $_.Name -notmatch 'original|sources' } | Select-Object -First 1
    if (-not $jarNovo) { Falhar "Não achei o .jar gerado em estoque\target." }
    Escrever-Ok "Sistema compilado: $($jarNovo.Name) ($([Math]::Round($jarNovo.Length / 1MB, 1)) MB)"

    # ------------------------------------------------------------------
    Escrever-Titulo "2/5  Montando a pasta do pacote"
    if (Test-Path $stage) { Remove-Item -Recurse -Force $stage }
    New-Item -ItemType Directory -Force -Path "$stage\app", "$stage\sql", "$stage\instalador", "$stage\atualizacao" | Out-Null
    Copy-Item $jarNovo.FullName "$stage\app\estoque.jar"
    Copy-Item (Join-Path $raiz 'schema.sql') "$stage\sql\schema.sql"
    Copy-Item (Join-Path $origem 'instalador\*') "$stage\instalador" -Recurse
    Copy-Item (Join-Path $origem 'atualizacao\*') "$stage\atualizacao" -Recurse
    Copy-Item (Join-Path $origem '*.bat') $stage
    Copy-Item (Join-Path $origem 'LEIA-ME.txt') $stage
    Escrever-Ok "Arquivos copiados."

    # ------------------------------------------------------------------
    Escrever-Titulo "3/5  Gerando o guia do técnico (PDF)"
    $edge = @("${env:ProgramFiles(x86)}\Microsoft\Edge\Application\msedge.exe", "$env:ProgramFiles\Microsoft\Edge\Application\msedge.exe") |
        Where-Object { Test-Path $_ } | Select-Object -First 1
    if (-not $edge) { Falhar "Não achei o Microsoft Edge para gerar o PDF." }
    $html = Join-Path $PSScriptRoot 'guia\guia-tecnico.html'
    $pdf = Join-Path $stage 'GUIA_DO_TECNICO.pdf'
    $perfil = Join-Path $env:TEMP "edge-pdf-$([guid]::NewGuid().ToString('N'))"
    $uri = ([Uri]$html).AbsoluteUri
    $p = Start-Process -FilePath $edge -PassThru -WindowStyle Hidden -ArgumentList @(
        '--headless=new', '--disable-gpu', '--no-pdf-header-footer', "--user-data-dir=`"$perfil`"", "--print-to-pdf=`"$pdf`"", $uri)
    if (-not $p.WaitForExit(90000)) { Stop-Process -Id $p.Id -Force -ErrorAction SilentlyContinue }
    Start-Sleep -Seconds 2
    Remove-Item -Recurse -Force $perfil -ErrorAction SilentlyContinue
    if (-not (Test-Path $pdf) -or (Get-Item $pdf).Length -lt 10KB) { Falhar "O PDF do guia não foi gerado." }
    Escrever-Ok "Guia gerado: $([Math]::Round((Get-Item $pdf).Length / 1KB)) KB"

    # ------------------------------------------------------------------
    Escrever-Titulo "4/5  Gerando o ZIP"
    if (Test-Path $zip) { Remove-Item -Force $zip }
    Add-Type -AssemblyName System.IO.Compression.FileSystem
    # Montado arquivo por arquivo para os nomes usarem "/" (padrão do ZIP; funciona em qualquer programa).
    $arquivoZip = [IO.Compression.ZipFile]::Open($zip, 'Create')
    try {
        foreach ($arq in Get-ChildItem $stage -Recurse -File) {
            $relativo = $arq.FullName.Substring($saida.Length + 1) -replace '\\', '/'
            [void][IO.Compression.ZipFileExtensions]::CreateEntryFromFile($arquivoZip, $arq.FullName, $relativo, [IO.Compression.CompressionLevel]::Optimal)
        }
    } finally { $arquivoZip.Dispose() }
    Escrever-Ok "ZIP criado."

    # ------------------------------------------------------------------
    Escrever-Titulo "5/5  Conferindo o ZIP (segurança e conteúdo)"
    $zf = [IO.Compression.ZipFile]::OpenRead($zip)
    try {
        $nomes = @($zf.Entries | ForEach-Object { $_.FullName -replace '\\', '/' })
    } finally { $zf.Dispose() }

    $obrigatorios = @('app/estoque.jar', 'sql/schema.sql', 'instalador/instalar.ps1', 'instalador/comum.ps1', 'instalador/sistema.ps1',
        'instalador/iniciar.ps1', 'instalador/parar.ps1', 'instalador/endereco.ps1', 'instalador/rede.ps1', 'instalador/backup.ps1',
        'instalador/restaurar.ps1', 'instalador/atualizar.ps1', 'instalador/Qr.java', 'GUIA_DO_TECNICO.pdf', 'LEIA-ME.txt',
        '1_INSTALAR.bat', '2_INICIAR.bat', '3_PARAR.bat', '4_ENDERECO.bat', '5_REDE_E_AUTOSTART.bat', '6_BACKUP.bat', '7_ATUALIZAR.bat', '8_RESTAURAR.bat')
    $faltando = @($obrigatorios | Where-Object { $nomes -notcontains "$nomePasta/$_" })
    if ($faltando.Count -gt 0) { Falhar "Faltam arquivos no ZIP: $($faltando -join ', ')" }
    Escrever-Ok "Todos os $($obrigatorios.Count) arquivos necessários estão no ZIP."

    $proibidos = @($nomes | Where-Object { $_ -match '(^|/)(config|dados|\.git)(/|$)' -or $_ -match '\.(env|dump)$' -or $_ -match 'application-local' })
    if ($proibidos.Count -gt 0) { Falhar "O ZIP contém arquivos que NÃO podem ir (senha/dados): $($proibidos -join ', ')" }
    Escrever-Ok "Nenhum arquivo de senha, configuração local ou dados no ZIP."

    Write-Host ""
    Write-Host "  ==========================================" -ForegroundColor Green
    Write-Host "   PACOTE PRONTO" -ForegroundColor Green
    Write-Host "  ==========================================" -ForegroundColor Green
    Escrever-Info "Arquivo: $zip"
    Escrever-Info ("Tamanho: {0:N1} MB, {1} arquivos" -f ((Get-Item $zip).Length / 1MB), $nomes.Count)
    Escrever-Info "Entregue este ZIP ao técnico. O guia explica o resto."
}
catch {
    Write-Host ""
    Write-Host "  O PACOTE NÃO FOI GERADO" -ForegroundColor Red
    Write-Host "  $($_.Exception.Message)" -ForegroundColor Red
    $codigoSaida = 1
}
if ($codigoSaida) { exit $codigoSaida }
