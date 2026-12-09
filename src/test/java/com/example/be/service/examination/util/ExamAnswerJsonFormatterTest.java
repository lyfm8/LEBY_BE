package com.example.be.service.examination.util;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ExamAnswerJsonFormatterTest {

    @Test
    void toSelectedAnswerJson_returnsFormattedJsonForValidOption() {
        assertThat(ExamAnswerJsonFormatter.toSelectedAnswerJson("A"))
                .isEqualTo("{\"selected\":\"A\"}");
        assertThat(ExamAnswerJsonFormatter.toSelectedAnswerJson(" C "))
                .isEqualTo("{\"selected\":\"C\"}");
    }

    @Test
    void toSelectedAnswerJson_returnsNullForNullOrBlankOption() {
        assertThat(ExamAnswerJsonFormatter.toSelectedAnswerJson(null)).isNull();
        assertThat(ExamAnswerJsonFormatter.toSelectedAnswerJson("")).isNull();
        assertThat(ExamAnswerJsonFormatter.toSelectedAnswerJson("   ")).isNull();
    }
}
