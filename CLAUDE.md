# Controle de Estoque de Peças | Manutenção SMT

> Este arquivo é o contexto completo do projeto. Leia tudo antes de começar.
> Quando um arquivo se chama `CLAUDE.md` na pasta do projeto, o Claude Code o lê automaticamente.

## 1. Sobre mim e como quero trabalhar

- Sou o Carlos, trabalho na CADSERVICE (setor de Desenvolvimento de Processos), em Campinas, e sou **estudante de back-end Java no SENAI**.
- Responda **sempre em português do Brasil**.
- **Explique o código** que gerar (o que faz e por quê), em nível de estudante.
- Antes de codificar cada etapa, mostre **um plano curto e espere meu OK**.
- Avance em **passos pequenos**, rode os testes e mostre o resultado.
- **Nunca grave senhas** no código nem em arquivos versionados. Use variável de ambiente (`DB_PASSWORD`) ou arquivo local no `.gitignore`. Não me peça para colar senhas no chat. Alterações de senha e de configuração de segurança do PostgreSQL são feitas por mim; você me diz o passo.
- Quero saídas organizadas e bem formatadas. Documentos para leitura devem ser entregues em PDF bem formatado.

## 2. O projeto

Sistema para controlar o estoque de peças da manutenção do setor de SMT: cadastro, entrada, retirada com identificação do responsável, localização física, validade e alertas de reposição.

### Decisões já tomadas

| Item | Decisão |
|---|---|
| Plataforma | Aplicação web responsiva (PWA), usada no PC e no celular/tablet pelo navegador |
| Rede | Somente rede interna. Servidor local na empresa |
| Usuários | 2 usuários, login individual (não texto livre) |
| Leitura de código | PC: leitor USB (funciona como teclado, campo sempre focado, envia Enter). Celular: câmera do navegador (EAN-13, Code 128, QR) |
| HTTPS | Câmera só funciona em HTTPS ou localhost. Será necessário HTTPS com certificado interno no servidor da empresa |
| Volume de peças | Desconhecido e variável. Projetar para milhares de itens |
| Dados iniciais | Tudo cadastrado do zero (importação CSV só como melhoria futura) |
| Integrações | Nenhuma (sem ERP) |
| Perfis | **ADMIN** (cadastros, ajustes, relatórios, usuários, autoriza retirada de peça Usada) e **OPERADOR** (retira, dá entrada, pesquisa). Dos 2 usuários, um é ADMIN e o outro OPERADOR |
| Peça USADA | Retirada **somente com autorização do administrador** (registrada com quem autorizou e quando) |
| Alertas | **Somente no painel do sistema** (sem e-mail). Contador de alertas no topo de todas as telas |
| Stack | Java + Spring Boot + PostgreSQL 18 (instalado no meu Windows) + front-end responsivo |

## 3. Requisitos funcionais

### 3.1 Cadastro de peças (a "ficha", feita uma única vez)
- Código de barras (lido ou digitado; opcional), **código interno** gerado pelo sistema (etiqueta QR), part number do fabricante, nome, descrição, unidade (UN, metro, litro, caixa...).
- Fabricante e fornecedores escolhidos em listas (uma peça pode ter vários fornecedores).
- Máquinas compatíveis: seleção múltipla.
- Checkbox **"Controla validade"**: marcado exige validade na entrada; desmarcado = validade indeterminada.
- Ponto de pedido (opcional) e quantidade sugerida de compra.
- Foto opcional. "Cadastrado por" automático (usuário logado, não editável).

### 3.2 Entrada de estoque
- Cada chegada de material é uma **entrada**: quantidade, condição (NOVA, USADA, RUIM), posição, lote/validade, nota fiscal (opcional). Usuário automático.
- NOVA: sem uso. USADA: retirada de máquina, funcional (reaproveitamento). RUIM: defeituosa, aguardando reparo/devolução/descarte (**não entra no saldo disponível**).

### 3.3 Retirada de estoque
- Informa peça (leitura ou busca), quantidade, condição, **máquina de destino** e **motivo** (CORRETIVA, PREVENTIVA, VENCIMENTO, OUTROS).
- Usuário que retira = usuário logado (automático). Subtrai o saldo automaticamente; bloqueia retirada maior que o saldo.
- Mostra o saldo restante antes de confirmar. No máximo 3 toques depois da leitura do código.
- Peça USADA: operador solicita, ADMIN autoriza na tela. Sem autorização a retirada não conclui. Se o próprio ADMIN retira, a autorização é imediata mas fica registrada.
- **Devolução**: se a peça retirada não foi usada, registra devolução ligada à retirada original (não pode devolver mais que o pendente).

