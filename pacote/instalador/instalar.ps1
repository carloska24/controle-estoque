# instalar.ps1 - instala o Estoque SMT neste PC (rodar UMA vez, pelo 1_INSTALAR.bat).
#
# O que faz, em ordem:
#   1. confere o pacote, o Java 21 e o PostgreSQL;
#   2. cria o usuário e o banco do sistema (sem apagar nada que já exista);
#   3. cria as tabelas;
#   4. cria as pastas e o arquivo de configuração (com a senha do banco);
#   5. cria o primeiro administrador;
#   6. liga o sistema uma vez, para provar que tudo funciona.
#
# Pode rodar de novo sem medo: reinstalar NÃO apaga banco, fotos nem usuários.
#
# Variáveis de ambiente opcionais (usadas nos nossos testes; o técnico não precisa delas):
#   ESTOQUE_PG_PORTA, ESTOQUE_PORTA, ESTOQUE_DB_NOME, ESTOQUE_DB_USUARIO,
#   ESTOQUE_PG_ADMIN_USUARIO, ESTOQUE_PG_ADMIN_SENHA,
#   ESTOQUE_ADMIN_LOGIN, ESTOQUE_ADMIN_NOME, ESTOQUE_ADMIN_SENHA

param(
    [string]$Pasta = (Split-Path -Parent $PSScriptRoot)
)

. (Join-Path $PSScriptRoot 'comum.ps1')
. (Join-Path $PSScriptRoot 'sistema.ps1')   # Sistema-Respondendo e Mostrar-Enderecos

function Valor-Ou([string]$valor, [string]$padrao) { if ($valor) { $valor } else { $padrao } }

$PortaPg      = [int](Valor-Ou $env:ESTOQUE_PG_PORTA '5432')
$PortaApp     = [int](Valor-Ou $env:ESTOQUE_PORTA '0')   # 0 = escolher abaixo
$NomeBanco    = Valor-Ou $env:ESTOQUE_DB_NOME 'estoque'
$UsuarioBanco = Valor-Ou $env:ESTOQUE_DB_USUARIO 'estoque_app'
$AdminPg      = Valor-Ou $env:ESTOQUE_PG_ADMIN_USUARIO 'postgres'

$ArquivoJar    = Join-Path $Pasta 'app\estoque.jar'
$ArquivoSchema = Join-Path $Pasta 'sql\schema.sql'
$PastaConfig   = Join-Path $Pasta 'config'
$ArquivoEnv    = Join-Path $PastaConfig 'estoque.env'
$PastaDados    = Join-Path $Pasta 'dados'
$PastaFotos    = Join-Path $PastaDados 'fotos'

# Porta do sistema: uma porta "rara" (38080), que dificilmente outro programa usa.
# Na reinstalação, mantém a porta já gravada (o celular e os favoritos continuam valendo).
if ($PortaApp -eq 0) {
    $antiga = Ler-ArquivoEnv $ArquivoEnv
    if ($antiga['SERVER_PORT'] -match '^\d+$') {
        $PortaApp = [int]$antiga['SERVER_PORT']
    } else {
        $PortaApp = 38080
        # Se alguma coisa já usa essa porta, procura a próxima livre.
        while ((Testar-Porta $PortaApp 300) -and $PortaApp -lt 38180) { $PortaApp++ }
    }
}
$PastaBackup   = Join-Path $PastaDados 'backup'
$PastaLogs     = Join-Path $PastaDados 'logs'

$processoApp = $null
$transcricaoAtiva = $false

