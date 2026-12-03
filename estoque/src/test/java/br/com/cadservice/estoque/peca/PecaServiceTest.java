package br.com.cadservice.estoque.peca;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.cadservice.estoque.fabricante.Fabricante;
import br.com.cadservice.estoque.fabricante.FabricanteRepository;
import br.com.cadservice.estoque.fornecedor.Fornecedor;
import br.com.cadservice.estoque.fornecedor.FornecedorRepository;
import br.com.cadservice.estoque.maquina.Maquina;
import br.com.cadservice.estoque.maquina.MaquinaRepository;
import br.com.cadservice.estoque.usuario.Perfil;
import br.com.cadservice.estoque.usuario.Usuario;
import br.com.cadservice.estoque.usuario.UsuarioRepository;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Testa a regra mais importante do cadastro de peca: o codigo_interno
 * (formato "P-NNNNN") so existe depois que o banco gera o id, e os
 * fornecedores/maquinas escolhidos tem que ficar ligados a peca nas
 * tabelas de associacao (peca_fornecedor, peca_maquina).
 */
@SpringBootTest
class PecaServiceTest {

    private static final String NOME_TESTE = "Peca Teste JUnit";

    @Autowired
    private PecaService pecaService;

    @Autowired
    private PecaRepository pecaRepository;

    @Autowired
    private FabricanteRepository fabricanteRepository;

    @Autowired
    private FornecedorRepository fornecedorRepository;

    @Autowired
    private MaquinaRepository maquinaRepository;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @AfterEach
    void limpar() {
        pecaRepository.findAll().stream()
                .filter(p -> NOME_TESTE.equals(p.getNome()))
                .forEach(p -> {
                    jdbcTemplate.update("DELETE FROM peca_fornecedor WHERE peca_id = ?", p.getId());
                    jdbcTemplate.update("DELETE FROM peca_maquina WHERE peca_id = ?", p.getId());
                    pecaRepository.delete(p);
                });
        fabricanteRepository.findAll().stream()
                .filter(f -> NOME_TESTE.equals(f.getNome()))
                .forEach(fabricanteRepository::delete);
        fornecedorRepository.findAll().stream()
                .filter(f -> NOME_TESTE.equals(f.getNome()))
                .forEach(fornecedorRepository::delete);
        maquinaRepository.findAll().stream()
                .filter(m -> NOME_TESTE.equals(m.getNome()))
                .forEach(maquinaRepository::delete);
        usuarioRepository.findByLogin("peca_teste_junit").ifPresent(usuarioRepository::delete);
    }

    @Test
    void varias_pecas_sem_codigo_de_barras_podem_ser_cadastradas_mesmo_com_texto_vazio() {
        // O formulario manda "" (e nao null) quando o campo fica em branco.
        // codigo_barras e UNIQUE: antes da correcao, so a PRIMEIRA peca passava.
        Long usuarioId = usuarioRepository.findByLogin("peca_vazio_junit")
                .orElseGet(() -> usuarioRepository.save(new Usuario("Peca Vazio JUnit", "peca_vazio_junit", "x",
                        Perfil.ADMIN)))
                .getId();

        Peca a = pecaService.cadastrar("Peca Vazia A " + System.nanoTime(), "", "  ", "", null, null, false, null,
                null, null, null, usuarioId);
        Peca b = pecaService.cadastrar("Peca Vazia B " + System.nanoTime(), "", "", "", null, null, false, null,
                null, null, null, usuarioId);

        assertThat(a.getCodigoBarras()).isNull();
        assertThat(a.getPartNumber()).isNull();
        assertThat(a.getDescricao()).isNull();
        assertThat(b.getCodigoBarras()).isNull();
    }

    @Test
    void cadastrarGeraCodigoInternoEAssociaFornecedoresEMaquinas() {
        Fabricante fabricante = fabricanteRepository.save(new Fabricante(NOME_TESTE));
        Fornecedor fornecedor = fornecedorRepository.save(new Fornecedor(NOME_TESTE, null));
        Maquina maquina = maquinaRepository.save(new Maquina(NOME_TESTE, null, null));
        Usuario usuario = usuarioRepository.save(new Usuario("Peca Teste JUnit", "peca_teste_junit",
                "x", Perfil.ADMIN));

        Peca criada = pecaService.cadastrar(NOME_TESTE, null, null, null, null, fabricante.getId(),
                false, null, null, List.of(fornecedor.getId()), List.of(maquina.getId()), usuario.getId());

        assertThat(criada.getId()).isNotNull();
        assertThat(criada.getCodigoInterno()).isEqualTo("P-" + String.format("%05d", criada.getId()));
        assertThat(criada.getUnidade()).isEqualTo("UN");

        Integer fornecedoresLigados = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM peca_fornecedor WHERE peca_id = ? AND fornecedor_id = ?",
                Integer.class, criada.getId(), fornecedor.getId());
        Integer maquinasLigadas = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM peca_maquina WHERE peca_id = ? AND maquina_id = ?",
                Integer.class, criada.getId(), maquina.getId());
        assertThat(fornecedoresLigados).isEqualTo(1);
        assertThat(maquinasLigadas).isEqualTo(1);
    }
}
