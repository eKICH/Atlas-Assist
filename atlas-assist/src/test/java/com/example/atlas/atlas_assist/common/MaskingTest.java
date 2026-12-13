package com.example.atlas.atlas_assist.common;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class MaskingTest {

    @Test
    void keepsOnlyTheLastFourCharacters() {
        assertThat(Masking.account("ACC-1001")).isEqualTo("****1001");
    }

    @Test
    void shortValuesAreFullyMasked() {
        assertThat(Masking.account("AB")).isEqualTo("****");
        assertThat(Masking.account("ABCD")).isEqualTo("****");
    }

    @Test
    void nullIsSafe() {
        assertThat(Masking.account(null)).isEqualTo("null");
    }
}
