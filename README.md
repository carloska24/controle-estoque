<div align="center">

# 📦 Controle de Estoque de Peças — Manutenção SMT

**Sistema web para controlar o estoque de peças de manutenção de uma linha SMT:**
cadastro, entrada, retirada com responsável, localização física, validade, alertas de reposição, histórico imutável e etiquetas QR.

![Java](https://img.shields.io/badge/Java-21-orange?logo=openjdk&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4.2.0-6DB33F?logo=springboot&logoColor=white)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-18-336791?logo=postgresql&logoColor=white)
![Thymeleaf](https://img.shields.io/badge/Thymeleaf-templates-005F0F?logo=thymeleaf&logoColor=white)
![Tailwind](https://img.shields.io/badge/Tailwind%20CSS-CDN-38BDF8?logo=tailwindcss&logoColor=white)
![Testes](https://img.shields.io/badge/testes-149%20JUnit%20%2B%2019%20SQL-brightgreen)

</div>

---

## 📑 Sumário

1. [Sobre o projeto](#-sobre-o-projeto)
2. [Funcionalidades](#-funcionalidades)
3. [Tecnologias utilizadas](#-tecnologias-utilizadas)
4. [Arquitetura](#-arquitetura)
5. [Modelo de dados](#-modelo-de-dados)
6. [Regras de negócio](#-regras-de-negócio)
7. [Perfis e permissões](#-perfis-e-permissões)
8. [Instalação e execução](#-instalação-e-execução)
9. [Configuração (variáveis de ambiente)](#-configuração-variáveis-de-ambiente)
10. [Como usar o sistema](#-como-usar-o-sistema)
11. [Rotas da aplicação](#-rotas-da-aplicação)
12. [Testes automatizados](#-testes-automatizados)
13. [Segurança](#-segurança)
14. [Backup](#-backup)
15. [Estrutura de pastas](#-estrutura-de-pastas)
16. [Roadmap](#-roadmap)
17. [Limitações conhecidas](#-limitações-conhecidas)
18. [Autor e licença](#-autor-e-licença)

---

## 🎯 Sobre o projeto

A manutenção do setor de SMT (montagem de placas eletrônicas) usa muitas peças pequenas e caras: bicos, filtros, correias, graxas com prazo de validade. Sem controle, a peça some, vence na gaveta ou falta no momento da máquina parada.

Este sistema responde, a qualquer hora, às perguntas:

- **O que temos?** Quantas peças, em que condição e em que gaveta.
- **Quem retirou, quando e para qual máquina?**
- **O que vai vencer ou acabar?** Alertas direto no painel.
- **De qual lote devo retirar primeiro?** Critério PEPS (primeiro que vence, primeiro que sai).

### Decisões de projeto

| Item | Decisão |
|---|---|
| Plataforma | Aplicação web responsiva, usada no PC e no celular/tablet pelo navegador |
| Rede | Somente rede interna, em servidor local da empresa |
| Usuários | Poucos usuários, cada um com login individual (nada de "nome digitado à mão") |
| Leitura de código | PC: leitor USB (age como teclado). Celular: câmera (planejado, veja o [Roadmap](#-roadmap)) |
| Integrações | Nenhuma (sem ERP) |
| Alertas | Somente no painel do sistema, sem e-mail |
| Saldo | **Nunca é digitado**: é sempre a soma das movimentações |

---

## ✨ Funcionalidades

### Estoque
- **Cadastro de peças** (a "ficha", feita uma única vez): código de barras (opcional), **código interno gerado pelo sistema** (`P-00123`), part number, nome, descrição, unidade, fabricante, fornecedores, máquinas compatíveis, controle de validade, ponto de pedido, quantidade sugerida de compra e **foto opcional**.
- **Entrada de estoque**: quantidade, condição (`NOVA`, `USADA`, `RUIM`), posição, lote, validade e nota fiscal.
- **Retirada de estoque** com máquina de destino e motivo (`CORRETIVA`, `PREVENTIVA`, `VENCIMENTO`, `OUTROS`). Bloqueia retirada maior que o saldo e sugere o lote pelo **PEPS**.
- **Retirada de peça USADA** só com a autorização de um administrador (registrada com quem autorizou).
- **Devolução** ligada à retirada original, sem poder devolver mais do que o pendente.
- **Posição física** padronizada `Armário-Prateleira-Gaveta` (ex.: `A-02-C`), com saldo por posição.

### Consulta e alertas
- **Pesquisa única** por nome, código de barras, código interno, part number, fabricante, fornecedor, máquina ou posição, com filtros por condição, abaixo do ponto de pedido e validade próxima.
- **Painel inicial** com: reposição necessária, validade (vencidos, 7, 15 e 30 dias) e últimas movimentações.
- **Selo de alertas** em todas as telas, com o total de pendências.
- **Exportação da lista de reposição** em planilha (CSV, abre direto no Excel).
- **Histórico completo** com filtros (período, peça, tipo, condição, usuário e máquina) e paginação.

### Etiquetas e fotos
- **QR Code** com o código interno de cada peça.
- **Folha de etiquetas para impressão** (70 × 35 mm), uma a uma ou em lote.
- **Foto opcional** da peça: no cadastro ou depois (adicionar, trocar, remover).

### Administração
- **Cadastros de apoio**: fabricantes, fornecedores, máquinas, posições e usuários, todos com ativar/inativar (nada é apagado).
- **Gestão de usuários**: criar, inativar/reativar e trocar senha, com travas (não é possível inativar a si mesmo nem o último administrador).

---

## 🛠 Tecnologias utilizadas

| Camada | Tecnologia | Para quê |
|---|---|---|
| Linguagem | **Java 21** | Todo o back-end |
| Framework | **Spring Boot 4.2.0** | Aplicação web, injeção de dependências, configuração |
| Web | **Spring MVC** | Controllers e rotas |
| Telas | **Thymeleaf** + `thymeleaf-extras-springsecurity6` | Páginas HTML geradas no servidor |
| Estilo | **Tailwind CSS** (via CDN) | Interface responsiva (celular, tablet e PC) |
| Segurança | **Spring Security** + **BCrypt** | Login, perfis, CSRF e senhas com hash |
| Acesso a dados | **Spring Data JDBC** + **JdbcTemplate** | Cadastros simples (repositórios) e consultas SQL (views) |
| Banco | **PostgreSQL 18** | Dados, views, triggers e restrições |
| Migrações | **Flyway** | Versionamento do esquema (`V1__schema.sql`) |
| QR Code | **ZXing** 3.5.3 | Geração das etiquetas |
| Build | **Maven** (Maven Wrapper) | Compilar, testar e empacotar |
| Testes | **JUnit 5**, **AssertJ**, **Mockito**, **MockMvc**, **Spring Security Test** | 149 testes automatizados |
| Linguagens do repositório | Java, SQL (PL/pgSQL), HTML/Thymeleaf, YAML, Batch | |

> **Por que Spring Data JDBC e não JPA?** Para este projeto o SQL explícito é mais claro (e mais fácil de estudar) do que o mapeamento automático do JPA. Os cadastros simples usam repositórios; as consultas com várias tabelas usam `JdbcTemplate` direto nas views do banco.

---

## 🏗 Arquitetura

Aplicação **monolítica em camadas**, organizada **por funcionalidade** (cada pasta tem seu controller, serviço e modelos):

```mermaid
flowchart LR
    N["Navegador<br/>(PC com leitor USB / celular)"] -->|HTTP| S["Spring Security<br/>login · perfil · CSRF"]
    S --> C["Controllers<br/>(Spring MVC)"]
    C --> V["Thymeleaf<br/>(páginas HTML)"]
    C --> SV["Services<br/>(regras e transações)"]
    SV --> R["Repositories / JdbcTemplate"]
    R --> DB[("PostgreSQL 18<br/>tabelas · views · triggers")]
    SV --> F[("Pasta de fotos<br/>(disco)")]
```

**Princípio central:** as regras mais importantes (saldo nunca negativo, histórico imutável, autorização de peça usada, validade obrigatória) estão **no próprio banco de dados**, como `triggers` e `CHECK`. Mesmo que alguém acesse o banco sem passar pelo sistema, as regras continuam valendo. O Java faz a parte amigável (mensagens claras em português, PEPS, telas).

---

## 🗄 Modelo de dados

Regra de ouro: **o saldo nunca é digitado**. Existe um **livro-razão** (`movimentacao`) onde só se faz `INSERT`; o saldo é a soma das linhas.

```mermaid
erDiagram
    USUARIO ||--o{ MOVIMENTACAO : "faz / autoriza"
    FABRICANTE ||--o{ PECA : fabrica
    PECA ||--o{ LOTE : possui
    PECA ||--o{ MOVIMENTACAO : movimenta
    LOTE ||--o{ MOVIMENTACAO : "pertence a"
    POSICAO ||--o{ MOVIMENTACAO : "guarda em"
    MAQUINA ||--o{ MOVIMENTACAO : "destino"
    PECA }o--o{ FORNECEDOR : "peca_fornecedor"
    PECA }o--o{ MAQUINA : "peca_maquina"
    MOVIMENTACAO ||--o{ MOVIMENTACAO : "devolução aponta a saída"
```

### Tabelas

| Tabela | Conteúdo |
|---|---|
| `usuario` | Login, senha (hash BCrypt), perfil (`ADMIN`/`OPERADOR`), ativo |
| `fabricante`, `fornecedor`, `maquina` | Cadastros de apoio |
| `posicao` | Armário, prateleira, gaveta (o código `A-02-C` é gerado) |
| `peca` | A ficha da peça (código interno, ponto de pedido, `controla_validade`, foto...) |
| `peca_fornecedor`, `peca_maquina` | Ligações muitos-para-muitos |
| `lote` | Número do lote e validade (`NULL` = validade indeterminada) |
| `movimentacao` | **Livro-razão**: `ENTRADA`, `SAIDA`, `DEVOLUCAO`, `AJUSTE_POS`, `AJUSTE_NEG` |

### Views (consultas prontas no banco)

| View | Para quê |
|---|---|
| `v_saldo` | Saldo por peça, lote, posição e condição |
| `v_saldo_peca` | Saldo por peça: `saldo_nova`, `saldo_usada`, `saldo_ruim`, `saldo_disponivel` |
| `v_reposicao` | Peças com saldo disponível ≤ ponto de pedido |
| `v_vencimentos` | Lotes vencidos ou a vencer, por faixa (`VENCIDO`, `ATE_7_DIAS`, `ATE_15_DIAS`, `ATE_30_DIAS`) |
| `v_peps` | Ordem de retirada (primeiro que vence, primeiro que sai) |
| `v_localizacao` | Onde cada peça está guardada |

O esquema completo está em [`schema.sql`](schema.sql) (cópia versionada pelo Flyway em `estoque/src/main/resources/db/migration/V1__schema.sql`).

---

## 📏 Regras de negócio

| # | Regra |
|---|---|
| 1 | **Saldo disponível = NOVA + USADA.** Peça `RUIM` (defeituosa) fica separada e não entra no saldo disponível. |
| 2 | **Saldo nunca fica negativo.** O banco bloqueia (com trava por peça, para duas retiradas simultâneas não passarem juntas). |
| 3 | **Retirada exige máquina de destino e motivo.** O usuário que retira é sempre o usuário logado. |
| 4 | **PEPS:** a retirada consome primeiro o lote que vence antes. Se um lote não basta, a retirada é dividida entre lotes. |
| 5 | **Lote vencido não vai para a máquina.** Só sai com o motivo `VENCIMENTO` (descarte), e esse motivo só pega lotes vencidos. Lote que vence hoje ainda pode ser usado. |
| 6 | **Peça USADA só sai com autorização de um ADMIN ativo.** O operador pede ao admin para digitar login e senha na tela; se o próprio admin retira, a autorização é automática e fica registrada. |
| 7 | **Peça que controla validade exige validade na entrada.** |
| 8 | **Devolução** precisa apontar a retirada original e não pode exceder o pendente. |
| 9 | **Nada é apagado.** Erros se corrigem com **ajuste** (positivo ou negativo) com justificativa obrigatória. `UPDATE`, `DELETE` e `TRUNCATE` em `movimentacao` são bloqueados pelo banco. |
| 10 | **Reposição necessária:** saldo disponível **menor ou igual** ao ponto de pedido (peças sem ponto de pedido nunca entram). |
| 11 | **Peças sem validade** não geram alertas de vencimento. |
| 12 | **Quantidades** aparecem sem zeros sobrando (`5` e `2,5`, não `5.000`). |

---

## 👥 Perfis e permissões

| Ação | OPERADOR | ADMIN |
|---|:---:|:---:|
| Ver painel, alertas e histórico | ✅ | ✅ |
| Pesquisar peças | ✅ | ✅ |
| Dar entrada | ✅ | ✅ |
| Retirar (NOVA) e devolver | ✅ | ✅ |
| Retirar peça USADA | ⚠️ só com autorização de um admin | ✅ (automática) |
| Ver fotos e QR | ✅ | ✅ |
| Cadastrar peças, enviar foto, imprimir etiquetas | ❌ | ✅ |
| Cadastros de apoio (fabricantes, fornecedores, máquinas, posições) | ❌ | ✅ |
| Gerenciar usuários | ❌ | ✅ |

O controle é feito **por rota** no Spring Security e testado automaticamente (um operador que monta a requisição na mão também recebe `403`).

---

## 🚀 Instalação e execução

### Pré-requisitos

| Item | Versão |
|---|---|
| JDK | **21** (ex.: Eclipse Temurin) |
| PostgreSQL | **18** (testado também no 16) |
| Git | qualquer versão recente |
| Maven | **não precisa instalar**: o projeto traz o *Maven Wrapper* (`mvnw`) |

### 1. Clonar o repositório

```powershell
git clone https://github.com/carloska24/controle-estoque.git
cd controle-estoque
```

### 2. Criar o usuário e os bancos no PostgreSQL

Conecte como administrador do PostgreSQL (`psql -U postgres`) e rode (troque `SUA_SENHA_AQUI` por uma senha sua — **nunca coloque a senha no código**):

```sql
CREATE USER estoque_app WITH PASSWORD 'SUA_SENHA_AQUI';
CREATE DATABASE estoque       OWNER estoque_app ENCODING 'UTF8';
CREATE DATABASE estoque_teste OWNER estoque_app ENCODING 'UTF8';
```

### 3. Criar as tabelas

Execute o esquema **como o próprio `estoque_app`** (assim ele é dono das tabelas):

```powershell
psql -U estoque_app -d estoque -f schema.sql
psql -U estoque_app -d estoque_teste -f schema.sql
```

> Alternativa no Windows: o script [`instalar_banco.bat`](instalar_banco.bat) cria o banco `estoque` e executa o `schema.sql` de forma guiada.

O Flyway assume que o esquema já existe como **versão 1** (`baseline`) e aplica automaticamente qualquer migração futura (`V2`, `V3`...).

### 4. Configurar as variáveis de ambiente

Veja a [tabela completa](#-configuração-variáveis-de-ambiente). O mínimo para a primeira execução (PowerShell, vale só para esta janela):

```powershell
$env:DB_PASSWORD = "a-senha-do-estoque_app"
$env:ADMIN_LOGIN = "admin"
$env:ADMIN_SENHA = "uma-senha-forte-aqui"
```

Para guardar de forma permanente no Windows (variável de usuário):

```powershell
[Environment]::SetEnvironmentVariable("DB_PASSWORD", "a-senha-do-estoque_app", "User")
```

### 5. Rodar o sistema

```powershell
cd estoque
.\mvnw.cmd spring-boot:run
```

Abra **http://localhost:8080** e entre com o `ADMIN_LOGIN` / `ADMIN_SENHA` definidos.

> O administrador inicial é criado **uma única vez**, quando o banco ainda não tem nenhum usuário. Depois disso as variáveis `ADMIN_*` não são mais usadas e podem ser removidas. Os demais usuários são criados pela tela **Usuários**.

### 6. Gerar o pacote para o servidor (opcional)

```powershell
.\mvnw.cmd clean package -DskipTests
java -jar target\estoque-0.0.1-SNAPSHOT.jar
```

Em Linux/macOS, use `./mvnw` no lugar de `.\mvnw.cmd`.

---

## ⚙ Configuração (variáveis de ambiente)

Nenhum segredo fica em arquivo versionado. Tudo o que é sensível vem do ambiente.

| Variável | Obrigatória | Descrição | Padrão |
|---|:---:|---|---|
| `DB_PASSWORD` | ✅ | Senha do usuário `estoque_app` no PostgreSQL | — |
| `ADMIN_LOGIN` | só na 1ª vez | Login do primeiro administrador | — |
| `ADMIN_SENHA` | só na 1ª vez | Senha do primeiro administrador | — |
| `ADMIN_NOME` | não | Nome exibido do primeiro administrador | `Administrador` |
| `SPRING_DATASOURCE_URL` | não | URL do banco (para apontar para outro banco/servidor) | `jdbc:postgresql://localhost:5432/estoque` |
| `ESTOQUE_FOTOS_PASTA` | não | Pasta onde ficam as fotos das peças (**fora do repositório**) | `C:/estoque-dados/fotos` |

Outros ajustes ficam em [`application.yml`](estoque/src/main/resources/application.yml): porta (`8080`), limite de upload (5 MB por foto) e conexão com o banco.

---

## 📖 Como usar o sistema

### Primeiros passos (administrador)

1. **Entre** com o login do administrador.
2. Em **Usuários**, crie os demais usuários (perfil `OPERADOR` ou `ADMIN`). A senha precisa ter pelo menos 8 caracteres.
3. Cadastre os **apoios**, nesta ordem: **Fabricantes**, **Fornecedores**, **Máquinas** e **Posições** (armário, prateleira, gaveta).
4. Em **Peças**, cadastre cada peça (uma única vez). A foto é opcional.
5. Em **Peças**, marque as peças e clique em **Imprimir etiquetas** para colar o QR em cada gaveta ou embalagem.

### Dia a dia — dar entrada

1. Menu **Dar entrada**.
2. **Leia a etiqueta** com o leitor USB (o campo já abre focado) ou digite o nome da peça. Se houver várias, toque na certa.
3. Informe **quantidade**, **condição**, **posição** e, se houver, **lote**, **validade** e **nota fiscal**.
4. **Registrar entrada.** Peças que controlam validade exigem a data.

### Dia a dia — retirar uma peça

1. Menu **Retirar**.
2. **Leia o código** ou digite o nome. A tela mostra o **saldo** e a caixa **"Retire primeiro de (PEPS)"** com o lote e a gaveta.
3. Informe a **quantidade**, a **máquina de destino** e o **motivo**.
4. **Retirar.** Se pedir mais do que existe, o sistema recusa e explica.

| Situação | O que acontece |
|---|---|
| Peça `USADA` e você é **operador** | Peça ao administrador para digitar login e senha dele na caixa amarela |
| Peça `USADA` e você é **admin** | Autorização automática (fica registrada) |
| Existe lote **vencido** | Aparece numa caixa vermelha; só sai com o motivo `VENCIMENTO` |

### Devolver uma peça não usada

Menu **Devolução**, escolha a retirada pendente e informe a quantidade devolvida (nunca mais do que o pendente).

### Pesquisar

Menu **Buscar**: um único campo procura em nome, códigos, part number, fabricante, fornecedor, máquina e posição. Os filtros limitam por condição (Nova, Usada ou Ruim), por "abaixo do ponto de pedido" e por "validade próxima ou vencida". O resultado destaca a **posição** onde está cada peça.

### Painel e alertas

- O **sino com número** no topo de todas as telas mostra o total de alertas e leva ao painel.
- **Reposição necessária:** peças no ponto de pedido ou abaixo, com a quantidade sugerida de compra. **Exportar planilha** gera o CSV para o Excel.
- **Validade:** quadros de **Vencidos / até 7 / até 15 / até 30 dias** e a lista de lotes com o prazo.
- **Últimas movimentações:** as 10 mais recentes, com atalho para o histórico completo.

### Histórico

Menu **Histórico**: filtre por período, peça, tipo, condição, usuário e máquina. Cada linha mostra quem fez, quando, onde, lote, validade, máquina, motivo e quem autorizou. É **somente leitura**.

### Etiquetas QR

O QR guarda o **código interno** (`P-00123`). Ao lê-lo nas telas de retirada ou entrada, a peça é encontrada na hora. Impressão: abra **Peças**, use **Etiqueta** (uma peça) ou marque várias e **Imprimir etiquetas das peças marcadas** (até 100 por vez), depois **Imprimir**.

### Fotos

Na lista de **Peças**: **Adicionar foto**, **Trocar foto** ou **Remover foto**. Aceita JPG, PNG e WebP de até 5 MB. A foto aparece nas telas de retirada e entrada para conferir se é a peça certa.

### Dicas para o leitor de código de barras USB

O leitor funciona como um teclado: digita o código e aperta **Enter**. Por isso o campo de código das telas de retirada e entrada já abre **com o cursor ativo** e envia sozinho.

---

## 🧭 Rotas da aplicação

### Para qualquer usuário logado

| Rota | Método | Função |
|---|---|---|
| `/login` | GET | Tela de login (pública) |
| `/` | GET | Painel inicial |
| `/buscar` | GET | Pesquisa de peças |
| `/entradas` | GET / POST | Dar entrada |
| `/retiradas` | GET / POST | Retirar peça |
| `/devolucoes` | GET / POST | Devolução |
| `/historico` | GET | Histórico de movimentações |
| `/reposicao.csv` | GET | Exporta a reposição para o Excel |
| `/fotos/{id}` | GET | Foto da peça |
| `/qr/{id}.png` | GET | QR Code da peça |

### Somente ADMIN

| Rota | Método | Função |
|---|---|---|
| `/usuarios` | GET / POST | Listar e criar usuários |
| `/usuarios/{id}/alternar-status` | POST | Inativar / reativar |
| `/usuarios/{id}/senha` | POST | Trocar senha |
| `/pecas` | GET / POST | Listar e cadastrar peças |
| `/pecas/{id}/foto` | POST | Adicionar ou trocar foto |
| `/pecas/{id}/foto/remover` | POST | Remover foto |
| `/pecas/etiquetas` | GET | Folha de etiquetas |
| `/fabricantes`, `/fornecedores`, `/maquinas`, `/posicoes` | GET / POST | Cadastros de apoio |
| `/{cadastro}/{id}/alternar-status` | POST | Inativar / reativar o cadastro |

---

## 🧪 Testes automatizados

O projeto tem **149 testes JUnit** e **19 testes SQL** das regras do banco.

| Tipo | O que cobre |
|---|---|
| Serviços (com banco real) | Saldo, PEPS, lote vencido, retirada, devolução, entrada, alertas, histórico, foto, usuários |
| Controllers (`MockMvc`) | Telas, redirecionamentos, validações, formulários |
| Segurança | Login, acesso por perfil, rotas bloqueadas para operador, CSRF |
| Unidade pura | QR Code (gera e lê de volta), formato de números, CSV |
| SQL (`teste_regras.sql`) | 19 testes das triggers e restrições do próprio banco |

### Como rodar

```powershell
cd estoque
.\mvnw.cmd test
```

Resultado esperado: **149 testes, 0 falhas**. Para as regras do banco (**só em banco de teste!**):

```powershell
psql -U estoque_app -d estoque_teste -f ..\teste_regras.sql
```

Esperado: **19 OK, 0 falhas**.

> ⚠️ Os testes usam sempre o banco **`estoque_teste`** (configurado em `src/test/resources/application.yml`), nunca o `estoque`. Como o histórico é imutável, os testes **não apagam** as movimentações que criam; o banco de teste vai crescendo e isso é normal. As fotos de teste vão para a pasta temporária do sistema.

---

## 🔒 Segurança

| Cuidado | Como foi tratado |
|---|---|
| Senhas | Hash **BCrypt**; nunca em texto puro |
| Segredos | Nenhuma senha no código ou no Git: variáveis de ambiente |
| Primeiro administrador | Criado por variáveis de ambiente, sem senha fixa |
| Acesso | Spring Security com perfis por rota; página `403` amigável |
| CSRF | Ativo em todos os formulários `POST` |
| SQL Injection | Todo valor vindo do usuário entra por parâmetro (`?`) |
| Histórico | Imutável: `UPDATE`, `DELETE` e `TRUNCATE` bloqueados por trigger |
| Upload de foto | Tipo conferido pelo **conteúdo** (não pela extensão), limite de 5 MB, nome gerado pelo sistema (protege contra `../../`), `X-Content-Type-Options: nosniff` |
| Planilha (CSV) | Textos que começam com `=`, `+`, `-` ou `@` recebem um apóstrofo (evita execução de fórmula no Excel) |
| Concorrência | Trava por peça (`pg_advisory_xact_lock`) impede duas retiradas simultâneas de estourarem o saldo |
| Usuários | Não é possível inativar a si mesmo nem o último administrador ativo |

> 🌐 O sistema foi pensado para a **rede interna**. Para a câmera do celular funcionar é preciso **HTTPS** (veja o [Roadmap](#-roadmap)).

---

## 💾 Backup

O backup automático diário ainda está no [Roadmap](#-roadmap) (etapa 3.4). Enquanto isso, faça manualmente:

```powershell
pg_dump -U estoque_app -d estoque -F c -f "D:\backup\estoque_$(Get-Date -Format yyyy-MM-dd).dump"
```

E copie também a **pasta de fotos** (`C:\estoque-dados\fotos` por padrão). Para restaurar:

```powershell
pg_restore -U estoque_app -d estoque --clean "D:\backup\estoque_2026-12-02.dump"
```

---

## 📂 Estrutura de pastas

```text
controle-estoque/
├── README.md
├── CLAUDE.md                  # contexto e decisões do projeto
├── schema.sql                 # esquema completo do banco (tabelas, views, triggers)
├── teste_regras.sql           # 19 testes SQL das regras do banco
├── instalar_banco.bat         # instalação guiada do banco (Windows)
└── estoque/                   # aplicação Spring Boot
    ├── pom.xml
    ├── mvnw / mvnw.cmd        # Maven Wrapper
    └── src/
        ├── main/
        │   ├── java/br/com/cadservice/estoque/
        │   │   ├── alerta/        # reposição, vencimentos, selo e CSV
        │   │   ├── fabricante/ fornecedor/ maquina/ posicao/   # cadastros de apoio
        │   │   ├── foto/          # fotos das peças e QR Code
        │   │   ├── historico/     # histórico com filtros e paginação
        │   │   ├── lote/
        │   │   ├── movimentacao/  # entrada, retirada (PEPS), devolução, autorização
        │   │   ├── peca/          # cadastro de peças e etiquetas
        │   │   ├── pesquisa/      # busca e sugestão PEPS
        │   │   ├── seguranca/     # Spring Security
        │   │   ├── usuario/       # usuários e administrador inicial
        │   │   └── web/           # login, painel, usuários, formatação
        │   └── resources/
        │       ├── application.yml
        │       ├── db/migration/V1__schema.sql
        │       └── templates/     # páginas Thymeleaf
        └── test/                  # 149 testes JUnit
```

---

## 🗺 Roadmap

| Etapa | Entrega | Status |
|---|---|:---:|
| 1.1 | Esquema do banco e regra de saldo | ✅ |
| 1.2 | Projeto Spring Boot, login e perfis | ✅ |
| 1.3 | Cadastros de apoio | ✅ |
| 1.4 | Cadastro de peças e entrada de estoque | ✅ |
| 1.5 | Retirada, bloqueio de saldo, autorização de peça usada e devolução | ✅ |
| 1.6 | Pesquisa e telas responsivas | ✅ |
| 1.7 | Revisão geral da Etapa 1 | ✅ |
| — | Cadastro de usuários pela tela; retirada e entrada por leitor de código | ✅ |
| 2.1 | Leitura por **câmera** e **HTTPS** interno | ⏳ depende do servidor/TI da empresa |
| 2.2 | Ponto de pedido, validade, PEPS e alertas | ✅ |
| 2.3 | Histórico de movimentações | ✅ |
| 3.1 | Relatórios em PDF e planilha | ⏳ |
| 3.2 | **Inventário** (contagem física e ajuste justificado) | ⏳ |
| 3.3 | Etiquetas QR e foto das peças | ✅ |
| 3.4 | Rotina de **backup** automático | ⏳ |

Ideias futuras: importação de peças por CSV, relatório de consumo por máquina e de peças mais usadas.

---

## ⚠ Limitações conhecidas

- **Câmera do celular:** ainda não implementada (precisa de HTTPS no servidor). O leitor USB já funciona.
- **Ajustes de estoque:** o banco já aceita `AJUSTE_POS`/`AJUSTE_NEG` (com justificativa), mas ainda **não há tela** para isso; ela virá com o Inventário (3.2).
- **Relatórios em PDF:** ainda não existem; hoje há o histórico na tela e a exportação CSV da reposição.
- **Nota fiscal:** é gravada no lote. Se uma nova entrada reaproveitar um lote que já existe (mesmo número e validade), a nota fiscal nova não é registrada. A correção exige uma migração de banco (`V2`).
- **Tailwind via CDN:** as telas precisam de internet para carregar o estilo. Para uso 100% offline na rede interna, o CSS deverá ser compilado e servido localmente.
- **Backup automático:** ainda manual (ver [Backup](#-backup)).

---

## 👤 Autor e licença

Projeto desenvolvido por **Carlos** ([@carloska24](https://github.com/carloska24)) como projeto de estudo de back-end Java (SENAI), para uso interno no controle de estoque da manutenção SMT.

**Licença:** ainda não definida. Enquanto não houver um arquivo `LICENSE`, todos os direitos ficam reservados ao autor.
