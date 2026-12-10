package com.example.demo.controller;

import com.example.demo.dto.ProfDTO;
import com.example.demo.repository.ApplicantRepository;
import com.example.demo.services.ProfessorAccess;
import com.example.demo.services.ProfessorService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Set;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;

@WebMvcTest(ProfessorProfileController.class)
@AutoConfigureMockMvc(addFilters = false)
class ProfessorProfileControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private ProfessorService professorService;

    @MockBean
    private ProfessorAccess professorAccess;

    @MockBean
    private ApplicantRepository applicantRepository;

    @Test
    void testShowCreateProfileForm() throws Exception {
        mockMvc.perform(get("/professor/create"))
                .andExpect(status().isOk())
                .andExpect(view().name("professor/create-profile"))
                .andExpect(model().attributeExists("professor"));
    }

    @Test
    void testCreateProfile() throws Exception {
        ProfDTO createdProf = new ProfDTO();
        createdProf.setId(2L);
        createdProf.setName("Dr. Taylor");
        createdProf.setEmail("taylor@univ.edu");
        createdProf.setResearchFields(Set.of("Compilers", "Programming Languages"));

        when(professorService.createProfessor(any(ProfDTO.class))).thenReturn(createdProf);

        mockMvc.perform(post("/professor/create")
                        .param("name", "Dr. Taylor")
                        .param("email", "taylor@univ.edu")
                        .param("researchFields", "Compilers", "Programming Languages"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/professor/2/profile/edit?created"));

        verify(professorService).createProfessor(any(ProfDTO.class));
    }

    @Test
    void testShowEditProfileForm() throws Exception {
        ProfDTO profDTO = new ProfDTO();
        profDTO.setId(1L);
        profDTO.setName("Dr. Smith");
        profDTO.setEmail("smith@univ.edu");
        profDTO.setResearchFields(Set.of("Distributed Systems", "Cloud Computing"));

        when(professorService.getProfessorById(1L)).thenReturn(profDTO);

        mockMvc.perform(get("/professor/1/profile/edit"))
                .andExpect(status().isOk())
                .andExpect(view().name("professor/edit-profile"))
                .andExpect(model().attributeExists("professor"));
    }

    @Test
    void testSubmitProfileForm() throws Exception {
        mockMvc.perform(post("/professor/1/profile/edit")
                        .param("id", "1")
                        .param("name", "Dr. Smith")
                        .param("email", "smith@univ.edu")
                        .param("researchFields", "Network Security", "Cryptography"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/professor/1/profile/edit?success"));

        verify(professorService).updateProfessorProfile(eq(1L), any(ProfDTO.class));
    }
    @Test
    void testCreateProfileShowsErrorWhenServiceRejects() throws Exception {
        when(professorService.createProfessor(any(ProfDTO.class)))
                .thenThrow(new IllegalArgumentException("An account with this email already exists."));

        mockMvc.perform(post("/professor/create")
                        .param("name", "Dr. Taylor")
                        .param("email", "taylor@univ.edu")
                        .param("initialPassword", "secret123"))
                .andExpect(status().isOk())
                .andExpect(view().name("professor/create-profile"))
                .andExpect(model().attribute("error", "An account with this email already exists."));
    }
}