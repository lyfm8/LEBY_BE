package com.example.be.service.user.implement;

import com.example.be.dto.request.user.ChangePasswordRequest;
import com.example.be.dto.request.user.UpdateProfileRequest;
import com.example.be.dto.response.user.LearningPathHistoryResponse;
import com.example.be.dto.response.user.ProfileResponse;
import com.example.be.dto.response.user.UserSkillStatResponse;
import com.example.be.entity.ability.Ability;
import com.example.be.entity.ability.UserAbility;
import com.example.be.entity.content.LearningPath;
import com.example.be.entity.content.LearningPathItem;
import com.example.be.entity.content.Module;
import com.example.be.entity.content.Part;
import com.example.be.entity.media.Media;
import com.example.be.entity.setting.AbilityEvaluationRule;
import com.example.be.entity.user.TargetProfile;
import com.example.be.entity.user.User;
import com.example.be.enums.ability.EAbilityStatus;
import com.example.be.enums.content.ELearningPathStatus;
import com.example.be.enums.content.ELessonStatus;
import com.example.be.enums.diagnostic.ETestType;
import com.example.be.enums.media.EMediaStatus;
import com.example.be.exception.BaseException;
import com.example.be.exception.ErrorCode;
import com.example.be.mapper.user.ProfileMapper;
import com.example.be.repository.ability.UserAbilityRepository;
import com.example.be.repository.content.LearningPathItemRepository;
import com.example.be.repository.content.LearningPathRepository;
import com.example.be.repository.content.UserMistakeQueryRepository;
import com.example.be.repository.media.MediaRepository;
import com.example.be.repository.setting.AbilityEvaluationRuleRepository;
import com.example.be.repository.user.UserRepository;
import com.example.be.service.media.service.MediaService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProfileServiceImplTest {

    private static final Long USER_ID = 7L;

    @Mock
    private UserRepository userRepository;

    @Mock
    private UserAbilityRepository userAbilityRepository;

    @Mock
    private UserMistakeQueryRepository userMistakeQueryRepository;

    @Mock
    private AbilityEvaluationRuleRepository abilityEvaluationRuleRepository;

    @Mock
    private LearningPathRepository learningPathRepository;

    @Mock
    private LearningPathItemRepository learningPathItemRepository;

    @Mock
    private MediaRepository mediaRepository;

    @Mock
    private MediaService mediaService;

    @Mock
    private PasswordEncoder passwordEncoder;

    private ProfileServiceImpl profileService;

    @BeforeEach
    void setUp() {
        profileService = new ProfileServiceImpl(
                userRepository,
                userAbilityRepository,
                userMistakeQueryRepository,
                abilityEvaluationRuleRepository,
                learningPathRepository,
                learningPathItemRepository,
                mediaRepository,
                mediaService,
                passwordEncoder,
                new ProfileMapper()
        );
    }

    @Test
    void getProfile_whenUserAbilitiesTableIsEmpty_populatesFullMatrixFromLatestDiagnosticAttempt() {
        User user = buildUser(USER_ID);
        when(userRepository.findById(USER_ID)).thenReturn(Optional.of(user));
        when(userAbilityRepository.findByUserIdWithDetails(USER_ID)).thenReturn(Collections.emptyList());
        when(userMistakeQueryRepository.findLatestCompletedDiagnosticAttemptIds(
                eq(USER_ID), eq(ETestType.DIAGNOSTIC), anyCollection(), any(Pageable.class)))
                .thenReturn(List.of(99L));
        when(userMistakeQueryRepository.aggregateDiagnosticAbilityStatsByAttemptId(99L))
                .thenReturn(List.of(
                        new Object[]{1L, "Human Actions Identification", 1L, 3L, 0L},
                        new Object[]{2L, "Wh-Questions", 2L, 4L, 4L}
                ));
        when(userMistakeQueryRepository.aggregateModuleTestAbilityStatsByUserId(eq(USER_ID), anyCollection()))
                .thenReturn(Collections.emptyList());
        when(abilityEvaluationRuleRepository.findAllWithDetails())
                .thenReturn(List.of(buildRule(1L, 50.0f, 75.0f, 2), buildRule(2L, 50.0f, 75.0f, 2)));

        ProfileResponse response = profileService.getProfile(USER_ID);

        assertThat(response.getSkills()).hasSize(2);
        UserSkillStatResponse first = response.getSkills().get(0);
        assertThat(first.getAbilityName()).isEqualTo("Human Actions Identification");
        assertThat(first.getPartNo()).isEqualTo(1);
        assertThat(first.getAccuracyRate()).isEqualTo(0.0f);
        assertThat(first.getEvidenceCount()).isEqualTo(3);
        assertThat(first.getStatus()).isEqualTo(EAbilityStatus.WEAK);

        UserSkillStatResponse second = response.getSkills().get(1);
        assertThat(second.getAbilityName()).isEqualTo("Wh-Questions");
        assertThat(second.getAccuracyRate()).isEqualTo(100.0f);
        assertThat(second.getStatus()).isEqualTo(EAbilityStatus.STABLE);
    }

    @Test
    void getProfile_mergesPersistedUserAbilitiesWithMissingDiagnosticPartsAndModuleTestProgress() {
        User user = buildUser(USER_ID);
        when(userRepository.findById(USER_ID)).thenReturn(Optional.of(user));

        UserAbility persistedWeak = buildPersistedAbility(1L, "Human Actions Identification", 1L, 25.0f, 4, EAbilityStatus.WEAK);
        when(userAbilityRepository.findByUserIdWithDetails(USER_ID)).thenReturn(List.of(persistedWeak));

        when(userMistakeQueryRepository.findLatestCompletedDiagnosticAttemptIds(
                eq(USER_ID), eq(ETestType.DIAGNOSTIC), anyCollection(), any(Pageable.class)))
                .thenReturn(List.of(100L));
        when(userMistakeQueryRepository.aggregateDiagnosticAbilityStatsByAttemptId(100L))
                .thenReturn(List.of(
                        new Object[]{1L, "Human Actions Identification", 1L, 4L, 1L},
                        new Object[]{5L, "Word Form", 5L, 4L, 2L}
                ));
        // Học viên làm bài thi vượt ải mô-đun Part 1 đúng 7/8 câu -> tổng cộng 8/12 (66.7% -> DEVELOPING)
        when(userMistakeQueryRepository.aggregateModuleTestAbilityStatsByUserId(eq(USER_ID), anyCollection()))
                .thenReturn(List.<Object[]>of(
                        new Object[]{1L, "Human Actions Identification", 1L, 8L, 7L}
                ));
        when(abilityEvaluationRuleRepository.findAllWithDetails())
                .thenReturn(List.of(buildRule(1L, 50.0f, 75.0f, 2), buildRule(5L, 50.0f, 75.0f, 2)));

        ProfileResponse response = profileService.getProfile(USER_ID);

        assertThat(response.getSkills()).hasSize(2);
        UserSkillStatResponse part1 = response.getSkills().get(0);
        assertThat(part1.getAbilityId()).isEqualTo(1L);
        assertThat(part1.getEvidenceCount()).isEqualTo(12);
        assertThat(Math.round(part1.getAccuracyRate())).isEqualTo(67);
        assertThat(part1.getStatus()).isEqualTo(EAbilityStatus.DEVELOPING);

        UserSkillStatResponse part5 = response.getSkills().get(1);
        assertThat(part5.getAbilityId()).isEqualTo(5L);
        assertThat(part5.getEvidenceCount()).isEqualTo(4);
        assertThat(part5.getAccuracyRate()).isEqualTo(50.0f);
        assertThat(part5.getStatus()).isEqualTo(EAbilityStatus.DEVELOPING);
    }

    @Test
    void updateProfile_confirmsNewPendingAvatarAndReleasesOldActiveAvatar() {
        String oldUrl = "https://res.cloudinary.com/leby/image/upload/old-avatar.png";
        String newUrl = "https://res.cloudinary.com/leby/image/upload/new-avatar.png";

        User user = buildUser(USER_ID);
        user.setAvatar(oldUrl);

        Media oldMedia = new Media();
        oldMedia.setPublicId("old-avatar");
        oldMedia.setSecureUrl(oldUrl);
        oldMedia.setStatus(EMediaStatus.ACTIVE);

        Media newMedia = new Media();
        newMedia.setPublicId("new-avatar");
        newMedia.setSecureUrl(newUrl);
        newMedia.setStatus(EMediaStatus.PENDING);

        when(userRepository.findById(USER_ID)).thenReturn(Optional.of(user));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));
        when(mediaRepository.findBySecureUrl(newUrl)).thenReturn(Optional.of(newMedia));
        when(mediaRepository.findBySecureUrl(oldUrl)).thenReturn(Optional.of(oldMedia));
        when(userAbilityRepository.findByUserIdWithDetails(USER_ID)).thenReturn(Collections.emptyList());
        when(userMistakeQueryRepository.findLatestCompletedDiagnosticAttemptIds(
                eq(USER_ID), eq(ETestType.DIAGNOSTIC), anyCollection(), any(Pageable.class)))
                .thenReturn(Collections.emptyList());
        when(userMistakeQueryRepository.aggregateModuleTestAbilityStatsByUserId(eq(USER_ID), anyCollection()))
                .thenReturn(Collections.emptyList());

        UpdateProfileRequest request = new UpdateProfileRequest();
        request.setFullName("Nguyễn Văn B");
        request.setAvatar(newUrl);

        ProfileResponse response = profileService.updateProfile(USER_ID, request);

        assertThat(response.getUser().getAvatar()).isEqualTo(newUrl);
        verify(mediaService).confirmMedia(newMedia);
        verify(mediaService).releaseMedia(oldMedia);
    }

    @Test
    void changePassword_whenNewPasswordExceeds72Bytes_shouldThrowBadRequestWithoutCallingBCrypt() {
        String longPassword = "A".repeat(100);
        ChangePasswordRequest request = ChangePasswordRequest.builder()
                .oldPassword("OldPass123")
                .newPassword(longPassword)
                .confirmPassword(longPassword)
                .build();

        assertThatThrownBy(() -> profileService.changePassword(USER_ID, request))
                .isInstanceOf(BaseException.class)
                .satisfies(ex -> {
                    BaseException baseEx = (BaseException) ex;
                    assertThat(baseEx.getErrorCode()).isEqualTo(ErrorCode.BAD_REQUEST);
                    assertThat(baseEx.getMessage()).contains("72");
                });

        verify(passwordEncoder, never()).encode(any());
        verify(passwordEncoder, never()).matches(any(), any());
    }

    @Test
    void changePassword_whenOldPasswordExceeds72Bytes_shouldThrowBadRequestWithoutCallingBCrypt() {
        ChangePasswordRequest request = ChangePasswordRequest.builder()
                .oldPassword("X".repeat(100))
                .newPassword("NewPass123")
                .confirmPassword("NewPass123")
                .build();

        assertThatThrownBy(() -> profileService.changePassword(USER_ID, request))
                .isInstanceOf(BaseException.class)
                .satisfies(ex -> {
                    BaseException baseEx = (BaseException) ex;
                    assertThat(baseEx.getErrorCode()).isEqualTo(ErrorCode.BAD_REQUEST);
                });

        verify(passwordEncoder, never()).matches(any(), any());
    }

    @Test
    void changePassword_withValidPassword_shouldEncodeAndIncrementTokenVersion() {
        User user = buildUser(USER_ID);
        user.setPassword("hashed-old");
        user.setTokenVersion(1);

        ChangePasswordRequest request = ChangePasswordRequest.builder()
                .oldPassword("OldPass123")
                .newPassword("NewPass123")
                .confirmPassword("NewPass123")
                .build();

        when(userRepository.findById(USER_ID)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("OldPass123", "hashed-old")).thenReturn(true);
        when(passwordEncoder.matches("NewPass123", "hashed-old")).thenReturn(false);
        when(passwordEncoder.encode("NewPass123")).thenReturn("hashed-new");

        profileService.changePassword(USER_ID, request);

        assertThat(user.getPassword()).isEqualTo("hashed-new");
        assertThat(user.getTokenVersion()).isEqualTo(2);
        verify(userRepository).save(user);
    }

    @Test
    void getLearningPathHistory_whenEmpty_returnsEmptyListWithoutQueryingItems() {
        when(learningPathRepository.findWithTargetProfileByUserIdOrderByCreatedAtDesc(USER_ID))
                .thenReturn(Collections.emptyList());

        List<LearningPathHistoryResponse> result = profileService.getLearningPathHistory(USER_ID);

        assertThat(result).isEmpty();
        verify(learningPathItemRepository, never()).findByLearningPathIdInWithModuleAndPartOrderByOrderNoAsc(anyCollection());
    }

    @Test
    void getLearningPathHistory_batchLoadsItemsAndCalculatesProgress() {
        TargetProfile target650 = new TargetProfile();
        target650.setTargetTotalScore(650);
        target650.setDescription("Mục tiêu TOEIC 650");

        TargetProfile target550 = new TargetProfile();
        target550.setTargetTotalScore(550);
        target550.setDescription("Mục tiêu TOEIC 550");

        LearningPath activePath = new LearningPath();
        activePath.setId(20L);
        activePath.setVersion(2);
        activePath.setStatus(ELearningPathStatus.ACTIVE);
        activePath.setTargetProfile(target650);

        LearningPath archivedPath = new LearningPath();
        archivedPath.setId(10L);
        archivedPath.setVersion(1);
        archivedPath.setStatus(ELearningPathStatus.ARCHIVED);
        archivedPath.setTargetProfile(target550);

        Part part1 = new Part();
        part1.setId(1L);
        part1.setName("Part 1: Photographs");

        Module mod1 = new Module();
        mod1.setId(101L);
        mod1.setTitle("Part 1 Core");
        mod1.setPart(part1);

        Module mod2 = new Module();
        mod2.setId(102L);
        mod2.setTitle("Part 1 Advanced");
        mod2.setPart(part1);

        LearningPathItem item1 = new LearningPathItem();
        item1.setLearningPath(activePath);
        item1.setModule(mod1);
        item1.setOrderNo(1);
        item1.setStatus(ELessonStatus.COMPLETED);
        item1.setProgressPercent(100);
        item1.setIsCorrect(true);

        LearningPathItem item2 = new LearningPathItem();
        item2.setLearningPath(activePath);
        item2.setModule(mod2);
        item2.setOrderNo(2);
        item2.setStatus(ELessonStatus.IN_PROGRESS);
        item2.setProgressPercent(40);
        item2.setIsCorrect(false);

        LearningPathItem archivedItem = new LearningPathItem();
        archivedItem.setLearningPath(archivedPath);
        archivedItem.setModule(mod1);
        archivedItem.setOrderNo(1);
        archivedItem.setStatus(ELessonStatus.COMPLETED);
        archivedItem.setProgressPercent(100);
        archivedItem.setIsCorrect(true);

        when(learningPathRepository.findWithTargetProfileByUserIdOrderByCreatedAtDesc(USER_ID))
                .thenReturn(List.of(activePath, archivedPath));
        when(learningPathItemRepository.findByLearningPathIdInWithModuleAndPartOrderByOrderNoAsc(List.of(20L, 10L)))
                .thenReturn(List.of(item1, item2, archivedItem));

        List<LearningPathHistoryResponse> history = profileService.getLearningPathHistory(USER_ID);

        assertThat(history).hasSize(2);
        assertThat(history.get(0).getId()).isEqualTo(20L);
        assertThat(history.get(0).getTargetTotalScore()).isEqualTo(650);
        assertThat(history.get(0).getTotalModules()).isEqualTo(2);
        assertThat(history.get(0).getCompletedModules()).isEqualTo(1);
        assertThat(history.get(0).getProgressPercent()).isEqualTo(50);
        assertThat(history.get(0).getItems()).hasSize(2);

        assertThat(history.get(1).getId()).isEqualTo(10L);
        assertThat(history.get(1).getStatus()).isEqualTo(ELearningPathStatus.ARCHIVED);
        assertThat(history.get(1).getCompletedModules()).isEqualTo(1);
        assertThat(history.get(1).getProgressPercent()).isEqualTo(100);
    }

    private User buildUser(Long id) {
        User user = new User();
        user.setId(id);
        user.setEmail("student@leby.vn");
        user.setFullName("Nguyễn Văn A");
        return user;
    }

    private UserAbility buildPersistedAbility(
            Long abilityId,
            String abilityName,
            Long partId,
            float accuracy,
            int evidence,
            EAbilityStatus status
    ) {
        Ability ability = new Ability();
        ability.setId(abilityId);
        ability.setName(abilityName);

        Part part = new Part();
        part.setId(partId);

        UserAbility ua = new UserAbility();
        ua.setAbility(ability);
        ua.setPart(part);
        ua.setAccuracyRate(accuracy);
        ua.setEvidenceCount(evidence);
        ua.setStatus(status);
        return ua;
    }

    private AbilityEvaluationRule buildRule(Long abilityId, float developing, float stable, int minEvidence) {
        Ability ability = new Ability();
        ability.setId(abilityId);

        AbilityEvaluationRule rule = new AbilityEvaluationRule();
        rule.setAbility(ability);
        rule.setDevelopingThreshold(developing);
        rule.setStableThreshold(stable);
        rule.setMinEvidenceCount(minEvidence);
        return rule;
    }
}
