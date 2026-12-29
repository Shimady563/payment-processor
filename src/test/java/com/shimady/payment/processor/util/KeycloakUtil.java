package com.shimady.payment.processor.util;

import com.shimady.payment.processor.config.containers.PaymentKeycloakContainer;
import lombok.experimental.UtilityClass;

import static com.shimady.payment.processor.config.containers.PaymentKeycloakContainer.REALM_NAME;

@UtilityClass
public class KeycloakUtil {
    private static final String CLIENT_ID = "test-client";

    public static String getAccessToken(String username, String password) {
        return getAccessToken(CLIENT_ID, username, password);
    }

    public static String getAccessToken(String clientId, String username, String password) {
        return PaymentKeycloakContainer.getInstance().getAccessToken(REALM_NAME, clientId, username, password);
    }
}
