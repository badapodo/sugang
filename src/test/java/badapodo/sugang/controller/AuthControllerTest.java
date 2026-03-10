package badapodo.sugang.controller;

import badapodo.sugang.controller.request.LoginRequest;
import badapodo.sugang.security.jwt.JwtFilter;
import badapodo.sugang.security.jwt.TokenDto;
import badapodo.sugang.service.AuthService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AuthController.class)
@AutoConfigureMockMvc(addFilters = false) // Ignore security filters for pure controller test
class AuthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private AuthService authService;

    @Test
    @DisplayName("Login Request Test")
    @WithMockUser
    void loginTest() throws Exception {
        // given
        LoginRequest request = new LoginRequest("test@test.com", "password123");
        TokenDto tokenDto = TokenDto.builder()
                .grantType(JwtFilter.BEARER_PREFIX.trim())
                .accessToken("mock-access-token")
                .accessTokenExpiresIn(1000L)
                .refreshToken("mock-refresh-token")
                .refreshTokenExpiresIn(1000L)
                .build();

        given(authService.login(any(LoginRequest.class))).willReturn(tokenDto);

        // when
        ResultActions resultActions = mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request))
                .with(csrf()));

        // then
        resultActions.andExpect(status().isOk())
                .andExpect(
                        header().string(JwtFilter.AUTHORIZATION_HEADER, JwtFilter.BEARER_PREFIX + "mock-access-token"))
                .andExpect(jsonPath("$.grantType").value("Bearer"))
                .andExpect(jsonPath("$.accessToken").value("mock-access-token"))
                .andExpect(jsonPath("$.refreshToken").value("mock-refresh-token"));
    }

    @Test
    @DisplayName("Logout Request Test")
    @WithMockUser
    void logoutTest() throws Exception {
        // when
        ResultActions resultActions = mockMvc.perform(post("/api/auth/logout")
                .header(JwtFilter.AUTHORIZATION_HEADER, JwtFilter.BEARER_PREFIX + "mock-access-token")
                .param("email", "test@test.com")
                .with(csrf()));

        // then
        resultActions.andExpect(status().isOk());
    }
}