try {
    foreach ($p in @($PastaConfig, $PastaFotos, $PastaBackup, $PastaLogs)) {
        New-Item -ItemType Directory -Force -Path $p | Out-Null
    }
    try {
        Start-Transcript -Path (Join-Path $PastaLogs ("instalacao-{0:yyyy-MM-dd_HH-mm}.log" -f (Get-Date))) | Out-Null
        $transcricaoAtiva = $true
    } catch { }

    Write-Host ""
    Write-Host "  ==========================================" -ForegroundColor Cyan
    Write-Host "   INSTALAÇÃO - Controle de Estoque SMT" -ForegroundColor Cyan
    Write-Host "  ==========================================" -ForegroundColor Cyan
    Write-Host "  Pasta do sistema: $Pasta"

    # ------------------------------------------------------------------
    Escrever-Titulo "1/6  Conferindo o pacote"
    if (-not (Test-Path -LiteralPath $ArquivoJar)) {
        $montador = Join-Path (Split-Path -Parent $Pasta) 'ferramentas\montar_pacote.ps1'
        if (Test-Path -LiteralPath $montador) {
            Falhar "Esta é a pasta de desenvolvimento (pacote\), não a pasta de instalação." "Rode ferramentas\montar_pacote.bat para gerar o ZIP em pacote-pronto\ e instale a partir dele (extraia o ZIP em C:\EstoqueSMT)."
        }
        Falhar "Não encontrei o programa (app\estoque.jar)." "O pacote está incompleto. Copie a pasta inteira de novo, sem tirar nenhum arquivo."
    }
    if (-not (Test-Path -LiteralPath $ArquivoSchema)) {
        Falhar "Não encontrei o arquivo do banco (sql\schema.sql)." "O pacote está incompleto. Copie a pasta inteira de novo, sem tirar nenhum arquivo."
    }
    Escrever-Ok "Pacote completo."

    # ------------------------------------------------------------------
    Escrever-Titulo "2/6  Conferindo o Java"
    $java = Achar-Java
    if (-not $java) {
        Falhar "O Java 21 não está instalado neste PC." "Instale o Java 21 (JDK ou JRE) - por exemplo o 'Eclipse Temurin 21' em https://adoptium.net - e rode este instalador de novo."
    }
    Escrever-Ok "Java $($java.Versao) encontrado: $($java.Caminho)"
    if ($java.DentroDoPerfil) {
        Escrever-Aviso "Este Java está dentro da pasta de um usuário (C:\Users\...). O início automático do Windows pode não achá-lo."
        Escrever-Info "O ideal é instalar o Java 21 em 'Arquivos de Programas' (veja a seção 3.1 do guia) e rodar este instalador de novo."
        Escrever-Info "Pode continuar a instalação agora; só repita o 1_INSTALAR.bat depois de instalar o Java 21."
    }

    # ------------------------------------------------------------------
    Escrever-Titulo "3/6  Conferindo o PostgreSQL"
    $pastaBin = Achar-PastaBinPostgres
    if (-not $pastaBin) {
        Falhar "O PostgreSQL não está instalado neste PC." "Instale o PostgreSQL 18 (https://www.postgresql.org/download/windows/), anote a senha do usuário 'postgres' que ele pede durante a instalação e rode este instalador de novo."
    }
    Escrever-Ok "PostgreSQL encontrado: $pastaBin"

    if (-not (Testar-Porta $PortaPg)) {
        # O serviço pode estar parado (isso aconteceu no PC de desenvolvimento).
        $servico = Get-Service -Name 'postgresql*' -ErrorAction SilentlyContinue | Select-Object -First 1
        if ($servico -and $servico.Status -ne 'Running') {
            Escrever-Aviso "O serviço do PostgreSQL ($($servico.Name)) está parado. Tentando ligar..."
            try { Start-Service -Name $servico.Name -ErrorAction Stop } catch { }
            for ($i = 0; $i -lt 20 -and -not (Testar-Porta $PortaPg); $i++) { Start-Sleep -Seconds 1 }
        }
    }
    if (-not (Testar-Porta $PortaPg)) {
        Falhar "Não consegui falar com o PostgreSQL na porta $PortaPg." "Abra 'Serviços' do Windows, procure 'postgresql-x64-18', clique em Iniciar e tente de novo. Se o PostgreSQL usa outra porta, peça ajuda ao responsável."
    }
    Escrever-Ok "PostgreSQL respondendo na porta $PortaPg."

    # Entra como administrador do PostgreSQL só para criar o usuário e o banco do sistema.
    $senhaAdminPg = $env:ESTOQUE_PG_ADMIN_SENHA
    $entrou = $false
    for ($tentativa = 1; $tentativa -le 3 -and -not $entrou; $tentativa++) {
        if (-not $senhaAdminPg) {
            Write-Host ""
            Escrever-Info "Preciso da senha do usuário '$AdminPg' do PostgreSQL (a que foi definida"
            Escrever-Info "quando o PostgreSQL foi instalado). Ela não aparece na tela quando você digita."
            $senhaAdminPg = Ler-SenhaOculta "Senha do usuário '$AdminPg'"
        }
        $env:PGPASSWORD = $senhaAdminPg
        $teste = Rodar-Sql $pastaBin $PortaPg $AdminPg 'postgres' 'SELECT 1'
        if ($teste.Codigo -eq 0) { $entrou = $true }
        else {
            Escrever-Aviso "Não consegui entrar (senha incorreta?). Tentativa $tentativa de 3."
            if ($env:ESTOQUE_PG_ADMIN_SENHA) { break }
            $senhaAdminPg = $null
        }
    }
    if (-not $entrou) {
        Falhar "Não consegui entrar no PostgreSQL com o usuário '$AdminPg'." "Confira a senha. Se ninguém lembra dela, procure o responsável pelo PC ou a TI: a senha do 'postgres' é definida na instalação do PostgreSQL."
    }
    Escrever-Ok "Acesso ao PostgreSQL confirmado."

    # ------------------------------------------------------------------
    Escrever-Titulo "4/6  Criando o usuário e o banco do sistema"

    # Se já existe configuração de uma instalação anterior, tenta reaproveitar a senha.
    $config = Ler-ArquivoEnv $ArquivoEnv
    $senhaBanco = $null
    if ($config.Contains('DB_PASSWORD')) { $senhaBanco = $config['DB_PASSWORD'] }

    $existeUsuario = Rodar-Sql $pastaBin $PortaPg $AdminPg 'postgres' "SELECT 1 FROM pg_roles WHERE rolname='$UsuarioBanco'"
    if ($existeUsuario.Codigo -ne 0) { Falhar "Erro ao consultar o PostgreSQL: $($existeUsuario.Saida)" }

    $precisaNovaSenha = $true
    if ($existeUsuario.Saida -eq '1') {
        if ($senhaBanco) {
            $env:PGPASSWORD = $senhaBanco
            $loginAntigo = Rodar-Sql $pastaBin $PortaPg $UsuarioBanco 'postgres' 'SELECT 1'
            if ($loginAntigo.Codigo -eq 0) { $precisaNovaSenha = $false }
            $env:PGPASSWORD = $senhaAdminPg
        }
        if ($precisaNovaSenha) {
            $senhaBanco = Nova-SenhaAleatoria
            $r = Rodar-Sql $pastaBin $PortaPg $AdminPg 'postgres' "ALTER ROLE $UsuarioBanco WITH LOGIN PASSWORD '$senhaBanco'"
            if ($r.Codigo -ne 0) { Falhar "Não consegui atualizar o usuário do banco: $($r.Saida)" }
            Escrever-Ok "Usuário '$UsuarioBanco' já existia: gerei uma senha nova para ele."
        } else {
            Escrever-Ok "Usuário '$UsuarioBanco' já existe e a senha guardada continua valendo."
        }
    } else {
        $senhaBanco = Nova-SenhaAleatoria
        $r = Rodar-Sql $pastaBin $PortaPg $AdminPg 'postgres' "CREATE ROLE $UsuarioBanco WITH LOGIN PASSWORD '$senhaBanco'"
        if ($r.Codigo -ne 0) { Falhar "Não consegui criar o usuário do banco: $($r.Saida)" }
        Escrever-Ok "Usuário '$UsuarioBanco' criado (a senha foi gerada automaticamente e fica só neste PC)."
    }

    $existeBanco = Rodar-Sql $pastaBin $PortaPg $AdminPg 'postgres' "SELECT 1 FROM pg_database WHERE datname='$NomeBanco'"
    if ($existeBanco.Codigo -ne 0) { Falhar "Erro ao consultar o PostgreSQL: $($existeBanco.Saida)" }
    if ($existeBanco.Saida -eq '1') {
        $dono = Rodar-Sql $pastaBin $PortaPg $AdminPg 'postgres' "SELECT pg_catalog.pg_get_userbyid(datdba) FROM pg_database WHERE datname='$NomeBanco'"
        if ($dono.Saida -ne $UsuarioBanco) {
            Escrever-Aviso "O banco '$NomeBanco' já existe, mas o dono é '$($dono.Saida)'. Ajustando o dono para '$UsuarioBanco'..."
            $r = Rodar-Sql $pastaBin $PortaPg $AdminPg 'postgres' "ALTER DATABASE $NomeBanco OWNER TO $UsuarioBanco"
            if ($r.Codigo -ne 0) { Falhar "Não consegui ajustar o dono do banco: $($r.Saida)" }
        }
        Escrever-Ok "Banco '$NomeBanco' já existe: nada foi apagado."
    } else {
        $r = Rodar-Sql $pastaBin $PortaPg $AdminPg 'postgres' "CREATE DATABASE $NomeBanco OWNER $UsuarioBanco ENCODING 'UTF8' TEMPLATE template0"
        if ($r.Codigo -ne 0) { Falhar "Não consegui criar o banco '$NomeBanco': $($r.Saida)" }
        Escrever-Ok "Banco '$NomeBanco' criado."
    }

    # A partir daqui o sistema usa o próprio usuário, e não mais o administrador do PostgreSQL.
    $env:PGPASSWORD = $senhaBanco
    $teste = Rodar-Sql $pastaBin $PortaPg $UsuarioBanco $NomeBanco 'SELECT 1'
    if ($teste.Codigo -ne 0) { Falhar "O usuário '$UsuarioBanco' não conseguiu entrar no banco '$NomeBanco': $($teste.Saida)" }

    # ------------------------------------------------------------------
    Escrever-Titulo "5/6  Criando as tabelas"
    $temTabelas = Rodar-Sql $pastaBin $PortaPg $UsuarioBanco $NomeBanco "SELECT to_regclass('public.movimentacao') IS NOT NULL"
    if ($temTabelas.Saida -eq 't') {
        Escrever-Ok "As tabelas já existem: nada foi alterado."
    } else {
        $r = Rodar-ArquivoSql $pastaBin $PortaPg $UsuarioBanco $NomeBanco $ArquivoSchema
        if ($r.Codigo -ne 0) { Falhar "Erro ao criar as tabelas: $($r.Saida)" }
        Escrever-Ok "Tabelas, regras e consultas criadas."
    }

    # Pastas e arquivo de configuração (guarda a senha do banco SÓ neste PC).
    $novaConfig = [ordered]@{
        DB_PASSWORD                = $senhaBanco
        SPRING_DATASOURCE_URL      = "jdbc:postgresql://localhost:$PortaPg/$NomeBanco"
        SPRING_DATASOURCE_USERNAME = $UsuarioBanco
        SERVER_PORT                = "$PortaApp"
        ESTOQUE_FOTOS_PASTA        = $PastaFotos
        ESTOQUE_JAVA               = $java.Caminho
        ESTOQUE_PG_BIN             = $pastaBin
        ESTOQUE_PG_PORTA           = "$PortaPg"
        ESTOQUE_DB_NOME            = $NomeBanco
        ESTOQUE_DB_USUARIO         = $UsuarioBanco
    }
    Gravar-ArquivoEnv $ArquivoEnv $novaConfig
    if (Restringir-Acesso $ArquivoEnv) { Escrever-Ok "Configuração salva em config\estoque.env (acesso restrito)." }
    else { Escrever-Aviso "Configuração salva em config\estoque.env, mas não consegui restringir o acesso ao arquivo." }

    # ------------------------------------------------------------------
    Escrever-Titulo "6/6  Primeiro administrador e teste final"

    $quantosUsuarios = Rodar-Sql $pastaBin $PortaPg $UsuarioBanco $NomeBanco 'SELECT count(*) FROM usuario'
    if ($quantosUsuarios.Codigo -ne 0) { Falhar "Erro ao consultar os usuários: $($quantosUsuarios.Saida)" }
    $precisaAdmin = ([int]$quantosUsuarios.Saida -eq 0)

    $loginAdmin = $null
    if ($precisaAdmin) {
        Write-Host ""
        Escrever-Info "Vamos criar o primeiro administrador do sistema (quem cadastra peças e usuários)."
        $loginAdmin = $env:ESTOQUE_ADMIN_LOGIN
        if (-not $loginAdmin) {
            $loginAdmin = Read-Host "Login do administrador [admin]"
            if (-not $loginAdmin) { $loginAdmin = 'admin' }
        }
        if ($loginAdmin -notmatch '^[A-Za-z0-9._-]{3,30}$') {
            Falhar "Login inválido: '$loginAdmin'." "Use de 3 a 30 letras, números, ponto, hífen ou sublinhado, sem espaços."
        }
        $nomeAdmin = Valor-Ou $env:ESTOQUE_ADMIN_NOME ''
        if (-not $nomeAdmin) {
            $nomeAdmin = Read-Host "Nome do administrador [Administrador]"
            if (-not $nomeAdmin) { $nomeAdmin = 'Administrador' }
        }
        $senhaAdmin = $env:ESTOQUE_ADMIN_SENHA
        if (-not $senhaAdmin) {
            while ($true) {
                $senhaAdmin = Ler-SenhaOculta "Senha do administrador (mínimo 8 caracteres)"
                if ($senhaAdmin.Length -lt 8) { Escrever-Aviso "A senha precisa ter pelo menos 8 caracteres."; continue }
                $confirmacao = Ler-SenhaOculta "Digite a senha de novo"
                if ($confirmacao -ne $senhaAdmin) { Escrever-Aviso "As senhas não são iguais. Vamos de novo."; continue }
                break
            }
        } elseif ($senhaAdmin.Length -lt 8) {
            Falhar "A senha do administrador precisa ter pelo menos 8 caracteres."
        }
        # Só no processo do teste: o sistema lê estas variáveis na primeira partida e cria o usuário.
        $env:ADMIN_LOGIN = $loginAdmin
        $env:ADMIN_SENHA = $senhaAdmin
        $env:ADMIN_NOME  = $nomeAdmin
    } else {
        Escrever-Ok "O sistema já tem $($quantosUsuarios.Saida) usuário(s): nenhum administrador novo será criado."
    }

    if (Testar-Porta $PortaApp) {
        Falhar "A porta $PortaApp já está em uso." "O sistema já pode estar ligado (rode o 3_PARAR.bat) ou outro programa usa esta porta."
    }

    Escrever-Info "Ligando o sistema para testar (pode levar até 1 minuto)..."
    Carregar-EnvNoProcesso $novaConfig
    $logApp = Join-Path $PastaLogs 'instalacao-teste-sistema.log'
    $logErro = Join-Path $PastaLogs 'instalacao-teste-sistema-erro.log'
    $processoApp = Start-Process -FilePath $java.Caminho -ArgumentList @('-jar', "`"$ArquivoJar`"") `
        -WorkingDirectory $Pasta -WindowStyle Hidden -PassThru `
        -RedirectStandardOutput $logApp -RedirectStandardError $logErro

    $subiu = $false
    for ($i = 0; $i -lt 120; $i++) {
        if ($processoApp.HasExited) { break }
        if (Sistema-Respondendo $PortaApp) { $subiu = $true; break }
        Start-Sleep -Seconds 1
    }
    if (-not $subiu) {
        Falhar "O sistema não ligou." "Abra o arquivo dados\logs\instalacao-teste-sistema.log (e o -erro.log) e envie para quem cuida do sistema."
    }
    Escrever-Ok "O sistema ligou e a tela de login respondeu."

    if ($precisaAdmin) {
        $existeAdmin = Rodar-Sql $pastaBin $PortaPg $UsuarioBanco $NomeBanco "SELECT count(*) FROM usuario WHERE login='$loginAdmin' AND perfil='ADMIN' AND ativo"
        if ($existeAdmin.Saida -ne '1') { Falhar "O administrador não foi criado. Veja dados\logs\instalacao-teste-sistema.log" }
        Escrever-Ok "Administrador '$loginAdmin' criado."
    }

    # Desliga o teste (o 2_INICIAR.bat é quem liga de verdade).
    Stop-Process -Id $processoApp.Id -Force -ErrorAction SilentlyContinue
    $processoApp.WaitForExit(15000) | Out-Null
    $processoApp = $null
    Remove-Item Env:ADMIN_LOGIN, Env:ADMIN_SENHA, Env:ADMIN_NOME -ErrorAction SilentlyContinue

    # ------------------------------------------------------------------
    Write-Host ""
    Write-Host "  ==========================================" -ForegroundColor Green
    Write-Host "   INSTALAÇÃO CONCLUÍDA COM SUCESSO" -ForegroundColor Green
    Write-Host "  ==========================================" -ForegroundColor Green
    Write-Host ""
    Mostrar-Enderecos $PortaApp
    Write-Host ""
    Escrever-Info "O sistema foi desligado ao fim do teste. PRÓXIMOS PASSOS:"
    Escrever-Info "  1) Dê dois cliques em  2_INICIAR.bat  para ligar o sistema."
    Escrever-Info "  2) Dê dois cliques em  5_REDE_E_AUTOSTART.bat  (libera o acesso pelo celular e por outros PCs,"
    Escrever-Info "     liga o sistema sozinho com o Windows e agenda o backup diário)."
    Escrever-Info "  3) Use  4_ENDERECO.bat  para ver o endereço e o QR code do celular."
}
catch {
    Write-Host ""
    Write-Host "  ==========================================" -ForegroundColor Red
    Write-Host "   A INSTALAÇÃO NÃO FOI CONCLUÍDA" -ForegroundColor Red
    Write-Host "  ==========================================" -ForegroundColor Red
    Write-Host ""
    Write-Host "  $($_.Exception.Message)" -ForegroundColor Red
    Write-Host ""
    Write-Host "  Nada foi apagado. Corrija o problema acima e rode o 1_INSTALAR.bat de novo." -ForegroundColor Yellow
    $codigoSaida = 1
}
finally {
    if ($processoApp -and -not $processoApp.HasExited) { Stop-Process -Id $processoApp.Id -Force -ErrorAction SilentlyContinue }
    Remove-Item Env:PGPASSWORD -ErrorAction SilentlyContinue
    if ($transcricaoAtiva) { try { Stop-Transcript | Out-Null } catch { } }
}
if ($codigoSaida) { exit $codigoSaida }
