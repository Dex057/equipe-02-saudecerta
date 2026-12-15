package br.edu.ifpa.saudecerta.seguranca.auditoria.infra;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

/**
 * Executor da auditoria de leitura (ADR-002): fila sem limite, para nunca descartar um evento, e drenagem no
 * desligamento (graceful shutdown). Não usa caller-runs: a gravação rodaria na thread de quem lê, dentro da
 * transação somente leitura do histórico, e o PostgreSQL recusaria o INSERT.
 */
@Configuration
@EnableAsync
class AuditoriaAsyncConfig {

    @Bean("auditoriaExecutor")
    ThreadPoolTaskExecutor auditoriaExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        // ponytail: fila em memória sem limite, suficiente para a escala da clínica; outbox (ADR-002, D) se crescer.
        executor.setCorePoolSize(2);
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(30);
        executor.setThreadNamePrefix("auditoria-");
        return executor;
    }
}
