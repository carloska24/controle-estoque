# Controle de Estoque de Peças - Manutenção SMT

## Retorno às observações do técnico

Obrigado pelas observações. Abaixo está o que será feito em cada ponto. O pedido de manutenção ficou fora desta versão.

---

## 1. O que será feito

| # | Sua observação | O que vamos fazer |
|---|---|---|
| 1 | Opção para excluir e editar peças cadastradas | Criar a tela de **edição** de peças e o botão de **excluir** (veja a regra de exclusão na seção 2). |
| 2 | Não precisa do campo de descrição da peça | **Remover** o campo das telas de cadastro e de consulta. |
| 3 | Retirar o campo de gaveta das posições | A posição passa a ser só **Armário-Prateleira** (ex.: `A-02`). As posições já cadastradas serão ajustadas automaticamente, sem perder nenhum saldo. |
| 4 | Opção de excluir usuários | Criar o botão de **excluir** usuário (regra na seção 2). O sistema não deixa excluir o usuário que está logado, nem o último administrador. |
| 5 | Ao exportar, ter o código da peça e o part number | Incluir as colunas **Código da peça** e **Part number** na lista de Reposição exportada, para facilitar o pedido de compra. |
| 6 | Editar e excluir fabricantes e fornecedores | Criar **edição** e **exclusão** nas duas telas. |
| 7 | Melhorar layout | **Feito.** No PC, menu lateral organizado (Operação e Cadastros). No celular, barra fixa embaixo com Início, Retirar, Entrada, Buscar e Mais. Os botões repetidos do topo saíram. O ícone do usuário abre **Meu perfil**, onde cada pessoa vê e altera o próprio nome, login e senha. |
| 8 | Mudar o nome do sistema | **Feito.** O nome passou a ser **"Controle de estoque de peças - Manutenção SMT"** na barra superior, no título do navegador e na tela de login. |
| 9 | Editar e excluir máquinas cadastradas | Criar **edição** e **exclusão** na tela de máquinas. |

---

## 2. Como funcionará a exclusão

O sistema guarda o **histórico completo** de entradas, retiradas e devoluções, e esse histórico **nunca é apagado**. Ele registra quem retirou cada peça, de qual máquina e quando. Por isso a exclusão funciona assim:

- **Item nunca usado** (cadastrado por engano, sem nenhuma movimentação): é **excluído de verdade**.
- **Item que já tem histórico**: é **desativado**. Ele some das listas e das opções de escolha, mas continua aparecendo nos registros antigos.

Antes de confirmar, a tela avisará qual dos dois casos vale para aquele item. Isso vale para peças, usuários, máquinas, fabricantes e fornecedores.

---

## 3. Ordem de entrega

1. **Ajustes rápidos:** novo nome do sistema, remoção da descrição e colunas de código e part number na exportação.
2. **Posição sem gaveta.**
3. **Editar e excluir** em peças, usuários, máquinas, fabricantes e fornecedores.

Ao final, será gerada uma versão nova do sistema para atualizar o computador da manutenção (pelo `7_ATUALIZAR.bat`, que faz backup antes e volta sozinho para a versão anterior se algo der errado).

---

*Responsável pelo sistema: Wesley Pontes. Desenvolvimento: Carlos Alexandre, Cientista de Dados (CADSERVICE, Campinas).*
