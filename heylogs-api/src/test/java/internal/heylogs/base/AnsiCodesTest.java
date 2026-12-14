package internal.heylogs.base;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class AnsiCodesTest {

    @Test
    void testIsEnabled() {
        assertThat(AnsiCodes.isEnabled(null, "false")).isTrue();
        assertThat(AnsiCodes.isEnabled("", "false")).isTrue();
        assertThat(AnsiCodes.isEnabled("1", "false")).isFalse();
        assertThat(AnsiCodes.isEnabled(null, "true")).isFalse();
    }
}
