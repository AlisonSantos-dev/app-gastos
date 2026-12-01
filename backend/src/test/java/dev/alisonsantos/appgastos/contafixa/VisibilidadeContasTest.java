package dev.alisonsantos.appgastos.contafixa;

import dev.alisonsantos.appgastos.divisao.DivisaoSalva;
import dev.alisonsantos.appgastos.divisao.ModoDivisao;
import dev.alisonsantos.appgastos.pessoa.Pessoa;
import dev.alisonsantos.appgastos.pessoa.TipoPessoa;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Testes de quem vê cada conta fixa na área do membro, com as contas reais.
 */
@DisplayName("Área do membro: quem vê cada conta fixa")
class VisibilidadeContasTest {

    private final Pessoa alison = new Pessoa("Alison", TipoPessoa.PESSOA);
    private final Pessoa gabriella = new Pessoa("Gabriella", TipoPessoa.PESSOA);
    private final Pessoa marlene = new Pessoa("Marlene", TipoPessoa.PESSOA);
    private final Pessoa nelson = new Pessoa("Nelson", TipoPessoa.PESSOA);

    @Test
    @DisplayName("A Gabriella vê a Copel da \"Nossa casa\", que você paga, porque o grupo foi liberado para ela")
    void grupoLiberado() {
        ContaFixa copel = conta("Copel", "Nossa casa");
        copel.definirDestino(alison, null);

        assertThat(VisibilidadeContas.podeVer(copel, gabriella, Set.of("Nossa casa"))).isTrue();
    }

    @Test
    @DisplayName("Sem o grupo liberado, ela não vê a conta de outra pessoa")
    void grupoNaoLiberado() {
        ContaFixa sanepar = conta("Sanepar", "Casa dos pais");
        sanepar.definirDestino(marlene, null);

        assertThat(VisibilidadeContas.podeVer(sanepar, gabriella, Set.of("Nossa casa"))).isFalse();
    }

    @Test
    @DisplayName("Quem paga a conta sempre vê, mesmo sem o grupo liberado")
    void quemPaga() {
        ContaFixa sanepar = conta("Sanepar", "Casa dos pais");
        sanepar.definirDestino(marlene, null);

        assertThat(VisibilidadeContas.podeVer(sanepar, marlene, Set.of())).isTrue();
    }

    @Test
    @DisplayName("Quem tem parte na divisão vê (o Nelson vê o financiamento 50/50)")
    void quemTemParte() {
        DivisaoSalva pais = new DivisaoSalva("Pais 50/50", ModoDivisao.PERCENTUAL);
        pais.definirPartes(List.of(
                new DivisaoSalva.Integrante(marlene, new BigDecimal("50")),
                new DivisaoSalva.Integrante(nelson, new BigDecimal("50"))));
        ContaFixa financiamento = conta("Financiamento Caixa", "Casa dos pais");
        financiamento.definirDestino(null, pais);

        assertThat(VisibilidadeContas.podeVer(financiamento, nelson, Set.of())).isTrue();
        assertThat(VisibilidadeContas.podeVer(financiamento, gabriella, Set.of())).isFalse();
    }

    @Test
    @DisplayName("O nome do grupo não diferencia maiúsculas nem espaços nas pontas")
    void nomeDoGrupo() {
        ContaFixa copel = conta("Copel", "Nossa casa");
        copel.definirDestino(alison, null);

        assertThat(VisibilidadeContas.podeVer(copel, gabriella, Set.of(" NOSSA CASA "))).isTrue();
    }

    private ContaFixa conta(String nome, String grupo) {
        ContaFixa conta = new ContaFixa(nome, 10, YearMonth.of(2026, 1));
        conta.setGrupo(grupo);
        return conta;
    }
}
