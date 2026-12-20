package kg.savebite.api.orders;

import java.nio.charset.StandardCharsets;
import java.security.InvalidKeyException;
import java.security.NoSuchAlgorithmException;
import java.util.Locale;
import java.util.UUID;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import kg.savebite.api.shared.Hashing;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Код выдачи = HMAC(секрет сервера, id заказа), 8 символов без похожих букв (0/O, 1/I/L).
 * В БД хранится только SHA-256 от кода, поэтому утечка БД не раскрывает коды.
 * Код не содержит персональных данных. QR-код в приложении кодирует только эту строку.
 */
@Component
public class PickupCodes {
    static final String ALPHABET = "ABCDEFGHJKMNPQRSTUVWXYZ23456789";
    static final int LENGTH = 8;

    private final SecretKeySpec key;

    public PickupCodes(@Value("${savebite.pickup.secret:${savebite.jwt.secret}}") String secret) {
        this.key = new SecretKeySpec(("pickup:" + secret).getBytes(StandardCharsets.UTF_8), "HmacSHA256");
    }

    public String codeFor(UUID orderId) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(key);
            byte[] digest = mac.doFinal(orderId.toString().getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(LENGTH);
            for (int i = 0; i < LENGTH; i++) {
                sb.append(ALPHABET.charAt((digest[i] & 0xFF) % ALPHABET.length()));
            }
            return sb.toString();
        } catch (NoSuchAlgorithmException | InvalidKeyException e) {
            throw new IllegalStateException(e);
        }
    }

    public String hashOf(String code) {
        return Hashing.sha256Hex(normalize(code));
    }

    /** Сотрудник может ввести код с пробелами, дефисами или строчными буквами. */
    public static String normalize(String input) {
        return input == null ? "" : input.replaceAll("[\\s-]", "").toUpperCase(Locale.ROOT);
    }
}
