-- Teste das regras do banco. Cada bloco imprime OK ou FALHA.
-- Executar depois do schema.sql, em um banco de TESTE.
\set ON_ERROR_STOP off
SET client_min_messages = warning;

-- Dados base -----------------------------------------------------------
INSERT INTO usuario (nome, login, senha_hash, perfil) VALUES
  ('Admin Teste','admin','x','ADMIN'), ('Operador Teste','oper','x','OPERADOR');
INSERT INTO fabricante (nome) VALUES ('Fuji');
INSERT INTO maquina (nome) VALUES ('NXT-1');
INSERT INTO posicao (armario, prateleira, gaveta) VALUES ('A','02','C'), ('A','02','D');
INSERT INTO peca (codigo_interno, nome, fabricante_id, controla_validade, ponto_pedido, criado_por)
  VALUES ('P-0001','Bico 1.0mm',1,FALSE,5,1),   -- sem validade
         ('P-0002','Graxa SMT',1,TRUE,2,1);     -- com validade
INSERT INTO lote (peca_id) VALUES (1);                                   -- lote 1: sem validade
INSERT INTO lote (peca_id, numero_lote, validade) VALUES (2,'L1', CURRENT_DATE + 10),
                                                         (2,'L2', CURRENT_DATE + 200);

CREATE TEMP TABLE resultado (teste TEXT, ok BOOLEAN);

-- Funcao auxiliar: tenta executar e diz se deu erro
CREATE FUNCTION tenta(p_sql TEXT) RETURNS TEXT LANGUAGE plpgsql AS $$
BEGIN EXECUTE p_sql; RETURN 'SEM_ERRO';
EXCEPTION WHEN OTHERS THEN RETURN SQLERRM; END $$;

-- T1: entrada e saldo
INSERT INTO movimentacao (peca_id,lote_id,posicao_id,tipo,condicao,quantidade,usuario_id)
  VALUES (1,1,1,'ENTRADA','NOVA',10,2);
INSERT INTO resultado SELECT 'T1 entrada soma saldo = 10',
  (SELECT saldo_nova FROM v_saldo_peca WHERE peca_id=1) = 10;

-- T2: saida normal subtrai automaticamente
INSERT INTO movimentacao (peca_id,lote_id,posicao_id,tipo,condicao,quantidade,maquina_id,motivo,usuario_id)
  VALUES (1,1,1,'SAIDA','NOVA',4,1,'CORRETIVA',2);
INSERT INTO resultado SELECT 'T2 saida subtrai: saldo = 6',
  (SELECT saldo_nova FROM v_saldo_peca WHERE peca_id=1) = 6;

-- T3: saida maior que saldo e bloqueada
INSERT INTO resultado SELECT 'T3 bloqueia saida maior que saldo',
  tenta($$INSERT INTO movimentacao (peca_id,lote_id,posicao_id,tipo,condicao,quantidade,maquina_id,motivo,usuario_id)
          VALUES (1,1,1,'SAIDA','NOVA',7,1,'CORRETIVA',2)$$) LIKE 'Saldo insuficiente%';

-- T4: saida sem maquina/motivo e bloqueada
INSERT INTO resultado SELECT 'T4 saida exige maquina e motivo',
  tenta($$INSERT INTO movimentacao (peca_id,lote_id,posicao_id,tipo,condicao,quantidade,usuario_id)
          VALUES (1,1,1,'SAIDA','NOVA',1,2)$$) LIKE '%ck_saida_dados%';

-- T5: peca USADA - entrada e saida sem autorizacao bloqueada
INSERT INTO movimentacao (peca_id,lote_id,posicao_id,tipo,condicao,quantidade,maquina_id,usuario_id)
  VALUES (1,1,1,'ENTRADA','USADA',3,1,2);
INSERT INTO resultado SELECT 'T5 saida USADA sem autorizacao bloqueada',
  tenta($$INSERT INTO movimentacao (peca_id,lote_id,posicao_id,tipo,condicao,quantidade,maquina_id,motivo,usuario_id)
          VALUES (1,1,1,'SAIDA','USADA',1,1,'CORRETIVA',2)$$) LIKE '%ck_saida_usada_autorizada%';

-- T6: autorizacao por OPERADOR e invalida
INSERT INTO resultado SELECT 'T6 autorizacao por operador e recusada',
  tenta($$INSERT INTO movimentacao (peca_id,lote_id,posicao_id,tipo,condicao,quantidade,maquina_id,motivo,usuario_id,autorizado_por)
          VALUES (1,1,1,'SAIDA','USADA',1,1,'CORRETIVA',2,2)$$) LIKE 'Autorizacao exige%';

-- T7: autorizacao por ADMIN funciona
INSERT INTO resultado SELECT 'T7 autorizacao por admin funciona',
  tenta($$INSERT INTO movimentacao (peca_id,lote_id,posicao_id,tipo,condicao,quantidade,maquina_id,motivo,usuario_id,autorizado_por)
          VALUES (1,1,1,'SAIDA','USADA',1,1,'CORRETIVA',2,1)$$) = 'SEM_ERRO';

