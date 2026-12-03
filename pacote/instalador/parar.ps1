# parar.ps1 - desliga o sistema (só o estoque.jar desta pasta; outros programas Java não são tocados).
param(
    [string]$Pasta = (Split-Path -Parent $PSScriptRoot)
)

. (Join-Path $PSScriptRoot 'sistema.ps1')
$codigoSaida = 0

try {
    Escrever-Titulo "Desligando o Controle de Estoque SMT"
    $processos = @(Obter-ProcessoSistema $Pasta)
    if ($processos.Count -eq 0) {
        Escrever-Ok "O sistema já estava desligado."
    } else {
        foreach ($p in $processos) {
            Stop-Process -Id $p.ProcessId -Force -ErrorAction SilentlyContinue
        }
        for ($i = 0; $i -lt 20 -and @(Obter-ProcessoSistema $Pasta).Count -gt 0; $i++) { Start-Sleep -Milliseconds 500 }
        if (@(Obter-ProcessoSistema $Pasta).Count -gt 0) {
            Falhar "Não consegui desligar o sistema." "Feche esta janela, clique com o botão direito no 3_PARAR.bat e escolha 'Executar como administrador'."
        }
        Remove-Item -LiteralPath (Caminho-PidSistema $Pasta) -Force -ErrorAction SilentlyContinue
        Escrever-Ok "Sistema desligado."
    }
    Write-Host ""
    Escrever-Info "Seus dados continuam guardados no banco. Para ligar de novo: 2_INICIAR.bat."
}
catch {
    Write-Host ""
    Write-Host "  $($_.Exception.Message)" -ForegroundColor Red
    $codigoSaida = 1
}
if ($codigoSaida) { exit $codigoSaida }
