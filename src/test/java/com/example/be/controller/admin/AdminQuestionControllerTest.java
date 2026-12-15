package com.example.be.controller.admin;

import com.example.be.common.ApiResponse;
import com.example.be.dto.response.question.QuestionListItemResponse;
import com.example.be.service.admin.service.AdminQuestionImportService;
import com.example.be.service.admin.service.AdminQuestionService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit test kiểm chứng thứ tự sắp xếp mặc định câu hỏi mới nhất lên đầu (createdAt DESC, id DESC)
 * trên {@link AdminQuestionController}.
 */
@ExtendWith(MockitoExtension.class)
class AdminQuestionControllerTest {

    @Mock
    private AdminQuestionService questionService;

    @Mock
    private AdminQuestionImportService questionImportService;

    @InjectMocks
    private AdminQuestionController controller;

    @Test
    void getQuestions_shouldDefaultSortByCreatedAtDescThenIdDesc() {
        Page<QuestionListItemResponse> emptyPage = new PageImpl<>(List.of());
        when(questionService.getQuestions(eq(null), eq(null), eq(null), eq(null), eq(null), eq("ALL"), any(Pageable.class)))
                .thenReturn(emptyPage);

        ResponseEntity<ApiResponse<List<QuestionListItemResponse>>> response =
                controller.getQuestions(0, 10, null, null, null, null, null, "ALL");

        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().isSuccess()).isTrue();

        ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
        verify(questionService).getQuestions(
                eq(null), eq(null), eq(null), eq(null), eq(null), eq("ALL"), pageableCaptor.capture()
        );

        List<Sort.Order> orders = pageableCaptor.getValue().getSort().toList();
        assertThat(orders).hasSize(2);
        assertThat(orders.get(0).getProperty()).isEqualTo("createdAt");
        assertThat(orders.get(0).getDirection()).isEqualTo(Sort.Direction.DESC);
        assertThat(orders.get(1).getProperty()).isEqualTo("id");
        assertThat(orders.get(1).getDirection()).isEqualTo(Sort.Direction.DESC);
    }
}
