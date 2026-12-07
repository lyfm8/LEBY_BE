package com.example.be.mapper.content;

import com.example.be.dto.response.content.ModuleDetailResponse;
import com.example.be.dto.response.content.ModuleSummaryResponse;
import com.example.be.entity.content.Lesson;
import com.example.be.entity.content.Module;
import com.example.be.enums.content.ELessonType;
import com.example.be.enums.content.EModuleStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests kiểm chứng ModuleMapper đếm đúng số bài giảng Video và bài Thực hành
 * dựa trên ELessonType thay vì kiểm tra videoUrl rỗng.
 */
class ModuleMapperTest {

    private ModuleMapper moduleMapper;

    @BeforeEach
    void setUp() {
        moduleMapper = new ModuleMapper(new LessonMapper());
    }

    @Test
    @DisplayName("toSummaryResponse và toDetailResponse đếm đúng VIDEO (kể cả chưa upload videoUrl) và PRACTICE")
    void countLessonsByLessonType_ShouldIgnoreEmptyVideoUrl() {
        Module module = new Module();
        module.setId(1L);
        module.setTitle("Part 1 Core");
        module.setStatus(EModuleStatus.PUBLISHED);
        module.setDescriptions("Mô tả mục tiêu học tập cho Part 1");

        Lesson videoWithUrl = new Lesson();
        videoWithUrl.setId(10L);
        videoWithUrl.setTitle("Video 1");
        videoWithUrl.setLessonType(ELessonType.VIDEO);
        videoWithUrl.setVideoUrl("https://res.cloudinary.com/demo/video/upload/v1.mp4");
        videoWithUrl.setModule(module);

        Lesson videoWithoutUrl = new Lesson();
        videoWithoutUrl.setId(11L);
        videoWithoutUrl.setTitle("Video nháp chưa gắn file");
        videoWithoutUrl.setLessonType(ELessonType.VIDEO);
        videoWithoutUrl.setVideoUrl("");
        videoWithoutUrl.setModule(module);

        Lesson practiceLesson = new Lesson();
        practiceLesson.setId(12L);
        practiceLesson.setTitle("Practice 1");
        practiceLesson.setLessonType(ELessonType.PRACTICE);
        practiceLesson.setModule(module);

        List<Lesson> lessons = List.of(videoWithUrl, videoWithoutUrl, practiceLesson);
        module.setLessons(lessons);

        ModuleSummaryResponse summary = moduleMapper.toSummaryResponse(module, lessons);
        ModuleDetailResponse detail = moduleMapper.toDetailResponse(module, lessons.size());

        assertThat(summary.getDescriptions()).isEqualTo("Mô tả mục tiêu học tập cho Part 1");
        assertThat(summary.getTotalVideoLessons()).isEqualTo(2);
        assertThat(summary.getTotalPracticeLessons()).isEqualTo(1);
        assertThat(detail.getTotalVideoLessons()).isEqualTo(2);
        assertThat(detail.getTotalPracticeLessons()).isEqualTo(1);
    }
}
