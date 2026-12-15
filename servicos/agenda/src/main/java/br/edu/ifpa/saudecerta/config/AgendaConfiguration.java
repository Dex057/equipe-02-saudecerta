package br.edu.ifpa.saudecerta.config;

import br.edu.ifpa.saudecerta.agenda.application.CadastroPort;
import br.edu.ifpa.saudecerta.agenda.infra.CadastroRestClient;
import java.time.Clock;
import java.time.Duration;
import java.time.ZoneId;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

@Configuration
public class AgendaConfiguration {

    @Bean
    Clock clock() {
        return Clock.system(ZoneId.of("America/Belem"));
    }

    @Bean
    RestClient cadastroRestClient(RestClient.Builder builder,
                                  @Value("${saudecerta.cadastro.url}") String cadastroUrl) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofSeconds(2));
        requestFactory.setReadTimeout(Duration.ofSeconds(2));
        return builder.baseUrl(cadastroUrl).requestFactory(requestFactory).build();
    }

    @Bean
    CadastroPort cadastroPort(RestClient cadastroRestClient) {
        return new CadastroRestClient(cadastroRestClient);
    }
}
