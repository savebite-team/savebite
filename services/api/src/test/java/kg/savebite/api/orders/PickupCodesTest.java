package kg.savebite.api.orders;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class PickupCodesTest {
    private final PickupCodes codes = new PickupCodes("test-secret-test-secret-test-secret-123");

    @Test
    void codeIsDeterministicPerOrder() {
        UUID id = UUID.randomUUID();
        assertThat(codes.codeFor(id)).isEqualTo(codes.codeFor(id));
    }

    @Test
    void codeUsesSafeAlphabetAndFixedLength() {
        String code = codes.codeFor(UUID.randomUUID());
        assertThat(code).hasSize(PickupCodes.LENGTH);
        assertThat(code.chars()).allMatch(c -> PickupCodes.ALPHABET.indexOf(c) >= 0);
    }

    @Test
    void differentSecretGivesDifferentCode() {
        UUID id = UUID.randomUUID();
        var other = new PickupCodes("another-secret-another-secret-another");
        assertThat(other.codeFor(id)).isNotEqualTo(codes.codeFor(id));
    }

    @Test
    void codesRarelyCollide() {
        Set<String> seen = new HashSet<>();
        for (int i = 0; i < 10_000; i++) {
            seen.add(codes.codeFor(UUID.randomUUID()));
        }
        assertThat(seen.size()).isGreaterThan(9_990);
    }

    @Test
    void hashIgnoresCaseSpacesAndDashes() {
        String code = codes.codeFor(UUID.randomUUID());
        String messy = " " + code.substring(0, 4).toLowerCase() + "-" + code.substring(4) + " ";
        assertThat(codes.hashOf(messy)).isEqualTo(codes.hashOf(code));
    }
}
