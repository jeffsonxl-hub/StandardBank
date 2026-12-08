package com.example.banking.transfer.risk;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

import org.springframework.security.oauth2.client.OAuth2AuthorizeRequest;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientManager;
import org.springframework.security.oauth2.core.OAuth2AuthorizationException;

import java.math.BigDecimal;
import java.util.UUID;

@Component
public class RiskClient {
    private final RestClient restClient;
    private final OAuth2AuthorizedClientManager authorizedClientManager;

    //@Value 是让Spring在构造这个实例时参数从配置文件里读取并自动付给这个构造参数
    public RiskClient(
            @Value("${risk.base-url}") String baseUrl,
            OAuth2AuthorizedClientManager authorizedClientManager) {
        this.authorizedClientManager = authorizedClientManager;

        var requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(1000);
        requestFactory.setReadTimeout(2000);

        this.restClient = RestClient.builder()
                .baseUrl(baseUrl)
                .requestFactory(requestFactory)
                .build();
    }

    public void checkAllowed(UUID toAccountId, BigDecimal amount, String currency) {
        RiskCheckResponse response;
        try{
            //get access token from Keycloak
            var authorizeRequest = OAuth2AuthorizeRequest
                    .withClientRegistrationId("risk-client")
                    .principal("transfer-service")
                    .build();
            var authorizedClient = this.authorizedClientManager.authorize(authorizeRequest);
            if (authorizedClient == null){
                throw new ResponseStatusException(
                        HttpStatus.SERVICE_UNAVAILABLE,
                        "Unable to obtain risk service token");
            }
            String accessToken = authorizedClient.getAccessToken().getTokenValue();

            //call to risk service
            response = restClient.post()
                    .uri("/internal/risk/check")
                    .headers(headers -> headers.setBearerAuth(accessToken))
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(new RiskCheckRequest(toAccountId,amount,currency))
                    .retrieve()
                    .body(RiskCheckResponse.class);
        }catch(OAuth2AuthorizationException | RestClientException ex){
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Risk service authentication or call failed", ex);
        }

        if (response == null || response.allowed() == null){
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Invalid risk check response");
        }

        if (!response.allowed()){
            throw new ResponseStatusException(
                    422,
                    "Transfer rejected by risk check",
                    null
                    );
        }
    }
}
