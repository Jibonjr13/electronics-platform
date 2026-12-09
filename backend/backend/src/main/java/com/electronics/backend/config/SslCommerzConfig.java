package com.electronics.backend.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

@Configuration
@EnableConfigurationProperties(SslCommerzProperties.class)
public class SslCommerzConfig {

    @Bean
    public RestClient.Builder sslCommerzRestClientBuilder() {
        return RestClient.builder();
    }
}