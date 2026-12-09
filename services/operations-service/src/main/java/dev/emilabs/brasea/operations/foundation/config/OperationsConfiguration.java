package dev.emilabs.brasea.operations.foundation.config;

import dev.emilabs.brasea.operations.foundation.adapter.identity.IdentityAuthorizationClient;
import dev.emilabs.brasea.operations.foundation.adapter.identity.ServiceAccessToken;
import dev.emilabs.brasea.operations.foundation.application.BusinessAuthorizationPort;
import java.time.Clock;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import java.net.http.HttpClient;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

@Configuration
@EnableConfigurationProperties(OperationsProperties.class)
class OperationsConfiguration {

  /** Relógio único dos módulos de negócio (antes declarado pelo catálogo). */
  @Bean
  @ConditionalOnMissingBean
  Clock operationsClock() {
    return Clock.systemUTC();
  }

  @Bean
  @Profile("!test")
  BusinessAuthorizationPort identityAuthorization(OperationsProperties properties) {
    HttpClient httpClient = HttpClient.newBuilder().connectTimeout(properties.identityTimeout()).build();
    JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(httpClient);
    factory.setReadTimeout(properties.identityTimeout());
    RestClient http = RestClient.builder().requestFactory(factory).build();
    return new IdentityAuthorizationClient(http, new ServiceAccessToken(http, properties), properties.identityBaseUrl());
  }
}
