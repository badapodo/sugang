package badapodo.sugang.controller;

import badapodo.sugang.controller.request.EnrollmentRequest;
import badapodo.sugang.domain.Role;
import badapodo.sugang.security.CustomUserDetails;
import badapodo.sugang.service.EnrollmentService;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Collection;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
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
        // 1. 테스트용 권한(Authority) 생성
        Collection<? extends GrantedAuthority> authorities =
                List.of(new SimpleGrantedAuthority(Role.ROLE_USER.name()));

        // 2. 수정한 생성자에 맞게 CustomUserDetails 객체 생성 (memberId, email, authorities)
        CustomUserDetails userDetails = new CustomUserDetails(
                1L,
                "test@example.com",
                authorities
        );

        // 3. SecurityContext에 강제로 인증 정보(Authentication) 주입
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(userDetails, "", userDetails.getAuthorities())
        );

        EnrollmentRequest request = new EnrollmentRequest(10L);

        doNothing().when(enrollmentService).enroll(anyLong(), anyLong());

        // when & then
        mockMvc.perform(post("/api/enrollments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated());

        // 서비스 계층이 우리가 만든 Mock 유저의 ID(1L)와 강의 ID(10L)로 잘 호출되었는지 검증
        verify(enrollmentService).enroll(1L, 10L);
    }
}
