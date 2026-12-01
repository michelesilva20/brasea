package dev.emilabs.brasea.operations.catalog.adapter;

import java.time.Clock;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
class CatalogConfiguration {

  @Bean
  @ConditionalOnMissingBean
  Clock catalogClock() {
    return Clock.systemUTC();
  }
}
