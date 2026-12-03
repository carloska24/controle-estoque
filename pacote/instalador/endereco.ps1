# endereco.ps1 - mostra os endereços do sistema e gera um QR code para abrir no celular.
param(
    [string]$Pasta = (Split-Path -Parent $PSScriptRoot),
    [switch]$SemAbrirImagem
)

. (Join-Path $PSScriptRoot 'sistema.ps1')
$codigoSaida = 0

try {
    $cfg = Carregar-ConfigSistema $Pasta
    $porta = [int]$cfg['SERVER_PORT']
    Escrever-Titulo "Endereço do Controle de Estoque SMT"

    if (Sistema-Respondendo $porta) {
        Escrever-Ok "O sistema está ligado."
    } else {
        Escrever-Aviso "O sistema está DESLIGADO. Use o 2_INICIAR.bat para ligar."
    }
    Write-Host ""
    Mostrar-Enderecos $porta

    $uteis = @(Obter-EnderecosUteis)
    if ($uteis.Count -gt 0) {
        $url = "http://$($uteis[0].IP):$porta"
        $pastaDados = Join-Path $Pasta 'dados'
        $jarApp = Join-Path $Pasta 'app\estoque.jar'
        $pastaTmp = Join-Path $pastaDados 'qr-tmp'
        $png = Join-Path $pastaDados 'qr-celular.png'
        try {
            # As bibliotecas de QR já vêm dentro do estoque.jar: extrai só as duas necessárias.
            New-Item -ItemType Directory -Force -Path $pastaTmp | Out-Null
            Add-Type -AssemblyName System.IO.Compression.FileSystem
            $zip = [IO.Compression.ZipFile]::OpenRead($jarApp)
            try {
                foreach ($entrada in ($zip.Entries | Where-Object { $_.FullName -match '^BOOT-INF/lib/(core|javase)-[\d.]+\.jar$' })) {
                    $destino = Join-Path $pastaTmp (Split-Path -Leaf $entrada.FullName)
                    [IO.Compression.ZipFileExtensions]::ExtractToFile($entrada, $destino, $true)
                }
            } finally { $zip.Dispose() }
            $jars = (Get-ChildItem $pastaTmp -Filter *.jar | ForEach-Object { $_.FullName }) -join ';'
            $javaw = $cfg['ESTOQUE_JAVA']
            $r = Executar-Programa $javaw @('-cp', $jars, (Join-Path $PSScriptRoot 'Qr.java'), $url, $png)
            if ($r.Codigo -ne 0 -or -not (Test-Path $png)) { throw $r.Saida }
            Write-Host ""
            Escrever-Ok "QR code gerado para o celular: $url"
            Escrever-Info "Arquivo: dados\qr-celular.png  (aponte a câmera do celular, conectado ao MESMO Wi-Fi)."
            if (-not $SemAbrirImagem) { Start-Process $png }
        } catch {
            Escrever-Aviso "Não consegui gerar o QR code. Digite o endereço acima no navegador do celular."
        } finally {
            Remove-Item -Recurse -Force $pastaTmp -ErrorAction SilentlyContinue
        }
    }
    Write-Host ""
    Escrever-Info "Lembrete: o celular precisa estar no mesmo Wi-Fi e ter internet (o estilo das telas é carregado da internet)."
    Escrever-Info "Dica: peça à TI para reservar um IP fixo para este PC; senão o endereço pode mudar."
}
catch {
    Write-Host ""
    Write-Host "  $($_.Exception.Message)" -ForegroundColor Red
    $codigoSaida = 1
}
if ($codigoSaida) { exit $codigoSaida }
