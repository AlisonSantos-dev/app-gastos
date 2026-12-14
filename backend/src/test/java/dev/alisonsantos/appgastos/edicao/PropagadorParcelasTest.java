package dev.alisonsantos.appgastos.edicao;

import dev.alisonsantos.appgastos.conta.Conta;
import dev.alisonsantos.appgastos.conta.TipoConta;
import dev.alisonsantos.appgastos.pessoa.Pessoa;
import dev.alisonsantos.appgastos.pessoa.TipoPessoa;
import dev.alisonsantos.appgastos.transacao.OrigemClassificacao;
import dev.alisonsantos.appgastos.transacao.OrigemDescricao;
import dev.alisonsantos.appgastos.transacao.OrigemPessoa;
import dev.alisonsantos.appgastos.transacao.StatusTransacao;
import dev.alisonsantos.appgastos.transacao.TipoLancamento;
import dev.alisonsantos.appgastos.transacao.TipoMovimento;
import dev.alisonsantos.appgastos.transacao.Transacao;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Testes da cópia das edições entre parcelas da mesma compra.
 */
@DisplayName("Edições entre parcelas")
class PropagadorParcelasTest {

    private final Conta conta = new Conta("Santander", "Cartão Santander", TipoConta.CARTAO_CREDITO);
    private final Pessoa marlene = new Pessoa("Marlene", TipoPessoa.PESSOA);

    @Test
    @DisplayName("A parcela nova herda tudo o que foi editado à mão na irmã")
    void herdaEdicoesManuais() {
        Transacao parcela1 = parcela(1);
        parcela1.definirDescricao("Sofá da sala", OrigemDescricao.MANUAL);
        parcela1.setCategoria("Casa");
        parcela1.setCategoriaManual(true);
        parcela1.definirPessoa(marlene, OrigemPessoa.MANUAL);
        parcela1.setObservacao("Dividido com a Marlene");

        Transacao parcela2 = parcela(2);
        PropagadorParcelas.copiarEdicoes(parcela1, parcela2);

        assertThat(parcela2.getDescricao()).isEqualTo("Sofá da sala");
        assertThat(parcela2.getOrigemDescricao()).isEqualTo(OrigemDescricao.MANUAL);
        assertThat(parcela2.getCategoria()).isEqualTo("Casa");
        assertThat(parcela2.isCategoriaManual()).isTrue();
        assertThat(parcela2.getPessoa()).isSameAs(marlene);
        assertThat(parcela2.getOrigemPessoa()).isEqualTo(OrigemPessoa.MANUAL);
        assertThat(parcela2.getObservacao()).isEqualTo("Dividido com a Marlene");
    }

    @Test
    @DisplayName("O que não foi editado à mão não é copiado (continua com as regras)")
    void naoCopiaOqueEhAutomatico() {
        Transacao parcela1 = parcela(1);
        parcela1.definirDescricao("Nome dado por regra", OrigemDescricao.REGRA);
        parcela1.definirPessoa(marlene, OrigemPessoa.CARTAO);

        Transacao parcela2 = parcela(2);
        PropagadorParcelas.copiarEdicoes(parcela1, parcela2);

        assertThat(parcela2.getDescricao()).isNull();
        assertThat(parcela2.getOrigemDescricao()).isEqualTo(OrigemDescricao.BANCO);
        assertThat(parcela2.getPessoa()).isNull();
    }

    @Test
    @DisplayName("A classificação manual também passa para a parcela nova")
    void copiaClassificacaoManual() {
        Transacao parcela1 = parcela(1);
        parcela1.definirClassificacao(TipoLancamento.OUTRO, false, OrigemClassificacao.MANUAL);

        Transacao parcela2 = parcela(2);
        PropagadorParcelas.copiarEdicoes(parcela1, parcela2);

        assertThat(parcela2.getTipoLancamento()).isEqualTo(TipoLancamento.OUTRO);
        assertThat(parcela2.isContaNosGastos()).isFalse();
        assertThat(parcela2.isClassificacaoManual()).isTrue();
    }

