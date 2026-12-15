package br.edu.ifpa.saudecerta.seguranca.infra;

import br.edu.ifpa.saudecerta.componentes.jwt.Perfil;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

interface UsuarioJpaRepository extends JpaRepository<UsuarioJpa, Long> {

    Optional<UsuarioJpa> findByLogin(String login);

    boolean existsByPerfil(Perfil perfil);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    List<UsuarioJpa> findByPerfilAndAtivoTrueOrderById(Perfil perfil);

    List<UsuarioJpa> findAllByOrderByLoginAsc();

    @Modifying
    @Query("update UsuarioJpa u set u.ativo = :ativo where u.id = :id")
    int atualizarAtivo(Long id, boolean ativo);
}
