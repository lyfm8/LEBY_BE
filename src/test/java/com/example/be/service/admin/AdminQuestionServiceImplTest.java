package com.example.be.service.admin;

import com.example.be.dto.request.question.CreateQuestionGroupRequest;
import com.example.be.dto.request.question.CreateStandaloneQuestionRequest;
import com.example.be.dto.request.question.QuestionGroupItemRequest;
import com.example.be.dto.request.question.QuestionMediaItemRequest;
import com.example.be.dto.request.question.QuestionOptionRequest;
import com.example.be.dto.request.question.UpdateStandaloneQuestionRequest;
import com.example.be.dto.response.moduletest.ModuleTestQuestionItemResponse;
import com.example.be.dto.response.question.QuestionDetailResponse;
import com.example.be.dto.response.question.QuestionListItemResponse;
import com.example.be.entity.ability.Ability;
import com.example.be.entity.content.Part;
import com.example.be.entity.media.Media;
import com.example.be.entity.question.Question;
import com.example.be.entity.question.QuestionAbility;
import com.example.be.entity.question.QuestionMedia;
import com.example.be.enums.ability.ESection;
import com.example.be.enums.media.EMediaResourceType;
import com.example.be.enums.media.EMediaStatus;
import com.example.be.exception.BaseException;
import com.example.be.exception.ErrorCode;
import com.example.be.mapper.question.QuestionMapper;
import com.example.be.repository.ability.AbilityRepository;
import com.example.be.repository.content.ModuleTestAnswerRepository;
import com.example.be.repository.content.PartRepository;
import com.example.be.repository.diagnostic.DiagnosticAnswerRepository;
import com.example.be.repository.media.MediaRepository;
import com.example.be.repository.question.DiagnosticTestQuestionRepository;
import com.example.be.repository.question.ModuleTestQuestionRepository;
import com.example.be.repository.question.PracticeQuestionRepository;
import com.example.be.repository.question.QuestionRepository;
import com.example.be.service.media.service.MediaService;
import com.example.be.service.admin.implement.AdminQuestionServiceImpl;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit Test kiểm thử logic nghiệp vụ của AdminQuestionServiceImpl (UC A04).
 */
@ExtendWith(MockitoExtension.class)
class AdminQuestionServiceImplTest {

    @Mock
    private QuestionRepository questionRepository;
    @Mock
    private PartRepository partRepository;
    @Mock
    private AbilityRepository abilityRepository;
    @Mock
    private MediaRepository mediaRepository;
    @Mock
    private DiagnosticTestQuestionRepository diagnosticTestQuestionRepository;
    @Mock
    private ModuleTestQuestionRepository moduleTestQuestionRepository;
    @Mock
    private PracticeQuestionRepository practiceQuestionRepository;
    @Mock
    private DiagnosticAnswerRepository diagnosticAnswerRepository;
    @Mock
    private ModuleTestAnswerRepository moduleTestAnswerRepository;
    @Mock
    private MediaService mediaService;

    @Spy
    private QuestionMapper questionMapper = new QuestionMapper(new ObjectMapper());

    @InjectMocks
    private AdminQuestionServiceImpl questionService;

    private Part listeningPart;
    private Part readingPart;
    private Ability listeningAbility;
    private Media audioMedia;

    @BeforeEach
    void setUp() {
        listeningPart = new Part();
        listeningPart.setId(1L);
        listeningPart.setName("Part 1: Photographs");
        listeningPart.setSections(ESection.LISTENING);

        readingPart = new Part();
        readingPart.setId(5L);
        readingPart.setName("Part 5: Incomplete Sentences");
        readingPart.setSections(ESection.READING);

        listeningAbility = new Ability();
        listeningAbility.setId(10L);
        listeningAbility.setName("Nhận diện hành động người");
        listeningAbility.setPart(listeningPart);

        audioMedia = Media.builder()
                .publicId("audio_01")
                .secureUrl("https://res.cloudinary.com/demo/audio.mp3")
                .format("mp3")
                .resourceType(EMediaResourceType.VIDEO)
                .bytes(1024L)
                .status(EMediaStatus.PENDING)
                .build();
        audioMedia.setId(100L);
    }

