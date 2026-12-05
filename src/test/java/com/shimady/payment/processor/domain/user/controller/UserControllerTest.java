package com.shimady.payment.processor.domain.user.controller;

import com.shimady.payment.processor.config.SpringBootIntegrationTest;
import com.shimady.payment.processor.domain.user.controller.dto.UserDto;
import com.shimady.payment.processor.security.permission.UserPermissions;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.client.RestTestClient;

import java.util.stream.Stream;

import static com.shimady.payment.processor.util.KeycloakUtil.getAccessToken;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

@AutoConfigureRestTestClient
@SpringBootIntegrationTest
class UserControllerTest {
    private static final String BASE_URI = "http://localhost:%d/api/v1/users";

    @LocalServerPort
    private int port;

    @Autowired
    private RestTestClient restTestClient;

    @ParameterizedTest
    @MethodSource("getUsers")
    void shouldReturnAuthenticatedUserPrincipal(String username, String password, String permission) {
        String token = getAccessToken(username, password);

        var result = restTestClient.get()
                .uri(BASE_URI.formatted(port))
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .exchange()
                .expectBody(UserDto.class)
                .returnResult();

        assertNotNull(result.getResponseBody());
        assertEquals(username, result.getResponseBody().username());
        assertThat(result.getResponseBody().roles()).isNotEmpty()
                .extracting(UserPermissions::getAuthority)
                .contains(permission);
    }

    private static Stream<Arguments> getUsers() {
        return Stream.of(
                Arguments.arguments("test-admin", "test-admin-password", "READ_USER_INFO"),
                Arguments.arguments("test-user", "test-password", "READ_USER_INFO")
        );
    }
}