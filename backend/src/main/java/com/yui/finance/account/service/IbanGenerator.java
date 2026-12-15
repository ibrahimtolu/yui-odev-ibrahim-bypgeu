package com.yui.finance.account.service;

import java.security.SecureRandom;
import org.springframework.stereotype.Component;

/**
 * Generates unique 26-character Turkish IBAN identifiers for newly opened accounts.
 */
@Component
public class IbanGenerator {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String BANK_CODE = "00061";

    public String generateTurkishIban() {
        StringBuilder sb = new StringBuilder(26);
        sb.append("TR");
        sb.append(String.format("%02d", RANDOM.nextInt(10, 99)));
        sb.append(BANK_CODE);
        sb.append('0');
        for (int i = 0; i < 16; i++) {
            sb.append(RANDOM.nextInt(10));
        }
        return sb.toString();
    }
}