    @Test
    @DisplayName("Tạo câu hỏi đơn thành công khi dữ liệu hợp lệ")
    void createStandaloneQuestion_Success() {
        CreateStandaloneQuestionRequest request = CreateStandaloneQuestionRequest.builder()
                .name("Câu hỏi tranh Part 1")
                .partId(1L)
                .abilityIds(List.of(10L))
                .difficulty(2)
                .text("Look at the picture.")
                .options(List.of(
                        new QuestionOptionRequest("A", "Option A"),
                        new QuestionOptionRequest("B", "Option B"),
                        new QuestionOptionRequest("C", "Option C"),
                        new QuestionOptionRequest("D", "Option D")
                ))
                .correctKey("B")
                .medias(List.of(new QuestionMediaItemRequest(100L, 1)))
                .build();

        when(partRepository.findById(1L)).thenReturn(Optional.of(listeningPart));
        when(abilityRepository.findAllById(List.of(10L))).thenReturn(List.of(listeningAbility));
        when(mediaRepository.findAllById(List.of(100L))).thenReturn(List.of(audioMedia));
        when(questionRepository.save(any(Question.class))).thenAnswer(inv -> {
            Question q = inv.getArgument(0);
            q.setId(1L);
            return q;
        });

        QuestionDetailResponse response = questionService.createStandaloneQuestion(request);

        assertThat(response).isNotNull();
        assertThat(response.getId()).isEqualTo(1L);
        assertThat(response.getCorrectKey()).isEqualTo("B");
        verify(mediaService).confirmMedia(audioMedia);
        verify(questionRepository).save(any(Question.class));
    }

