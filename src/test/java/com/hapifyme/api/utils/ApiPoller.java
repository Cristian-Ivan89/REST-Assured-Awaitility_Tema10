package com.hapifyme.api.utils;

import io.restassured.RestAssured;
import io.restassured.http.ContentType;
import io.restassured.response.Response;
import org.awaitility.Awaitility;

import java.time.Duration;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

public class ApiPoller {

    public static String waitForConfirmationToken(String apiKey, String usernameOrEmail) {
        AtomicReference<String> tokenRef = new AtomicReference<>();

        Awaitility.await()
                .atMost(Duration.ofSeconds(15))
                .pollInterval(Duration.ofSeconds(2))
                .ignoreExceptions()
                .until(() -> {
                    Response response = RestAssured.given()
                            .baseUri(ConfigManager.BASE_URL)
                            .header("Authorization", apiKey)
                            .queryParam("api_key", apiKey)
                            .queryParam("username_or_email", usernameOrEmail)
                            .queryParam("username", usernameOrEmail)
                            .queryParam("email", usernameOrEmail)
                            .when()
                            .get(ConfigManager.RETRIEVE_TOKEN_ENDPOINT);


                    if (response.getStatusCode() == 400) {
                        response = RestAssured.given()
                                .baseUri(ConfigManager.BASE_URL)
                                .header("Authorization", apiKey)
                                .contentType(ContentType.JSON)
                                .body(Map.of(
                                        "api_key", apiKey,
                                        "username_or_email", usernameOrEmail,
                                        "email", usernameOrEmail
                                ))
                                .when()
                                .post(ConfigManager.RETRIEVE_TOKEN_ENDPOINT);
                    }

                    System.out.println("Poll status: " + response.getStatusCode() + " | Body: " + response.getBody().asString());

                    if (response.getStatusCode() == 200) {
                        String token = response.jsonPath().getString("confirmation_token");
                        if (token == null || token.isEmpty()) {
                            token = response.jsonPath().getString("token");
                        }
                        if (token != null && !token.isEmpty()) {
                            tokenRef.set(token);
                            return true;
                        }
                    }
                    return false;
                });

        return tokenRef.get();
    }
}
