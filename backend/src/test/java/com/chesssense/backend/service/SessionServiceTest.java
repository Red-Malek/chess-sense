package com.chesssense.backend.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.chesssense.backend.dto.SessionCreateRequest;
import com.chesssense.backend.dto.SessionResponse;
import com.chesssense.backend.entity.Position;
import com.chesssense.backend.entity.SessionPosition;
import com.chesssense.backend.entity.User;
import com.chesssense.backend.exception.BadRequestException;
import com.chesssense.backend.entity.Category;
import com.chesssense.backend.entity.Difficulty;
import com.chesssense.backend.entity.GamePhase;
import com.chesssense.backend.entity.SessionStatus;
import com.chesssense.backend.entity.TrainingSession;
import com.chesssense.backend.exception.ConflictException;
import com.chesssense.backend.exception.ResourceNotFoundException;
import com.chesssense.backend.repository.CategoryRepository;
import com.chesssense.backend.repository.EvaluationRepository;
import com.chesssense.backend.repository.SessionPositionRepository;
import com.chesssense.backend.repository.TrainingSessionRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;

class SessionServiceTest {

    private TrainingSessionRepository sessions;
    private SessionPositionRepository sessionPositions;
    private EvaluationRepository evaluations;
    private EligiblePositions eligible;
    private CurrentUserProvider currentUser;
    private CategoryRepository categories;

    @BeforeEach
    void setUp() {
        sessions = mock(TrainingSessionRepository.class);
        sessionPositions = mock(SessionPositionRepository.class);
        evaluations = mock(EvaluationRepository.class);
        eligible = mock(EligiblePositions.class);
        currentUser = mock(CurrentUserProvider.class);
        categories = mock(CategoryRepository.class);

        User user = new User();
        ReflectionTestUtils.setField(user, "id", 1L);
        when(currentUser.current()).thenReturn(user);
        when(sessions.save(any())).thenAnswer(inv -> inv.getArgument(0));
    }

    private SessionService service(long seed) {
        return new SessionService(sessions, sessionPositions, evaluations, eligible, currentUser, categories,
            new Random(seed));
    }

    private static List<Position> pool(int n) {
        List<Position> list = new ArrayList<>();
        for (long i = 1; i <= n; i++) {
            Position p = new Position();
            ReflectionTestUtils.setField(p, "id", i);
            list.add(p);
        }
        return list;
    }

    private static SessionCreateRequest request(int count) {
        return new SessionCreateRequest(null, null, null, count);
    }

    @SuppressWarnings("unchecked")
    private List<SessionPosition> savedSelection() {
        ArgumentCaptor<Iterable<SessionPosition>> captor =
            (ArgumentCaptor<Iterable<SessionPosition>>) (ArgumentCaptor<?>) ArgumentCaptor.forClass(Iterable.class);
        verify(sessionPositions).saveAll(captor.capture());
        List<SessionPosition> result = new ArrayList<>();
        captor.getValue().forEach(result::add);
        return result;
    }

    @Test
    void createsRequestedCountWithoutDuplicatesAndZeroBasedOrder() {
        when(eligible.find(any(), any(), any())).thenReturn(pool(10));

        SessionResponse response = service(1).create(request(6));

        List<SessionPosition> saved = savedSelection();
        assertThat(saved).hasSize(6);
        assertThat(saved.stream().map(sp -> sp.getPosition().getId()).distinct().count()).isEqualTo(6);
        assertThat(saved.stream().map(SessionPosition::getOrderIndex).toList())
            .containsExactly(0, 1, 2, 3, 4, 5);
        assertThat(response.requestedPositionCount()).isEqualTo(6);
        assertThat(response.positionCount()).isEqualTo(6);
        assertThat(response.answeredCount()).isZero();
    }

    @Test
    void usesTheWholePoolWhenCountEqualsPoolSize() {
        when(eligible.find(any(), any(), any())).thenReturn(pool(4));

        service(1).create(request(4));

        List<SessionPosition> saved = savedSelection();
        assertThat(saved.stream().map(sp -> sp.getPosition().getId()).toList())
            .containsExactlyInAnyOrder(1L, 2L, 3L, 4L);
    }

    @Test
    void rejectsRequestLargerThanPoolInsteadOfShorteningIt() {
        when(eligible.find(any(), any(), any())).thenReturn(pool(3));

        assertThatThrownBy(() -> service(1).create(request(5)))
            .isInstanceOf(BadRequestException.class)
            .hasMessageContaining("only 3");
        verify(sessions, never()).save(any());
        verify(sessionPositions, never()).saveAll(any());
    }