    @Test
    @DisplayName("Ném ngoại lệ QUESTION_INVALID khi correctKey không nằm trong danh sách options")
    void createStandaloneQuestion_Throws_WhenInvalidCorrectKey() {
        CreateStandaloneQuestionRequest request = CreateStandaloneQuestionRequest.builder()
                .name("Câu hỏi lỗi")
                .partId(1L)
                .abilityIds(List.of(10L))
                .difficulty(1)
                .options(List.of(
                        new QuestionOptionRequest("A", "Option A"),
                        new QuestionOptionRequest("B", "Option B"),
                        new QuestionOptionRequest("C", "Option C")
                ))
                .correctKey("D")
                .build();

        assertThatThrownBy(() -> questionService.createStandaloneQuestion(request))
                .isInstanceOf(BaseException.class)
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.QUESTION_INVALID);
    }

    @Test
    @DisplayName("Ném ngoại lệ QUESTION_INVALID khi kỹ năng Ability không thuộc về Part đã chọn")
    void createStandaloneQuestion_Throws_WhenAbilityDoesNotBelongToPart() {
        Ability readingAbility = new Ability();
        readingAbility.setId(20L);
        readingAbility.setName("Ngữ pháp thì");
        readingAbility.setPart(readingPart);

        CreateStandaloneQuestionRequest request = CreateStandaloneQuestionRequest.builder()
                .name("Câu hỏi lệch Part")
                .partId(1L)
                .abilityIds(List.of(20L))
                .difficulty(2)
                .options(List.of(
                        new QuestionOptionRequest("A", "A"),
                        new QuestionOptionRequest("B", "B"),
                        new QuestionOptionRequest("C", "C")
                ))
                .correctKey("A")
                .build();

        when(partRepository.findById(1L)).thenReturn(Optional.of(listeningPart));
        when(abilityRepository.findAllById(List.of(20L))).thenReturn(List.of(readingAbility));

        assertThatThrownBy(() -> questionService.createStandaloneQuestion(request))
                .isInstanceOf(BaseException.class)
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.QUESTION_INVALID);
    }

    @Test
    @DisplayName("Chặn xóa và ném QUESTION_IN_USE khi câu hỏi đang nằm trong đề thi chẩn đoán (Luồng 2b)")
    void deleteQuestion_Throws_WhenQuestionInUse() {
        Question question = new Question();
        question.setId(50L);

        when(questionRepository.findById(50L)).thenReturn(Optional.of(question));
        when(questionRepository.findSubQuestionIdsByParentId(50L)).thenReturn(Collections.emptyList());
        when(diagnosticTestQuestionRepository.existsByQuestionIdIn(List.of(50L))).thenReturn(true);

        assertThatThrownBy(() -> questionService.deleteQuestion(50L))
                .isInstanceOf(BaseException.class)
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.QUESTION_IN_USE);
    }

    @Test
    @DisplayName("Xóa câu hỏi thành công và thu hồi media khi câu hỏi không nằm trong đề thi")
    void deleteQuestion_Success() {
        Question question = new Question();
        question.setId(60L);

        when(questionRepository.findById(60L)).thenReturn(Optional.of(question));
        when(questionRepository.findSubQuestionIdsByParentId(60L)).thenReturn(Collections.emptyList());
        when(diagnosticTestQuestionRepository.existsByQuestionIdIn(List.of(60L))).thenReturn(false);
        when(moduleTestQuestionRepository.existsByQuestionIdIn(List.of(60L))).thenReturn(false);
        when(practiceQuestionRepository.existsByQuestionIdIn(List.of(60L))).thenReturn(false);
        when(diagnosticAnswerRepository.existsByQuestionIdIn(List.of(60L))).thenReturn(false);
        when(moduleTestAnswerRepository.existsByQuestionIdIn(List.of(60L))).thenReturn(false);

        questionService.deleteQuestion(60L);

        verify(questionRepository).delete(question);
    }

    @Test
    @DisplayName("Chặn xóa câu hỏi khi đang được gắn vào bài thực hành PracticeQuestion")
    void deleteQuestion_WhenInPracticeQuestions_ThrowsQuestionInUse() {
        Question question = new Question();
        question.setId(61L);

        when(questionRepository.findById(61L)).thenReturn(Optional.of(question));
        when(questionRepository.findSubQuestionIdsByParentId(61L)).thenReturn(Collections.emptyList());
        when(diagnosticTestQuestionRepository.existsByQuestionIdIn(List.of(61L))).thenReturn(false);
        when(moduleTestQuestionRepository.existsByQuestionIdIn(List.of(61L))).thenReturn(false);
        when(practiceQuestionRepository.existsByQuestionIdIn(List.of(61L))).thenReturn(true);

        assertThatThrownBy(() -> questionService.deleteQuestion(61L))
                .isInstanceOf(BaseException.class)
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.QUESTION_IN_USE);
        verify(questionRepository, never()).delete(any(Question.class));
    }

    @Test
    @DisplayName("Tạo chùm câu hỏi thành công khi các câu hỏi con có linh hoạt 3 hoặc 4 phương án trả lời")
    void createQuestionGroup_AllowsMixed3And4Options_Success() {
        Ability readingAbility = new Ability();
        readingAbility.setId(20L);
        readingAbility.setName("Đọc hiểu chi tiết");
        readingAbility.setPart(readingPart);

        QuestionGroupItemRequest itemWith3Options = QuestionGroupItemRequest.builder()
                .name("Câu con 1 (3 đáp án)")
                .text("Question 1?")
                .options(List.of(
                        new QuestionOptionRequest("A", "Opt A"),
                        new QuestionOptionRequest("B", "Opt B"),
                        new QuestionOptionRequest("C", "Opt C")
                ))
                .correctKey("C")
                .abilityIds(List.of(20L))
                .difficulty(2)
                .build();

        QuestionGroupItemRequest itemWith4Options = QuestionGroupItemRequest.builder()
                .name("Câu con 2 (4 đáp án)")
                .text("Question 2?")
                .options(List.of(
                        new QuestionOptionRequest("A", "Opt A"),
                        new QuestionOptionRequest("B", "Opt B"),
                        new QuestionOptionRequest("C", "Opt C"),
                        new QuestionOptionRequest("D", "Opt D")
                ))
                .correctKey("D")
                .abilityIds(List.of(20L))
                .difficulty(4)
                .build();

        CreateQuestionGroupRequest groupRequest = CreateQuestionGroupRequest.builder()
                .name("Chùm câu hỏi Part 6/7 linh hoạt đáp án")
                .partId(5L)
                .passage("This is a sample passage for testing.")
                .items(List.of(itemWith3Options, itemWith4Options))
                .build();

        when(partRepository.findById(5L)).thenReturn(Optional.of(readingPart));
        when(abilityRepository.findAllById(List.of(20L))).thenReturn(List.of(readingAbility));
        when(questionRepository.save(any(Question.class))).thenAnswer(inv -> {
            Question saved = inv.getArgument(0);
            saved.setId(200L);
            return saved;
        });

        QuestionDetailResponse response = questionService.createQuestionGroup(groupRequest);

        assertThat(response).isNotNull();
        assertThat(response.getId()).isEqualTo(200L);
        assertThat(response.getItems()).hasSize(2);
        assertThat(response.getItems().get(0).getOptions()).hasSize(3);
        assertThat(response.getItems().get(0).getCorrectKey()).isEqualTo("C");
        assertThat(response.getItems().get(1).getOptions()).hasSize(4);
        assertThat(response.getItems().get(1).getCorrectKey()).isEqualTo("D");
        verify(questionRepository).save(any(Question.class));
    }

    @Test
    @DisplayName("JSON serialization giữ nguyên tên field isGroup và isMatchingAbility thay vì cắt tiền tố is")
    void dtoSerialization_preservesIsGroupAndIsMatchingAbilityKeys() {
        ObjectMapper mapper = new ObjectMapper();

        QuestionListItemResponse listItem = QuestionListItemResponse.builder()
                .id(11653L)
                .name("Part 7 Triple 43")
                .isGroup(true)
                .itemCount(5)
                .build();
        JsonNode listNode = mapper.readTree(mapper.writeValueAsString(listItem));
        assertThat(listNode.has("isGroup")).isTrue();
        assertThat(listNode.get("isGroup").asBoolean()).isTrue();
        assertThat(listNode.has("group")).isFalse();

        QuestionDetailResponse detail = QuestionDetailResponse.builder()
                .id(11653L)
                .name("Part 7 Triple 43")
                .isGroup(true)
                .build();
        JsonNode detailNode = mapper.readTree(mapper.writeValueAsString(detail));
        assertThat(detailNode.has("isGroup")).isTrue();
        assertThat(detailNode.get("isGroup").asBoolean()).isTrue();
        assertThat(detailNode.has("group")).isFalse();

        ModuleTestQuestionItemResponse moduleTestItem = ModuleTestQuestionItemResponse.builder()
                .questionId(101L)
                .isMatchingAbility(true)
                .build();
        JsonNode moduleTestNode = mapper.readTree(mapper.writeValueAsString(moduleTestItem));
        assertThat(moduleTestNode.has("isMatchingAbility")).isTrue();
        assertThat(moduleTestNode.get("isMatchingAbility").asBoolean()).isTrue();
        assertThat(moduleTestNode.has("matchingAbility")).isFalse();
    }

    @Test
    @DisplayName("Cập nhật câu hỏi đơn đồng bộ tại chỗ ability và 3 ảnh mới mà không xóa-tạo lại bản ghi cũ")
    void updateStandaloneQuestion_syncsAbilitiesAndMediasInPlace_WithoutRecreatingExistingLinks() {
        Ability readingAbility = new Ability();
        readingAbility.setId(20L);
        readingAbility.setName("Từ loại");
        readingAbility.setPart(readingPart);

        Media existingImg = Media.builder()
                .publicId("img_existing")
                .secureUrl("https://res.cloudinary.com/demo/img1.png")
                .format("png")
                .resourceType(EMediaResourceType.IMAGE)
                .bytes(2048L)
                .status(EMediaStatus.ACTIVE)
                .build();
        existingImg.setId(201L);

        Media newImg2 = Media.builder()
                .publicId("img_new_2")
                .secureUrl("https://res.cloudinary.com/demo/img2.png")
                .format("png")
                .resourceType(EMediaResourceType.IMAGE)
                .bytes(2048L)
                .status(EMediaStatus.PENDING)
                .build();
        newImg2.setId(202L);

        Media newImg3 = Media.builder()
                .publicId("img_new_3")
                .secureUrl("https://res.cloudinary.com/demo/img3.png")
                .format("png")
                .resourceType(EMediaResourceType.IMAGE)
                .bytes(2048L)
                .status(EMediaStatus.PENDING)
                .build();
        newImg3.setId(203L);

        Question existingQuestion = new Question();
        existingQuestion.setId(7770L);
        existingQuestion.setName("Câu hỏi Part 5 cũ");
        existingQuestion.setPart(readingPart);
        existingQuestion.setSections(ESection.READING);

        QuestionAbility existingQa = new QuestionAbility();
        existingQa.setId(501L);
        existingQa.setQuestion(existingQuestion);
        existingQa.setAbility(readingAbility);
        existingQa.setOrderNo(1);
        existingQa.setPoints(1);
        existingQuestion.getQuestionAbilities().add(existingQa);

        QuestionMedia existingQm = QuestionMedia.builder()
                .id(601L)
                .question(existingQuestion)
                .media(existingImg)
                .orderNo(1)
                .build();
        existingQuestion.getQuestionMedias().add(existingQm);

        UpdateStandaloneQuestionRequest request = UpdateStandaloneQuestionRequest.builder()
                .name("Câu hỏi Part 5 đã thêm 3 ảnh")
                .partId(5L)
                .abilityIds(List.of(20L, 20L))
                .difficulty(3)
                .text("Updated prompt")
                .options(List.of(
                        new QuestionOptionRequest("A", "Opt A"),
                        new QuestionOptionRequest("B", "Opt B"),
                        new QuestionOptionRequest("C", "Opt C"),
                        new QuestionOptionRequest("D", "Opt D")
                ))
                .correctKey("A")
                .medias(List.of(
                        new QuestionMediaItemRequest(201L, 1),
                        new QuestionMediaItemRequest(202L, 2),
                        new QuestionMediaItemRequest(203L, 3)
                ))
                .build();

        when(questionRepository.findById(7770L)).thenReturn(Optional.of(existingQuestion));
        when(partRepository.findById(5L)).thenReturn(Optional.of(readingPart));
        when(abilityRepository.findAllById(List.of(20L))).thenReturn(List.of(readingAbility));
        when(mediaRepository.findAllById(List.of(201L, 202L, 203L)))
                .thenReturn(List.of(newImg3, existingImg, newImg2));
        when(questionRepository.save(any(Question.class))).thenAnswer(inv -> inv.getArgument(0));

        QuestionDetailResponse response = questionService.updateStandaloneQuestion(7770L, request);

        assertThat(response.getId()).isEqualTo(7770L);
        assertThat(existingQuestion.getQuestionAbilities()).hasSize(1);
        assertThat(existingQuestion.getQuestionAbilities().get(0)).isSameAs(existingQa);
        assertThat(existingQuestion.getQuestionMedias()).hasSize(3);
        assertThat(existingQuestion.getQuestionMedias().get(0)).isSameAs(existingQm);
        assertThat(existingQuestion.getQuestionMedias().stream().map(qm -> qm.getMedia().getId()).toList())
                .containsExactly(201L, 202L, 203L);
        assertThat(existingQuestion.getQuestionMedias().stream().map(QuestionMedia::getOrderNo).toList())
                .containsExactly(1, 2, 3);
        verify(mediaService).confirmMedia(existingImg);
        verify(mediaService).confirmMedia(newImg2);
        verify(mediaService).confirmMedia(newImg3);
    }

    @Test
    @DisplayName("Tìm kiếm theo mã câu hỏi (Q-7770, G-11653, Q-P5-0077) khớp trực tiếp cột id kết hợp name")
    @SuppressWarnings("unchecked")
    void getQuestions_searchByQuestionCode_addsIdEqualsPredicate() {
        Pageable pageable = PageRequest.of(0, 10);
        when(questionRepository.findAll(any(Specification.class), any(Pageable.class)))
                .thenReturn(Page.empty());

        questionService.getQuestions("Q-7770", null, null, null, null, null, pageable);
        questionService.getQuestions("G-11653", null, null, null, null, null, pageable);
        questionService.getQuestions("Q-P5-0077", null, null, null, null, null, pageable);
        questionService.getQuestions("interface", null, null, null, null, null, pageable);

        ArgumentCaptor<Specification<Question>> specCaptor = ArgumentCaptor.forClass(Specification.class);
        verify(questionRepository, times(4))
                .findAll(specCaptor.capture(), any(Pageable.class));

        List<Specification<Question>> capturedSpecs = specCaptor.getAllValues();
        assertCodeSearchMatchesId(capturedSpecs.get(0), 7770L);
        assertCodeSearchMatchesId(capturedSpecs.get(1), 11653L);
        assertCodeSearchMatchesId(capturedSpecs.get(2), 77L);

        Root<Question> rootText = mock(Root.class);
        CriteriaQuery<?> queryText = mock(CriteriaQuery.class);
        CriteriaBuilder cbText = mock(CriteriaBuilder.class);
        Path<Object> parentPath = mock(Path.class);
        Path<String> namePath = mock(Path.class);
        Expression<String> lowerName = mock(Expression.class);
        when(rootText.get("parent")).thenReturn(parentPath);
        when(rootText.get("name")).thenReturn((Path) namePath);
        when(cbText.lower(namePath)).thenReturn(lowerName);

        capturedSpecs.get(3).toPredicate(rootText, queryText, cbText);
        verify(rootText, never()).get("id");
        verify(cbText).like(lowerName, "%interface%");
    }

    @SuppressWarnings("unchecked")
    private void assertCodeSearchMatchesId(Specification<Question> spec, Long expectedId) {
        Root<Question> root = mock(Root.class);
        CriteriaQuery<?> query = mock(CriteriaQuery.class);
        CriteriaBuilder cb = mock(CriteriaBuilder.class);
        Path<Object> parentPath = mock(Path.class);
        Path<Object> idPath = mock(Path.class);
        Path<String> namePath = mock(Path.class);
        Expression<String> lowerName = mock(Expression.class);
        Predicate namePred = mock(Predicate.class);
        Predicate idPred = mock(Predicate.class);

        when(root.get("parent")).thenReturn(parentPath);
        when(root.get("id")).thenReturn(idPath);
        when(root.get("name")).thenReturn((Path) namePath);
        when(cb.lower(namePath)).thenReturn(lowerName);
        when(cb.like(any(Expression.class), any(String.class))).thenReturn(namePred);
        when(cb.equal(idPath, expectedId)).thenReturn(idPred);

        spec.toPredicate(root, query, cb);

        verify(cb).equal(idPath, expectedId);
        verify(cb).or(idPred, namePred);
    }
}

