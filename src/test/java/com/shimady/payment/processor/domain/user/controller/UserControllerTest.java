package com.shimady.payment.processor.domain.user.controller;

import com.shimady.payment.processor.config.SpringBootIntegrationTest;
import com.shimady.payment.processor.domain.user.controller.dto.UserDto;
import com.shimady.payment.processor.security.permission.UserPermissions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.client.RestTestClient;

import java.util.stream.Stream;

import static com.shimady.payment.processor.util.KeycloakUtil.getAccessToken;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

@AutoConfigureRestTestClient
@SpringBootIntegrationTest(properties = "task.execution.scheduleDelayMs=9999999")
class UserControllerTest {
    private static final String GET_USER_INFO_URI = "/users";

    @Autowired
    private RestTestClient restTestClient;

    @ParameterizedTest
    @MethodSource("getUsers")
    void shouldReturnAuthenticatedUserPrincipal(String username, String password, String permission) {
        String token = getAccessToken(username, password);

        var result = restTestClient.get()
                .uri(GET_USER_INFO_URI)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .exchange()
                .expectBody(UserDto.class)
                .returnResult();

        assertNotNull(result.getResponseBody());
        assertEquals(username, result.getResponseBody().username());
        assertThat(result.getResponseBody().permissions()).isNotEmpty()
                .extracting(UserPermissions::getAuthority)
                .contains(permission);
    }

    @Test
    void shouldReturn401WhenNoTokenProvided() {
        restTestClient.get()
                .uri(GET_USER_INFO_URI)
                .exchange()
                .expectStatus()
                .isUnauthorized();
    }

    @Test
    void shouldReturn401WhenTokenHasDifferentAudience() {
        String token = getAccessToken(
                "wrong-audience-client", "wrong-audience-user", "wrong-audience-password");

        restTestClient.get()
                .uri(GET_USER_INFO_URI)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .exchange()
                .expectStatus()
                .isUnauthorized();
    }

    private static Stream<Arguments> getUsers() {
        return Stream.of(
                Arguments.arguments("test-admin", "test-admin-password", "READ_USER_INFO"),
                Arguments.arguments("test-user", "test-password", "READ_USER_INFO")
        );
    }
}
