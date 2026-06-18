package badapodo.sugang.service;

import badapodo.sugang.controller.request.LoginRequest;
import badapodo.sugang.security.jwt.JwtProvider;
import badapodo.sugang.security.jwt.TokenDto;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.annotation.authentication.builders.AuthenticationManagerBuilder;
import org.springframework.security.core.Authentication;

import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @InjectMocks
    private AuthService authService;

    @Mock
    private AuthenticationManagerBuilder authenticationManagerBuilder;

    @Mock
    private JwtProvider jwtProvider;

    @Mock
    private RedisTemplate<String, String> redisTemplate;

    @Mock
    private ValueOperations<String, String> valueOperations;

    @Test
    @DisplayName("Login Success Test")
    void loginSuccess() {
        // given
        LoginRequest request = new LoginRequest("test@test.com", "password");
        Authentication authentication = mock(Authentication.class);
        TokenDto tokenDto = TokenDto.builder()
                .grantType("Bearer")
                .accessToken("accessToken")
                .accessTokenExpiresIn(1000L)
                .refreshToken("refreshToken")
                .refreshTokenExpiresIn(1000L)
                .build();

        // mock AuthenticationManagerBuilder
        org.springframework.security.authentication.AuthenticationManager authenticationManager = mock(
                org.springframework.security.authentication.AuthenticationManager.class);
        given(authenticationManagerBuilder.getObject()).willReturn(authenticationManager);
        given(authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class)))
                .willReturn(authentication);

        given(authentication.getName()).willReturn("test@test.com");
        given(jwtProvider.generateTokenDto(authentication)).willReturn(tokenDto);
        given(redisTemplate.opsForValue()).willReturn(valueOperations);

        // when
        TokenDto result = authService.login(request);

        // then
        assertThat(result.getAccessToken()).isEqualTo("accessToken");
        assertThat(result.getRefreshToken()).isEqualTo("refreshToken");

        verify(valueOperations, times(1)).set(
                eq("RT:test@test.com"),
                eq("refreshToken"),
                anyLong(),
                eq(TimeUnit.MILLISECONDS));

        verify(valueOperations, times(1)).set(
                eq("AT:test@test.com"),
                eq("accessToken"),
                anyLong(),
                eq(TimeUnit.MILLISECONDS));
    }

    @Test
    @DisplayName("Logout Success Test")
    void logoutSuccess() {
        // given
        String accessToken = "accessToken";
        String email = "test@test.com";
        Authentication authentication = mock(Authentication.class);

        given(jwtProvider.validateToken(accessToken)).willReturn(true);
        given(jwtProvider.getAuthentication(accessToken)).willReturn(authentication);
        given(authentication.getName()).willReturn(email);
        given(redisTemplate.opsForValue()).willReturn(valueOperations);
        given(valueOperations.get("RT:" + email)).willReturn("refreshToken");
        given(valueOperations.get("AT:" + email)).willReturn("accessToken");

        // when
        authService.logout(accessToken, email);

        // then
        verify(redisTemplate, times(1)).delete("RT:" + email);
        verify(redisTemplate, times(1)).delete("AT:" + email);
    }

    @Test
    @DisplayName("Concurrent Login Eviction Test (New login overwrites previous tokens)")
    void loginSuccess_concurrentLoginEviction() {
        // given
        LoginRequest request = new LoginRequest("test@test.com", "password");
        Authentication authentication = mock(Authentication.class);

        // Mock new tokens generated for the new login
        TokenDto newTokenDto = TokenDto.builder()
                .grantType("Bearer")
                .accessToken("newAccessToken")
                .accessTokenExpiresIn(1000L)
                .refreshToken("newRefreshToken")
                .refreshTokenExpiresIn(1000L)
                .build();

        // mock AuthenticationManagerBuilder
        org.springframework.security.authentication.AuthenticationManager authenticationManager = mock(
                org.springframework.security.authentication.AuthenticationManager.class);
        given(authenticationManagerBuilder.getObject()).willReturn(authenticationManager);
        given(authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class)))
                .willReturn(authentication);

        given(authentication.getName()).willReturn("test@test.com");
        given(jwtProvider.generateTokenDto(authentication)).willReturn(newTokenDto);
        given(redisTemplate.opsForValue()).willReturn(valueOperations);

        // when
        TokenDto result = authService.login(request);

        // then
        assertThat(result.getAccessToken()).isEqualTo("newAccessToken");
        assertThat(result.getRefreshToken()).isEqualTo("newRefreshToken");

        // Verify that the new tokens are written to Redis, effectively overwriting
        // any existing tokens for "test@test.com" because they use the same Redis keys
        // ("RT:email" and "AT:email").
        verify(valueOperations, times(1)).set(
                eq("RT:test@test.com"),
                eq("newRefreshToken"),
                anyLong(),
                eq(TimeUnit.MILLISECONDS));

        verify(valueOperations, times(1)).set(
                eq("AT:test@test.com"),
                eq("newAccessToken"),
                anyLong(),
                eq(TimeUnit.MILLISECONDS));
    }
}