-- T8: UPDATE e DELETE bloqueados (historico imutavel)
INSERT INTO resultado SELECT 'T8 update bloqueado',
  tenta('UPDATE movimentacao SET quantidade = 99 WHERE id = 1') LIKE 'Movimentacoes nao podem%';
INSERT INTO resultado SELECT 'T8b delete bloqueado',
  tenta('DELETE FROM movimentacao WHERE id = 1') LIKE 'Movimentacoes nao podem%';

-- T9: peca com validade exige validade no lote
INSERT INTO lote (peca_id) VALUES (2);   -- lote 4 sem validade para peca que controla validade
INSERT INTO resultado SELECT 'T9 entrada sem validade em peca controlada bloqueada',
  tenta($$INSERT INTO movimentacao (peca_id,lote_id,posicao_id,tipo,condicao,quantidade,usuario_id)
          VALUES (2,4,1,'ENTRADA','NOVA',1,2)$$) LIKE 'A peca 2 controla validade%';

-- T10: lote de outra peca e recusado
INSERT INTO resultado SELECT 'T10 lote de outra peca recusado',
  tenta($$INSERT INTO movimentacao (peca_id,lote_id,posicao_id,tipo,condicao,quantidade,usuario_id)
          VALUES (1,2,1,'ENTRADA','NOVA',1,2)$$) LIKE 'Lote % nao pertence%';

-- T11: ponto de pedido gera alerta. Saldo disponivel peca 1 = 6 + 2 = 8 -> sem alerta
INSERT INTO resultado SELECT 'T11a sem alerta com saldo 8 (ponto 5)',
  NOT EXISTS (SELECT 1 FROM v_reposicao WHERE peca_id=1);
INSERT INTO movimentacao (peca_id,lote_id,posicao_id,tipo,condicao,quantidade,maquina_id,motivo,usuario_id)
  VALUES (1,1,1,'SAIDA','NOVA',4,1,'PREVENTIVA',2);                  -- NOVA 6->2, total 4
INSERT INTO resultado SELECT 'T11b alerta quando saldo (4) <= ponto (5)',
  EXISTS (SELECT 1 FROM v_reposicao WHERE peca_id=1);

-- T12: devolucao
INSERT INTO movimentacao (peca_id,lote_id,posicao_id,tipo,condicao,quantidade,usuario_id,saida_origem_id)
  VALUES (1,1,1,'DEVOLUCAO','NOVA',1,2,
          (SELECT max(id) FROM movimentacao WHERE tipo='SAIDA' AND condicao='NOVA'));
INSERT INTO resultado SELECT 'T12a devolucao soma ao saldo (NOVA = 3)',
  (SELECT saldo_nova FROM v_saldo_peca WHERE peca_id=1) = 3;
INSERT INTO resultado SELECT 'T12b devolucao maior que o pendente bloqueada',
  tenta($$INSERT INTO movimentacao (peca_id,lote_id,posicao_id,tipo,condicao,quantidade,usuario_id,saida_origem_id)
          VALUES (1,1,1,'DEVOLUCAO','NOVA',5,2,(SELECT max(id) FROM movimentacao WHERE tipo='SAIDA' AND condicao='NOVA'))$$)
  LIKE 'Devolucao maior%';

-- T13: ajuste exige justificativa
INSERT INTO resultado SELECT 'T13 ajuste sem justificativa bloqueado',
  tenta($$INSERT INTO movimentacao (peca_id,lote_id,posicao_id,tipo,condicao,quantidade,usuario_id)
          VALUES (1,1,1,'AJUSTE_NEG','NOVA',1,1)$$) LIKE '%ck_ajuste_justificado%';

-- T14: validade e PEPS
INSERT INTO movimentacao (peca_id,lote_id,posicao_id,tipo,condicao,quantidade,usuario_id) VALUES
  (2,3,2,'ENTRADA','NOVA',5,2),   -- lote L2 vence em 200 dias
  (2,2,1,'ENTRADA','NOVA',3,2);   -- lote L1 vence em 10 dias
INSERT INTO resultado SELECT 'T14a PEPS: 1o da fila e o lote que vence antes (L1)',
  (SELECT lote_id FROM v_peps WHERE peca_id=2 AND ordem=1) = 2;
INSERT INTO resultado SELECT 'T14b alerta de vencimento: L1 na faixa ATE_15_DIAS',
  (SELECT faixa FROM v_vencimentos WHERE lote_id=2) = 'ATE_15_DIAS';

-- T15: peca RUIM nao conta como disponivel
INSERT INTO movimentacao (peca_id,lote_id,posicao_id,tipo,condicao,quantidade,usuario_id)
  VALUES (1,1,1,'ENTRADA','RUIM',9,2);
INSERT INTO resultado SELECT 'T15 RUIM fora do saldo disponivel (3 NOVA + 2 USADA = 5)',
  (SELECT saldo_disponivel FROM v_saldo_peca WHERE peca_id=1) = 5
  AND (SELECT saldo_ruim FROM v_saldo_peca WHERE peca_id=1) = 9;

SELECT CASE WHEN ok THEN 'OK    ' ELSE 'FALHA ' END || teste AS resultado FROM resultado;
SELECT count(*) FILTER (WHERE ok) AS passou, count(*) FILTER (WHERE NOT ok) AS falhou FROM resultado;
