package com.example.demo.dto;

import com.example.demo.model.Applicant;
import com.example.demo.model.FinalDecision;

public class ApplicantStatusDTO {
    private final String fullName;
    private final String desiredResearchField;
    private final int stage;
    private final FinalDecision finalDecision;

    public ApplicantStatusDTO(Applicant applicant, int stage) {
        this.fullName = applicant.getFullName();
        this.desiredResearchField = applicant.getDesiredResearchField();
        this.stage = stage;
        this.finalDecision = applicant.getFinalDecision();
    }

    public String getFullName() { return fullName; }
    public String getDesiredResearchField() { return desiredResearchField; }
    public int getStage() { return stage; }
    public FinalDecision getFinalDecision() { return finalDecision; }
}