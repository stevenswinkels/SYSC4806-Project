package com.example.demo.services;

import com.example.demo.dto.ProfDTO;
import com.example.demo.model.Professor;
import com.example.demo.model.Role;
import com.example.demo.model.UserAccount;
import com.example.demo.repository.ProfessorRepository;
import com.example.demo.repository.UserAccountRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.transaction.annotation.Transactional;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;

@Service
public class ProfessorService {
    public record UploadedProfilePicture(byte[] bytes, String contentType) {}

    private static final Set<String> DEFAULT_PROFILE_PICTURES = Set.of(
            "/images/professors/default-1.svg",
            "/images/professors/default-2.svg",
            "/images/professors/default-3.svg",
            "/images/professors/default-4.svg"
    );
    private static final Set<String> ALLOWED_UPLOAD_TYPES = Set.of("image/png", "image/jpeg");
    private static final long MAX_UPLOAD_BYTES = 2 * 1024 * 1024;
    private static final int MAX_IMAGE_DIMENSION = 512;

    @Autowired
    private ProfessorRepository professorRepository;

    @Autowired
    private UserAccountRepository userAccountRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    public ProfDTO getProfessorById(Long id) {
        Professor prof = professorRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Invalid professor ID: " + id));
        return new ProfDTO(prof);
    }

    public void updateProfessorProfile(Long id, ProfDTO profDTO) {
        Professor prof = professorRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Invalid professor ID: " + id));

        prof.setName(profDTO.getName());
        prof.setEmail(profDTO.getEmail());
        prof.setResearchFields(profDTO.getResearchFields());
        if (profDTO.getProfilePicture() != null) {
            setDefaultProfilePicture(prof, profDTO.getProfilePicture());
        }

        professorRepository.save(prof);
    }

    public void updateProfessorProfile(Long id, ProfDTO profDTO, MultipartFile profileImage) {
        updateProfessorProfile(id, profDTO);

        if (profileImage == null || profileImage.isEmpty()) {
            return;
        }

        Professor prof = professorRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Invalid professor ID: " + id));

        validateProfileImage(profileImage);
        try {
            prof.setUploadedProfilePicture(profileImage.getBytes());
            prof.setUploadedProfilePictureContentType(profileImage.getContentType());
            prof.setProfilePicture(null);
            professorRepository.save(prof);
        } catch (IOException e) {
            throw new IllegalArgumentException("Could not read the uploaded profile picture.", e);
        }
    }

    public Optional<UploadedProfilePicture> getUploadedProfilePicture(Long id) {
        Professor professor = professorRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Invalid professor ID: " + id));
        if (professor.getUploadedProfilePicture() == null
                || professor.getUploadedProfilePictureContentType() == null) {
            return Optional.empty();
        }
        return Optional.of(new UploadedProfilePicture(
                professor.getUploadedProfilePicture(),
                professor.getUploadedProfilePictureContentType()));
    }

    private void setDefaultProfilePicture(Professor prof, String profilePicture) {
        if (!DEFAULT_PROFILE_PICTURES.contains(profilePicture)) {
            throw new IllegalArgumentException("Invalid default profile picture.");
        }
        prof.setProfilePicture(profilePicture);
        prof.setUploadedProfilePicture(null);
        prof.setUploadedProfilePictureContentType(null);
    }

    private void validateProfileImage(MultipartFile profileImage) {
        if (profileImage.getSize() > MAX_UPLOAD_BYTES) {
            throw new IllegalArgumentException("Profile pictures must be 2 MB or smaller.");
        }
        if (!ALLOWED_UPLOAD_TYPES.contains(profileImage.getContentType())) {
            throw new IllegalArgumentException("Profile pictures must be PNG or JPEG.");
        }

        try {
            BufferedImage image = ImageIO.read(profileImage.getInputStream());
            if (image == null) {
                throw new IllegalArgumentException("Profile picture is not a valid image.");
            }
            if (image.getWidth() > MAX_IMAGE_DIMENSION || image.getHeight() > MAX_IMAGE_DIMENSION) {
                throw new IllegalArgumentException("Profile pictures must not exceed 512 x 512 pixels.");
            }
        } catch (IOException e) {
            throw new IllegalArgumentException("Could not read the uploaded profile picture.", e);
        }
    }

    @Transactional
    public ProfDTO createProfessor(ProfDTO profDTO) {
        if (profDTO.getEmail() == null || profDTO.getEmail().isBlank()) {
            throw new IllegalArgumentException("Email is required.");
        }
        String password = profDTO.getInitialPassword();
        if (password == null || password.length() < 8) {
            throw new IllegalArgumentException("Password must be at least 8 characters.");
        }
        String loginEmail = profDTO.getEmail().trim().toLowerCase();
        if (userAccountRepository.findByEmail(loginEmail).isPresent()) {
            throw new IllegalArgumentException("An account with this email already exists.");
        }

        Professor prof = new Professor(
                profDTO.getName(),
                profDTO.getEmail(),
                profDTO.getResearchFields() != null ? new HashSet<>(profDTO.getResearchFields()) : new HashSet<>()
        );
        Professor saved = professorRepository.save(prof);

        userAccountRepository.save(
                new UserAccount(loginEmail, passwordEncoder.encode(password), Role.PROFESSOR, saved));
        return new ProfDTO(saved);
    }
}