### 3.4 Validade
- Alertas a 30, 15 e 7 dias do vencimento e lista de vencidos. Peças sem validade não entram nesses alertas.
- Retirada pelo critério **PEPS** (primeiro que vence, primeiro que sai): o sistema indica de qual lote retirar.

### 3.5 Posição no estoque
- Estrutura padronizada **Armário-Prateleira-Gaveta** (ex.: A-02-C), cadastrada previamente e escolhida em lista. Uma peça pode estar em mais de uma posição (cada uma com seu saldo). Busca mostra a posição em destaque.

### 3.6 Pesquisa
- Campo único: nome, código de barras, código interno, part number, fabricante, fornecedor, máquina ou posição. Filtros: condição, abaixo do ponto de pedido, validade próxima. Botão de leitura por câmera/leitor.

### 3.7 Ponto de pedido
- Saldo disponível (NOVA + USADA) menor ou igual ao ponto de pedido → peça entra na lista **Reposição necessária** (painel). Lista exportável com quantidade sugerida.

### 3.8 Histórico, relatórios e inventário
- Todo evento (cadastro, entrada, retirada, devolução, ajuste) é gravado com usuário, data/hora, quantidade e motivo. **Nada é apagado**: erro se corrige com ajuste (justificativa obrigatória).
- Relatórios: movimentações por período, consumo por máquina, mais usadas, abaixo do ponto de pedido, vencimentos (exportar PDF e planilha).
- Inventário: contagem física que compara com o saldo do sistema e gera ajuste com justificativa.

## 4. Requisitos não funcionais
- Login com senha em hash **BCrypt**. Perfis ADMIN/OPERADOR com acesso por rota.
- Botões grandes e telas simples (uso no chão de fábrica). Leitor USB: campo de código sempre focado.
- Backup automático diário do banco em outro local (pg_dump).
- Busca em menos de 1 segundo com milhares de peças (índices).
- Histórico imutável de movimentações.

## 5. Modelo de dados (já implementado em `schema.sql`, testado)

Regra central: **o saldo nunca é digitado**. É a soma das movimentações (livro-razão que só recebe INSERT).

Tabelas: `usuario`, `fabricante`, `fornecedor`, `maquina`, `posicao` (código gerado A-02-C), `peca`, `peca_fornecedor`, `peca_maquina`, `lote` (validade NULL = indeterminada), `movimentacao` (tipo ENTRADA/SAIDA/DEVOLUCAO/AJUSTE_POS/AJUSTE_NEG; condição NOVA/USADA/RUIM; `autorizado_por`; `saida_origem_id` para devolução).

Regras no próprio banco (triggers/constraints): bloqueia saldo negativo (com `pg_advisory_xact_lock` por peça); saída exige máquina e motivo; saída USADA exige `autorizado_por` ADMIN ativo; peça que controla validade exige validade na entrada; lote precisa pertencer à peça; devolução não excede o pendente; ajuste exige justificativa; UPDATE/DELETE/TRUNCATE em `movimentacao` são bloqueados.

Views: `v_saldo`, `v_saldo_peca` (saldo_nova, saldo_usada, saldo_ruim, saldo_disponivel), `v_reposicao`, `v_vencimentos` (faixas VENCIDO/ATE_7/ATE_15/ATE_30), `v_peps`, `v_localizacao`.

Arquivos nesta pasta: `schema.sql` (esquema) e `teste_regras.sql` (19 testes; rodar **só em banco de teste**, esperado: 19 OK, 0 falhas). Foram validados em PostgreSQL 16.

## 6. Telas principais
Painel inicial (alertas de reposição e vencimento, últimas movimentações, botões grandes Retirar/Dar entrada/Buscar) • Retirar peça (celular) • Dar entrada • Buscar peças • Cadastro de peça (PC) • Cadastros de apoio (fabricantes, fornecedores, máquinas, posições, usuários) • Histórico e relatórios • Inventário (celular).

## 7. Roadmap e modelo/raciocínio sugeridos (para controlar meu uso)

