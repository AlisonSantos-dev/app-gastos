package dev.alisonsantos.appgastos.contafixa;

import dev.alisonsantos.appgastos.pessoa.Pessoa;

import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Quem pode ver uma conta fixa (na área do membro).
 *
 * Uma pessoa vê uma conta quando:
 *   1. o GRUPO da conta foi liberado para ela (ex.: a Gabriella vê a "Nossa casa"); ou
 *   2. ela PAGA a conta (é a pessoa da conta); ou
 *   3. ela tem PARTE na conta (está na divisão salva dela).
 *
 * Só regras, sem banco: fácil de testar.
 */
public final class VisibilidadeContas {

    private VisibilidadeContas() {
    }

    public static boolean podeVer(ContaFixa conta, Pessoa pessoa, Set<String> gruposVisiveis) {
        Set<String> grupos = gruposVisiveis.stream().map(VisibilidadeContas::normalizar).collect(Collectors.toSet());

        if (conta.getGrupo() != null && grupos.contains(normalizar(conta.getGrupo()))) {
            return true;
        }
        if (conta.getPessoa() != null && mesmaPessoa(conta.getPessoa(), pessoa)) {
            return true;
        }
        return conta.getDivisaoSalva() != null && conta.getDivisaoSalva().getPartes().stream()
                .anyMatch(parte -> mesmaPessoa(parte.getPessoa(), pessoa));
    }

    /** "Nossa Casa", "nossa casa " e "NOSSA CASA" são o mesmo grupo. */
    static String normalizar(String grupo) {
        return grupo.trim().toLowerCase(Locale.ROOT);
    }

    /** Pelo id (no app) ou pela própria instância (nos testes, sem id). */
    private static boolean mesmaPessoa(Pessoa a, Pessoa b) {
        return a == b || (a.getId() != null && a.getId().equals(b.getId()));
    }
}