    /**
     * O Nubank coloca o número da parcela na descrição, e o Santander não.
     * As duas formas precisam ser reconhecidas como a mesma compra.
     */
    @ParameterizedTest(name = "\"{0}\" e \"{1}\" são da mesma compra")
    @CsvSource(value = {
            "Dl *Hostingercombr 1/12 | Dl *Hostingercombr 12/12",
            "Dl *Hostingercombr 2/12 | DL *HOSTINGERCOMBR 11/12",
            "Deisieliglauciada 1/2   | Deisieliglauciada 2/2",
            "ADONAI IND E COM DE ES  | ADONAI IND E COM DE ES",
            "LOJA 3 / 10             | Loja 4/10"
    }, delimiter = '|')
    void mesmaCompra(String uma, String outra) {
        assertThat(PropagadorParcelas.descricaoBase(uma)).isEqualTo(PropagadorParcelas.descricaoBase(outra));
    }

    @Test
    @DisplayName("Compras diferentes continuam diferentes")
    void comprasDiferentes() {
        assertThat(PropagadorParcelas.descricaoBase("Dl *Hostingercombr 1/12"))
                .isNotEqualTo(PropagadorParcelas.descricaoBase("Dl *Uberrides"));
        assertThat(PropagadorParcelas.descricaoBase("LOJA 2025"))
                .isEqualTo("LOJA 2025");
    }

    // ------------------------------------------------------------------
    // Santander: sem a data da compra
    // ------------------------------------------------------------------

    @Test
    @DisplayName("Santander: parcelas lançadas mês a mês, com o mesmo valor, são da mesma compra")
    void santanderMesAMes() {
        Transacao parcela3 = santander(3, "2026-12-09T12:00:00Z", "282.49");
        Transacao parcela5 = santander(5, "2027-02-09T12:00:00Z", "282.49");

        assertThat(PropagadorParcelas.mesmaCompraSemData(parcela3, parcela5)).isTrue();
    }

    @Test
    @DisplayName("Santander: a 1ª parcela com centavos de diferença ainda é a mesma compra")
    void santanderArredondamento() {
        Transacao parcela1 = santander(1, "2026-10-09T12:00:00Z", "282.53");
        Transacao parcela2 = santander(2, "2026-11-09T12:00:00Z", "282.49");

        assertThat(PropagadorParcelas.mesmaCompraSemData(parcela1, parcela2)).isTrue();
    }

    @Test
    @DisplayName("Santander: banco que repete a data da compra em todas as parcelas")
    void santanderMesmaData() {
        Transacao parcela1 = santander(1, "2026-10-25T16:12:07Z", "99.90");
        Transacao parcela4 = santander(4, "2026-10-25T16:12:07Z", "99.90");

        assertThat(PropagadorParcelas.mesmaCompraSemData(parcela1, parcela4)).isTrue();
    }

    @Test
    @DisplayName("Santander: mesma loja e mesmo valor, mas compras de meses diferentes, continuam separadas")
    void santanderComprasDiferentes() {
        // A 2/10 de dezembro começou em novembro; a 2/10 de março começou em fevereiro
        Transacao umaCompra = santander(2, "2026-12-09T12:00:00Z", "150.00");
        Transacao outraCompra = santander(2, "2027-03-09T12:00:00Z", "150.00");

        assertThat(PropagadorParcelas.mesmaCompraSemData(umaCompra, outraCompra)).isFalse();
    }

    @Test
    @DisplayName("Santander: valor diferente é outra compra")
    void santanderValorDiferente() {
        Transacao uma = santander(2, "2026-12-09T12:00:00Z", "150.00");
        Transacao outra = santander(3, "2027-01-09T12:00:00Z", "180.00");

        assertThat(PropagadorParcelas.mesmaCompraSemData(uma, outra)).isFalse();
    }

    private Transacao santander(int numero, String data, String valor) {
        Transacao t = new Transacao("pluggy-santander-" + numero + "-" + data, conta, Instant.parse(data),
                new BigDecimal(valor), "ADONAI IND E COM DE ES", TipoMovimento.DEBITO, StatusTransacao.CONFIRMADA);
        t.setParcela((short) numero, (short) 10);
        return t;
    }

    private Transacao parcela(int numero) {
        Transacao t = new Transacao("pluggy-adonai-" + numero, conta,
                Instant.parse("2026-10-25T16:12:07Z").plusSeconds(numero * 2_592_000L),
                new BigDecimal("282.49"), "ADONAI IND E COM DE ES",
                TipoMovimento.DEBITO, StatusTransacao.CONFIRMADA);
        t.setDataCompra(Instant.parse("2026-10-25T16:12:07Z"));
        t.setParcela((short) numero, (short) 12);
        return t;
    }
}
