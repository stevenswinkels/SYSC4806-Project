package com.example.demo.services;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

@Service
public class DeadlineService {

    @Value("${custom.deadlines.application}")
    private LocalDateTime applicationDeadline;

    @Value("${custom.deadlines.evaluation}")
    private LocalDateTime evaluationDeadline;

    public LocalDateTime getApplicationDeadline() {
        return applicationDeadline;
    }

    public LocalDateTime getEvaluationDeadline() {
        return evaluationDeadline;
    }

    // submitting exactly at the deadline is still allowed
    public boolean isApplicationOpen(LocalDateTime time) {
        return !time.isAfter(applicationDeadline);
    }

    public boolean isEvaluationOpen(LocalDateTime time) {
        return !time.isAfter(evaluationDeadline);
    }

    // new deadline has to be in the future and not after the evaluation deadline
    public void setApplicationDeadline(LocalDateTime newDeadline, LocalDateTime now) {
        if (newDeadline == null) {
            throw new IllegalArgumentException("Please enter an application deadline");
        }
        if (!newDeadline.isAfter(now)) {
            throw new IllegalArgumentException("The application deadline must be in the future");
        }
        if (newDeadline.isAfter(evaluationDeadline)) {
            throw new IllegalArgumentException("The application deadline must be before the evaluation deadline");
        }
        applicationDeadline = newDeadline;
    }

    // new deadline has to be in the future and not before the application deadline
    public void setEvaluationDeadline(LocalDateTime newDeadline, LocalDateTime now) {
        if (newDeadline == null) {
            throw new IllegalArgumentException("Please enter an evaluation deadline");
        }
        if (!newDeadline.isAfter(now)) {
            throw new IllegalArgumentException("The evaluation deadline must be in the future");
        }
        if (newDeadline.isBefore(applicationDeadline)) {
            throw new IllegalArgumentException("The evaluation deadline must be after the application deadline");
        }
        evaluationDeadline = newDeadline;
    }
}