| Etapa | Tarefa | Modelo | Raciocínio |
|---|---|---|---|
| 1.1 | Script do banco e regra de saldo | Sonnet 5.5 | Alto | **(feita)** |
| 1.2 | Projeto Spring Boot, login e perfis | Sonnet 5.5 | Alto |
| 1.3 | Cadastros de apoio (fabricantes, fornecedores, máquinas, posições) | Sonnet 5.5 | Baixo |
| 1.4 | Cadastro de peças e entrada de estoque | Sonnet 5.5 | Médio |
| 1.5 | Retirada com saldo, bloqueio e autorização de peça Usada | Opus 5.5 | Alto |
| 1.6 | Pesquisa e telas responsivas, leitor USB | Sonnet 5.5 | Médio |
| 1.7 | Testes e revisão geral da Etapa 1 | Opus 5.5 | Alto |
| 2.1 | Leitura por câmera e HTTPS interno | Sonnet 5.5 | Médio |
| 2.2 | Ponto de pedido, validade, PEPS e alertas | Opus 5.5 | Alto |
| 2.3 | Histórico de movimentações e devolução | Sonnet 5.5 | Médio |
| 3.1 | Relatórios e exportação em PDF | Sonnet 5.5 | Médio |
| 3.2 | Inventário | Sonnet 5.5 | Médio |
| 3.3 | Etiquetas QR e foto das peças | Sonnet 5.5 | Baixo |
| 3.4 | Rotina de backup | Sonnet 5.5 | Baixo |

**Antes de cada etapa, me diga qual modelo e nível de raciocínio selecionar**, segundo esta tabela. Sugiro uma conversa nova por etapa para economizar uso.

## 8. Situação do ambiente (meu computador Windows)

- PostgreSQL 18 em `C:\Program Files\PostgreSQL\18`, serviço `postgresql-x64-18`. Estava **Desativado**; mudei para Automático e iniciei (confirme).
- **Esqueci a senha do usuário `postgres`.** Plano: liberar acesso local temporariamente (`pg_hba.conf` com `trust`), criar o usuário `estoque_app` com senha própria e o banco `estoque` (dono `estoque_app`), e **voltar o `pg_hba.conf` para `scram-sha-256`**. Não sei se concluí todos os passos: confira o estado atual (usuário, banco, `pg_hba.conf` de volta em `scram-sha-256`) e me guie no que faltar.
- Há JDKs em `~/.jdks`, e pastas `.m2` e `.gradle`. Verifique qual JDK/ferramenta de build está instalada antes de escolher.
- O pgAdmin 4 está instalado (roda em componente do Edge).

## 9. Decisões ainda em aberto
- Quem será ADMIN e quem será OPERADOR entre os 2 usuários?
- Endereço do servidor e quem cuida dele (TI da empresa): define o HTTPS interno.
- Existe padrão de nomes para armários e prateleiras no estoque atual?
- Quais formatos de código de barras as peças reais usam (EAN, Code 128, outro)? Testar com peças reais.

---

## 10. PRIMEIRA TAREFA (comece por aqui)

**Passo A. Preparar o banco** (me guie, não altere segurança por conta própria)
1. Verifique se o serviço do PostgreSQL 18 está rodando e em qual porta.
2. Confira o estado do usuário `estoque_app`, do banco `estoque` e do `pg_hba.conf` (seção 8). Complete o que faltar comigo.
3. Execute `schema.sql` no banco `estoque`.
4. Crie um banco separado `estoque_teste`, execute `schema.sql` nele e depois `teste_regras.sql`. Espero **19 OK, 0 falhas**.

**Passo B. Etapa 1.2: projeto Spring Boot, login e perfis** (modelo sugerido: Sonnet 5.5, raciocínio alto)
1. Crie o projeto Spring Boot com Web, Spring Security, acesso a dados (JdbcTemplate ou JPA: escolha o mais simples para meu nível e explique), driver PostgreSQL, Flyway (usar `schema.sql` como migração V1) e testes. Diga qual JDK e ferramenta de build (Maven ou Gradle) escolheu e por quê.
2. Login por usuário e senha com BCrypt, usando a tabela `usuario`.
3. Perfis ADMIN e OPERADOR com regras de acesso por rota (cadastros e usuários só ADMIN).
4. Forma segura de criar o primeiro usuário ADMIN, sem senha fixa no repositório.
5. Página inicial simples e responsiva mostrando usuário logado e perfil.
6. Testes automatizados para login, acesso por perfil e conexão com o banco.
7. `git init` local com `.gitignore` adequado (sem senhas, sem `target/` ou `build/`).

Ao terminar, resuma o que foi feito e o que falta para a Etapa 1.3.
