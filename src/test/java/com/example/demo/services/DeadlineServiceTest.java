package com.example.demo.services;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

class DeadlineServiceTest {

    LocalDateTime deadline = LocalDateTime.of(2026, 12, 1, 17, 0);
    DeadlineService service;

    @BeforeEach
    void setUp() {
        service = new DeadlineService();
        ReflectionTestUtils.setField(service, "applicationDeadline", deadline);
        ReflectionTestUtils.setField(service, "evaluationDeadline", deadline);
    }

    @Test
    void applicationOpenBeforeAndAtDeadlineButNotAfter() {
        assertTrue(service.isApplicationOpen(deadline.minusMinutes(1)));
        assertTrue(service.isApplicationOpen(deadline));
        assertFalse(service.isApplicationOpen(deadline.plusMinutes(1)));
    }

    @Test
    void evaluationOpenBeforeAndAtDeadlineButNotAfter() {
        assertTrue(service.isEvaluationOpen(deadline.minusMinutes(1)));
        assertTrue(service.isEvaluationOpen(deadline));
        assertFalse(service.isEvaluationOpen(deadline.plusMinutes(1)));
    }

    @Test
    void applicationDeadlineCanBeMovedLater() {
        service.setApplicationDeadline(deadline.minusDays(2), deadline.minusDays(10));
        assertEquals(deadline.minusDays(2), service.getApplicationDeadline());
    }

    @Test
    void applicationDeadlineInThePastIsRejected() {
        LocalDateTime now = deadline.minusDays(1);
        assertThrows(IllegalArgumentException.class, () -> service.setApplicationDeadline(now.minusHours(1), now));
        assertThrows(IllegalArgumentException.class, () -> service.setApplicationDeadline(now, now));
        assertEquals(deadline, service.getApplicationDeadline());
    }

    @Test
    void emptyApplicationDeadlineIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> service.setApplicationDeadline(null, deadline.minusDays(1)));
    }

    @Test
    void applicationDeadlineAfterEvaluationDeadlineIsRejected() {
        assertThrows(IllegalArgumentException.class,
                () -> service.setApplicationDeadline(deadline.plusDays(1), deadline.minusDays(1)));
    }

    @Test
    void evaluationDeadlineCanBeMovedLater() {
        service.setEvaluationDeadline(deadline.plusDays(14), deadline.minusDays(10));
        assertEquals(deadline.plusDays(14), service.getEvaluationDeadline());
    }

    @Test
    void evaluationDeadlineInThePastIsRejected() {
        LocalDateTime now = deadline.plusDays(5);
        assertThrows(IllegalArgumentException.class, () -> service.setEvaluationDeadline(now.minusHours(1), now));
        assertThrows(IllegalArgumentException.class, () -> service.setEvaluationDeadline(now, now));
        assertEquals(deadline, service.getEvaluationDeadline());
    }

    @Test
    void emptyEvaluationDeadlineIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> service.setEvaluationDeadline(null, deadline.minusDays(1)));
    }

    @Test
    void evaluationDeadlineBeforeApplicationDeadlineIsRejected() {
        assertThrows(IllegalArgumentException.class,
                () -> service.setEvaluationDeadline(deadline.minusDays(1), deadline.minusDays(10)));
    }
}