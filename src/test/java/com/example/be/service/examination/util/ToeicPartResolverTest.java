package com.example.be.service.examination.util;

import com.example.be.entity.content.Part;
import com.example.be.enums.ability.ESection;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ToeicPartResolverTest {

    @Test
    void resolvePartNumber_parsesPartNameAndFallsBackToIdOrDefault() {
        Part part5 = new Part();
        part5.setId(99L);
        part5.setName("Part 5: Incomplete Sentences");
        assertThat(ToeicPartResolver.resolvePartNumber(part5)).isEqualTo(5);

        Part partById = new Part();
        partById.setId(3L);
        partById.setName("Conversations");
        assertThat(ToeicPartResolver.resolvePartNumber(partById)).isEqualTo(3);

        Part emptyPart = new Part();
        assertThat(ToeicPartResolver.resolvePartNumber(emptyPart)).isEqualTo(ToeicPartResolver.DEFAULT_PART_NO);
        assertThat(ToeicPartResolver.resolvePartNumber(null)).isEqualTo(ToeicPartResolver.DEFAULT_PART_NO);
    }

    @Test
    void isListeningPart_distinguishesListeningAndReadingRanges() {
        assertThat(ToeicPartResolver.isListeningPart(1)).isTrue();
        assertThat(ToeicPartResolver.isListeningPart(4)).isTrue();
        assertThat(ToeicPartResolver.isListeningPart(5)).isFalse();
        assertThat(ToeicPartResolver.isListeningPart(7)).isFalse();
        assertThat(ToeicPartResolver.isListeningPart(0)).isFalse();
    }

    @Test
    void isListeningSection_prioritizesSectionThenPartNameThenFallbackId() {
        assertThat(ToeicPartResolver.isListeningSection(ESection.LISTENING, "Part 7: Reading", 7L)).isTrue();
        assertThat(ToeicPartResolver.isListeningSection(ESection.READING, "Part 1: Photos", 1L)).isFalse();
        assertThat(ToeicPartResolver.isListeningSection("LISTENING", null, null)).isTrue();
        assertThat(ToeicPartResolver.isListeningSection("READING", "Part 1: Photos", 1L)).isFalse();

        // Fallback tên Part (không bị nhận nhầm "Part 7 (100 words)" thành Part 1)
        assertThat(ToeicPartResolver.isListeningSection(null, "Part 4 - Short Talks", null)).isTrue();
        assertThat(ToeicPartResolver.isListeningSection(null, "Part 7: Reading (100 words)", null)).isFalse();
        assertThat(ToeicPartResolver.isListeningSection(null, "2", null)).isTrue();
        assertThat(ToeicPartResolver.isListeningSection(null, "6", null)).isFalse();

        // Fallback ID khi thiếu cả section lẫn tên Part
        assertThat(ToeicPartResolver.isListeningSection(null, null, 2L)).isTrue();
        assertThat(ToeicPartResolver.isListeningSection(null, null, 6L)).isFalse();
        assertThat(ToeicPartResolver.isListeningSection(null, null, null)).isFalse();
    }
}
