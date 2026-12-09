package com.example.demo.model;

import jakarta.persistence.*;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Entity
public class Professor {
    public static final String DEFAULT_PROFILE_PICTURE = "/images/professors/default-1.svg";

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String name;
    private String email;
    private String profilePicture = DEFAULT_PROFILE_PICTURE;

    @Lob
    @Column(length = 2_097_152)
    private byte[] uploadedProfilePicture;

    private String uploadedProfilePictureContentType;

    @ElementCollection(fetch = FetchType.EAGER)
    private Set<String> researchFields = new HashSet<>();

    @OneToMany(mappedBy = "assignedProfessor")
    private List<Applicant> assignedApplicants = new ArrayList<>();

    protected  Professor() {}

    public Professor(String name, String email, Set<String> researchFields){
        this.name = name;
        this.email = email;
        this.researchFields = (researchFields != null) ? new HashSet<>(researchFields) : new HashSet<>();
    }

    public Long getId() { return id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public Set<String> getResearchFields() { return researchFields; }
    public void setResearchFields(Set<String> fields) { 
        this.researchFields.clear();
        if (fields != null) {
            this.researchFields.addAll(fields);
        }
    }
    public void addResearchField(String field) {
        if (field != null && !field.trim().isEmpty()) {
            this.researchFields.add(field.trim());
        }
    }
    public void removeResearchField(String field) {
        this.researchFields.remove(field);
    }
    public List<Applicant> getAssignedApplicants(){ return assignedApplicants;}

    public String getProfilePicture() {
        return profilePicture != null ? profilePicture : DEFAULT_PROFILE_PICTURE;
    }
    public void setProfilePicture(String profilePicture) {
        this.profilePicture = profilePicture != null ? profilePicture : DEFAULT_PROFILE_PICTURE;
    }
    public byte[] getUploadedProfilePicture() {
        return uploadedProfilePicture;
    }
    public void setUploadedProfilePicture(byte[] uploadedProfilePicture) {
        this.uploadedProfilePicture = uploadedProfilePicture;
    }
    public String getUploadedProfilePictureContentType() {
        return uploadedProfilePictureContentType;
    }
    public void setUploadedProfilePictureContentType(String uploadedProfilePictureContentType) {
        this.uploadedProfilePictureContentType = uploadedProfilePictureContentType;
    }
}
