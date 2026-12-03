# restaurar.ps1 - volta o sistema para um backup anterior. SUBSTITUI os dados atuais.
param(
    [string]$Pasta = (Split-Path -Parent $PSScriptRoot),
    [string]$Arquivo = '',     # caminho do .dump (se vazio, mostra uma lista para escolher)
    [string]$Confirmar = ''    # 'SIM' dispensa a pergunta (usado só em testes)
)

. (Join-Path $PSScriptRoot 'sistema.ps1')
$codigoSaida = 0
$estavaLigado = $false

try {
    $cfg = Carregar-ConfigSistema $Pasta
    $pastaBackup = Join-Path $Pasta 'dados\backup'
    Escrever-Titulo "Restaurar um backup"

    if (-not $Arquivo) {
        $lista = @(Get-ChildItem -LiteralPath $pastaBackup -Filter '*.dump' -ErrorAction SilentlyContinue | Sort-Object LastWriteTime -Descending)
        if ($lista.Count -eq 0) { Falhar "Não há backups em $pastaBackup." "Use a cópia extra (pendrive/rede), se existir, e informe o arquivo." }
        Write-Host ""
        Escrever-Info "Backups disponíveis (do mais novo para o mais antigo):"
        for ($i = 0; $i -lt [Math]::Min($lista.Count, 20); $i++) {
            Escrever-Info ("  [{0}]  {1:dd/MM/yyyy HH:mm}   {2}" -f ($i + 1), $lista[$i].LastWriteTime, $lista[$i].Name)
        }
        $n = Read-Host "Digite o número do backup (ou Enter para cancelar)"
        if (-not $n) { Escrever-Info "Cancelado. Nada foi alterado."; return }
        if ($n -notmatch '^\d+$' -or [int]$n -lt 1 -or [int]$n -gt [Math]::Min($lista.Count, 20)) { Falhar "Número inválido." }
        $Arquivo = $lista[[int]$n - 1].FullName
    }
    if (-not (Test-Path -LiteralPath $Arquivo)) { Falhar "Arquivo não encontrado: $Arquivo" }

    Write-Host ""
    Escrever-Aviso "ATENÇÃO: isto vai SUBSTITUIR todos os dados atuais pelos do backup:"
    Escrever-Info "   $(Split-Path -Leaf $Arquivo)"
    Escrever-Info "O que foi registrado depois dessa data será perdido (um backup de segurança do estado atual é feito antes)."
    if ($Confirmar -ne 'SIM') {
        $resposta = Read-Host "Para continuar, digite SIM (qualquer outra coisa cancela)"
        if ($resposta -cne 'SIM') { Escrever-Info "Cancelado. Nada foi alterado."; return }
    }

    # 1) Backup de segurança do estado atual
    Escrever-Titulo "1/4  Backup de segurança do estado atual"
    $seguranca = Fazer-Backup $cfg $Pasta 'antes-restaurar'

    # 2) Desliga o sistema (ninguém pode estar usando o banco)
    Escrever-Titulo "2/4  Desligando o sistema"
    $porta = [int]$cfg['SERVER_PORT']
    $estavaLigado = (@(Obter-ProcessoSistema $Pasta).Count -gt 0)
    if ($estavaLigado) {
        $p = Rodar-Script 'parar.ps1' @('-Pasta', $Pasta)
        if (@(Obter-ProcessoSistema $Pasta).Count -gt 0) { Falhar "Não consegui desligar o sistema antes de restaurar." "Rode como administrador." }
    }
    Escrever-Ok "Sistema desligado."

    # 3) Restaura o banco (tudo ou nada: se der erro, nada muda)
    Escrever-Titulo "3/4  Restaurando o banco"
    $pgRestore = Achar-Programa-Postgres $cfg 'pg_restore.exe'
    $env:PGPASSWORD = $cfg['DB_PASSWORD']
    try {
        $r = Executar-Programa $pgRestore @('-h', '127.0.0.1', '-p', (Valor-Config $cfg 'ESTOQUE_PG_PORTA' '5432'),
            '-U', (Valor-Config $cfg 'ESTOQUE_DB_USUARIO' 'estoque_app'), '-d', (Valor-Config $cfg 'ESTOQUE_DB_NOME' 'estoque'),
            '-w', '--clean', '--if-exists', '--no-owner', '--single-transaction', '-v', $Arquivo)
        if ($r.Codigo -ne 0) {
            Falhar "A restauração falhou e NADA foi alterado no banco: $($r.Saida)"
        }
    } finally { Remove-Item Env:PGPASSWORD -ErrorAction SilentlyContinue }
    Escrever-Ok "Banco restaurado."

    # 4) Fotos do mesmo backup (se existirem): copia por cima, sem apagar as atuais
    Escrever-Titulo "4/4  Fotos"
    $zipFotos = ($Arquivo -replace '\.dump$', '-fotos.zip')
    if (Test-Path -LiteralPath $zipFotos) {
        $pastaFotos = Valor-Config $cfg 'ESTOQUE_FOTOS_PASTA' (Join-Path $Pasta 'dados\fotos')
        New-Item -ItemType Directory -Force -Path $pastaFotos | Out-Null
        Expand-Archive -LiteralPath $zipFotos -DestinationPath $pastaFotos -Force
        Escrever-Ok "Fotos restauradas."
    } else {
        Escrever-Info "Este backup não tem fotos."
    }

    if ($estavaLigado) {
        Escrever-Info "Ligando o sistema de novo..."
        Rodar-Script 'iniciar.ps1' @('-Pasta', $Pasta, '-Silencioso') | Out-Null
        if (Sistema-Respondendo $porta) { Escrever-Ok "Sistema ligado." } else { Escrever-Aviso "O sistema não ligou sozinho: use o 2_INICIAR.bat." }
    } else {
        Escrever-Info "O sistema estava desligado e continua assim. Use o 2_INICIAR.bat."
    }
    Write-Host ""
    Escrever-Ok "RESTAURAÇÃO CONCLUÍDA."
    Escrever-Info "Se foi engano, o estado de antes está em: $(Split-Path -Leaf $seguranca.Dump)"
}
catch {
    Write-Host ""
    Write-Host "  A RESTAURAÇÃO NÃO FOI CONCLUÍDA" -ForegroundColor Red
    Write-Host "  $($_.Exception.Message)" -ForegroundColor Red
    $codigoSaida = 1
}
if ($codigoSaida) { exit $codigoSaida }
