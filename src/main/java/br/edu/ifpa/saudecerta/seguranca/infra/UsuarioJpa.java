package br.edu.ifpa.saudecerta.seguranca.infra;

import br.edu.ifpa.saudecerta.componentes.jwt.Perfil;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "seg_usuario")
class UsuarioJpa {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;

    @Column(nullable = false, unique = true, updatable = false)
    String login;

    @Column(name = "senha_hash", nullable = false, updatable = false)
    String senhaHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false)
    Perfil perfil;

    @Column(name = "vinculo_id", updatable = false)
    Long vinculoId;

    @Column(nullable = false)
    boolean ativo;
}
