package br.edu.ifpa.saudecerta.seguranca.application;

import br.edu.ifpa.saudecerta.componentes.jwt.Perfil;
import br.edu.ifpa.saudecerta.seguranca.domain.Usuario;
import br.edu.ifpa.saudecerta.seguranca.domain.UsuarioRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Sem nenhum administrador, ninguém conseguiria criar usuários (RF15). Na primeira subida, cria um
 * a partir de SAUDECERTA_ADMIN_SENHA. Não há senha padrão no código: sem a variável, nada é criado.
 */
@Component
class AdministradorInicial implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdministradorInicial.class);

    private final UsuarioRepository usuarios;
    private final PasswordEncoder senhas;
    private final String login;
    private final String senha;

    AdministradorInicial(UsuarioRepository usuarios, PasswordEncoder senhas,
                         @Value("${saudecerta.admin.login:admin}") String login,
                         @Value("${saudecerta.admin.senha:}") String senha) {
        this.usuarios = usuarios;
        this.senhas = senhas;
        this.login = login;
        this.senha = senha;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (usuarios.existeComPerfil(Perfil.ADMIN)) {
            return;
        }
        if (senha.isBlank()) {
            log.warn("Nenhum administrador cadastrado e SAUDECERTA_ADMIN_SENHA não definida: ninguém consegue criar usuários.");
            return;
        }
        usuarios.criar(Usuario.novo(login, senhas.encode(senha), Perfil.ADMIN, null));
        log.info("Administrador inicial \"{}\" criado.", login);
    }
}
