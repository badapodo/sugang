package badapodo.sugang.controller;

import badapodo.sugang.controller.request.EnrollmentRequest;
import badapodo.sugang.domain.Member;
import badapodo.sugang.domain.Role;
import badapodo.sugang.security.CustomUserDetails;
import badapodo.sugang.security.jwt.JwtProvider;
import badapodo.sugang.service.EnrollmentService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class EnrollmentControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private EnrollmentService enrollmentService;

    @Test
    @DisplayName("수강신청 정상 동작 테스트")
    void enroll_success() throws Exception {
        // given
        Member member = Member.builder()
                .email("test@example.com")
                .password("password")
                .name("Test User")
                .role(Role.ROLE_USER)
                .build();
        // Since we cannot set ID directly through builder if not defined,
        // Mocking the CustomUserDetails
        CustomUserDetails userDetails = new CustomUserDetails(member) {
            @Override
            public Long getMemberId() {
                return 1L;
            }
        };

        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(userDetails, "", userDetails.getAuthorities()));

        EnrollmentRequest request = new EnrollmentRequest(10L);

        doNothing().when(enrollmentService).enroll(anyLong(), anyLong());

        // when & then
        mockMvc.perform(post("/api/enrollments")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated());

        verify(enrollmentService).enroll(1L, 10L);
    }
}
