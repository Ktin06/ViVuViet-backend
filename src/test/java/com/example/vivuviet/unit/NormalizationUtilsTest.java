package com.example.vivuviet.unit;

import com.example.vivuviet.util.NormalizationUtils;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class NormalizationUtilsTest {

    @Test
    void normalizePhone_removesSpacesDotsHyphensAndParentheses() {
        assertThat(NormalizationUtils.normalizePhone(" (091) 234-56.78 ")).isEqualTo("0912345678");
        assertThat(NormalizationUtils.normalizePhone("   ")).isNull();
        assertThat(NormalizationUtils.normalizePhone(null)).isNull();
    }

    @Test
    void normalizeEmail_trimsAndLowercases() {
        assertThat(NormalizationUtils.normalizeEmail("  Admin@ViVuViet.VN ")).isEqualTo("admin@vivuviet.vn");
        assertThat(NormalizationUtils.normalizeEmail("   ")).isNull();
        assertThat(NormalizationUtils.normalizeEmail(null)).isNull();
    }

    @Test
    void normalizeCode_trimsAndUppercases() {
        assertThat(NormalizationUtils.normalizeCode("  hn-hp-01 ")).isEqualTo("HN-HP-01");
        assertThat(NormalizationUtils.normalizeCode("")).isNull();
        assertThat(NormalizationUtils.normalizeCode(null)).isNull();
    }

    @Test
    void normalizePlate_stripsNonAlphanumericAndUppercases() {
        assertThat(NormalizationUtils.normalizePlate("29b-123.45")).isEqualTo("29B12345");
        assertThat(NormalizationUtils.normalizePlate("  51F 888.99 ")).isEqualTo("51F88899");
        assertThat(NormalizationUtils.normalizePlate("---")).isNull();
        assertThat(NormalizationUtils.normalizePlate(null)).isNull();
    }

    @Test
    void trimToNull_handlesBlankAndValidStrings() {
        assertThat(NormalizationUtils.trimToNull("  hello  ")).isEqualTo("hello");
        assertThat(NormalizationUtils.trimToNull("   ")).isNull();
        assertThat(NormalizationUtils.trimToNull(null)).isNull();
    }

    @Test
    void toLikePattern_escapesSqlWildcards() {
        assertThat(NormalizationUtils.toLikePattern("50%_off!now")).isEqualTo("%50!%!_off!!now%");
        assertThat(NormalizationUtils.toLikePattern("  Ha Noi ")).isEqualTo("%ha noi%");
        assertThat(NormalizationUtils.toLikePattern("   ")).isNull();
    }

    @Test
    void sha256Hex_producesDeterministic64CharLowercaseDigest() {
        String h1 = NormalizationUtils.sha256Hex("refresh-token-sample");
        String h2 = NormalizationUtils.sha256Hex("refresh-token-sample");
        String h3 = NormalizationUtils.sha256Hex("different-token");

        assertThat(h1).hasSize(64).isEqualTo(h2).isNotEqualTo(h3);
    }
}