    @Test
    void rejectsWhenNoPositionMatches() {
        when(eligible.find(any(), any(), any())).thenReturn(List.of());

        assertThatThrownBy(() -> service(1).create(request(1)))
            .isInstanceOf(BadRequestException.class);
        verify(sessions, never()).save(any());
    }

    @Test
    void sameSeedGivesSameOrder() {
        when(eligible.find(any(), any(), any())).thenReturn(pool(10));
        service(42).create(request(5));
        List<Long> first = savedSelection().stream().map(sp -> sp.getPosition().getId()).toList();

        SessionPositionRepository second = mock(SessionPositionRepository.class);
        new SessionService(sessions, second, evaluations, eligible, currentUser, categories, new Random(42))
            .create(request(5));
        @SuppressWarnings("unchecked")
        ArgumentCaptor<Iterable<SessionPosition>> captor =
            (ArgumentCaptor<Iterable<SessionPosition>>) (ArgumentCaptor<?>) ArgumentCaptor.forClass(Iterable.class);
        verify(second).saveAll(captor.capture());
        List<Long> again = new ArrayList<>();
        captor.getValue().forEach(sp -> again.add(sp.getPosition().getId()));

        assertThat(again).isEqualTo(first);
    }

    @Test
    void storesTheConfigurationTheSessionWasCreatedWith() {
        when(eligible.find(any(), any(), any())).thenReturn(pool(10));
        Category tactical = new Category();
        ReflectionTestUtils.setField(tactical, "id", 7L);
        tactical.setName("Tactical");
        when(categories.findAllById(any())).thenReturn(List.of(tactical));

        SessionResponse response = service(1).create(
            new SessionCreateRequest(java.util.Set.of(7L), Difficulty.ADVANCED, GamePhase.ENDGAME, 5));

        ArgumentCaptor<TrainingSession> captor = ArgumentCaptor.forClass(TrainingSession.class);
        verify(sessions).save(captor.capture());
        assertThat(captor.getValue().getDifficultyFilter()).isEqualTo(Difficulty.ADVANCED);
        assertThat(captor.getValue().getGamePhaseFilter()).isEqualTo(GamePhase.ENDGAME);
        assertThat(captor.getValue().getCategoryFilter()).extracting(Category::getName).containsExactly("Tactical");
        assertThat(response.configuration().difficulty()).isEqualTo(Difficulty.ADVANCED);
        assertThat(response.configuration().categories()).extracting("name").containsExactly("Tactical");
    }

    @Test
    void openFiltersAreStoredAsUnrestricted() {
        when(eligible.find(any(), any(), any())).thenReturn(pool(10));
        SessionResponse response = service(1).create(request(5));
        assertThat(response.configuration().categories()).isEmpty();
        assertThat(response.configuration().difficulty()).isNull();
        assertThat(response.configuration().gamePhase()).isNull();
    }

    private TrainingSession ownSession(long id, SessionStatus status) {
        TrainingSession s = new TrainingSession();
        ReflectionTestUtils.setField(s, "id", id);
        s.setStatus(status);
        when(sessions.findByIdAndUserId(id, 1L)).thenReturn(Optional.of(s));
        return s;
    }

    @Test
    void endingAnUnfinishedSessionMarksItAbandoned() {
        TrainingSession s = ownSession(5L, SessionStatus.IN_PROGRESS);

        SessionResponse response = service(1).abandon(5L);

        assertThat(s.getStatus()).isEqualTo(SessionStatus.ABANDONED);
        assertThat(response.status()).isEqualTo(SessionStatus.ABANDONED);
        verify(sessions).save(s);
    }

    @Test
    void endingAnEndedSessionAgainChangesNothing() {
        TrainingSession s = ownSession(5L, SessionStatus.ABANDONED);

        SessionResponse response = service(1).abandon(5L);

        assertThat(response.status()).isEqualTo(SessionStatus.ABANDONED);
        verify(sessions, never()).save(any());
        assertThat(s.getStatus()).isEqualTo(SessionStatus.ABANDONED);
    }

    @Test
    void aCompletedSessionCannotBeEnded() {
        TrainingSession s = ownSession(5L, SessionStatus.COMPLETED);

        assertThatThrownBy(() -> service(1).abandon(5L)).isInstanceOf(ConflictException.class);
        assertThat(s.getStatus()).isEqualTo(SessionStatus.COMPLETED);
        verify(sessions, never()).save(any());
    }

    @Test
    void anotherPlayersSessionLooksMissing() {
        when(sessions.findByIdAndUserId(9L, 1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service(1).abandon(9L)).isInstanceOf(ResourceNotFoundException.class);
    }
}
