package dev.alisonsantos.appgastos.acesso;

import dev.alisonsantos.appgastos.usuario.Usuario;
import dev.alisonsantos.appgastos.usuario.UsuarioRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/**
 * Diz o que cada usuário pode fazer, lendo do BANCO (e não do token).
 *
 * POR QUE NÃO NO JWT: se a lista de permissões fosse gravada no token, uma troca de
 * perfil só valeria no próximo login, e um usuário desativado continuaria entrando
 * até o token vencer. Lendo do banco a cada requisição, a mudança vale na hora.
 *
 * O CUSTO: uma consulta por requisição. Para não pesar, o resultado fica num cache
 * em memória por 30 segundos. Toda gravação de perfil ou usuário limpa o cache
 * assim que a transação confirma, então na prática a mudança vale imediatamente
 * (o app roda num servidor só; o prazo de 30s é só uma rede de segurança).
 *
 * É como um @Cacheable do Spring, escrito à mão: dá para ver a regra inteira aqui.
 */
@Component
public class ProvedorPermissoes {

    static final Duration VALIDADE = Duration.ofSeconds(30);

    private record Entrada(Instant expiraEm, Optional<Set<Permissao>> permissoes) {
    }

    private final UsuarioRepository usuarioRepository;
    private final ConcurrentMap<Long, Entrada> cache = new ConcurrentHashMap<>();

    public ProvedorPermissoes(UsuarioRepository usuarioRepository) {
        this.usuarioRepository = usuarioRepository;
    }

    /**
     * As permissões do usuário, ou vazio se ele não existe ou está desativado
     * (aí o token deixa de valer, mesmo que ainda não tenha vencido).
     */
    public Optional<Set<Permissao>> permissoesDe(Long usuarioId) {
        Entrada guardada = cache.get(usuarioId);
        if (guardada != null && guardada.expiraEm().isAfter(Instant.now())) {
            return guardada.permissoes();
        }
        Optional<Set<Permissao>> lidas = usuarioRepository.findWithPessoaById(usuarioId)
                .filter(Usuario::isAtivo)
                .map(usuario -> Set.copyOf(usuario.getPerfil().getPermissoes()));
        cache.put(usuarioId, new Entrada(Instant.now().plus(VALIDADE), lidas));
        return lidas;
    }

    /** Esquece o usuário (o cache dele é lido do banco de novo na próxima requisição). */
    public void invalidarAposCommit(Long usuarioId) {
        depoisDoCommit(() -> cache.remove(usuarioId));
    }

    /** Esquece todo mundo (usado quando um perfil muda: não dá para saber quem usa sem consultar). */
    public void invalidarTodosAposCommit() {
        depoisDoCommit(cache::clear);
    }

    /**
     * Limpa só DEPOIS de a transação confirmar. Limpar antes deixaria outra
     * requisição reencher o cache com o valor antigo (que ainda é o do banco).
     */
    private void depoisDoCommit(Runnable limpeza) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    limpeza.run();
                }
            });
        } else {
            limpeza.run();
        }
    }
}
