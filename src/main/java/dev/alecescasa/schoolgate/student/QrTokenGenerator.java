package dev.alecescasa.schoolgate.student;

import org.springframework.stereotype.Component;

import java.security.SecureRandom;

/**
 * Makes the random token printed as a QR code on a student's ID card: 26 Crockford base32
 * characters (130 random bits). The letters I, L, O and U are left out, so a token can't be
 * misread. The card holds no name or student number.
 */
@Component
public class QrTokenGenerator {

    private static final char[] ALPHABET = "0123456789ABCDEFGHJKMNPQRSTVWXYZ".toCharArray();
    public static final int LENGTH = 26;
    public static final String PATTERN = "^[0-9A-HJKMNP-TV-Z]{26}$";

    // SecureRandom, not Random: tokens must not be guessable.
    private final SecureRandom random = new SecureRandom();

    public String newToken() {
        char[] token = new char[LENGTH];
        for (int i = 0; i < LENGTH; i++) {
            token[i] = ALPHABET[random.nextInt(ALPHABET.length)];
        }
        return new String(token);
    }
}
