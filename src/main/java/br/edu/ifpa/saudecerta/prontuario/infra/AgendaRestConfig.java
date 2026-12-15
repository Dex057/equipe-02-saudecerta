package br.edu.ifpa.saudecerta.prontuario.infra;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;
import org.springframework.http.client.SimpleClientHttpRequestFactory;

/** URL configurável e limites de conexão/leitura para cada chamada HTTP à Agenda. */
@Configuration
public class AgendaRestConfig {

    @Bean("agendaRestClient")
    public RestClient agendaRestClient(RestClient.Builder builder,
            @Value("${saudecerta.agenda.url:http://localhost:8081}") String url) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(2_000);
        requestFactory.setReadTimeout(2_000);
        return builder.baseUrl(url).requestFactory(requestFactory).build();
    }
}
