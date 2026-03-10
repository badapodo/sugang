package badapodo.sugang.service;

import badapodo.sugang.controller.request.LoginRequest;
import badapodo.sugang.security.jwt.JwtProvider;
import badapodo.sugang.security.jwt.TokenDto;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.annotation.authentication.builders.AuthenticationManagerBuilder;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.ObjectUtils;

import java.util.concurrent.TimeUnit;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final AuthenticationManagerBuilder authenticationManagerBuilder;
    private final JwtProvider jwtProvider;
    private final RedisTemplate<String, String> redisTemplate;

    @Transactional
    public TokenDto login(LoginRequest request) {
        // 1. Create AuthenticationToken based on Login Email/PW
        UsernamePasswordAuthenticationToken authenticationToken = new UsernamePasswordAuthenticationToken(
                request.getEmail(), request.getPassword());

        // 2. Authenticate the user.
        // This process calls loadUserByUsername in CustomUserDetailsService.
        Authentication authentication = authenticationManagerBuilder.getObject().authenticate(authenticationToken);

        // 3. Generate Token based on the authentication result
        TokenDto tokenDto = jwtProvider.generateTokenDto(authentication);

        // 4. Save Refresh Token to Redis
        redisTemplate.opsForValue().set(
                "RT:" + authentication.getName(),
                tokenDto.getRefreshToken(),
                tokenDto.getRefreshTokenExpiresIn(),
                TimeUnit.MILLISECONDS);

        // 5. Save Access Token to Redis (Whitelist)
        redisTemplate.opsForValue().set(
                "AT:" + authentication.getName(),
                tokenDto.getAccessToken(),
                tokenDto.getAccessTokenExpiresIn(),
                TimeUnit.MILLISECONDS);

        return tokenDto;
    }

    @Transactional
    public void logout(String accessToken, String email) {
        // 1. Validate Access Token
        if (!jwtProvider.validateToken(accessToken)) {
            throw new IllegalArgumentException("Invalid Access Token.");
        }

        // 2. Get User Email from Access Token
        Authentication authentication = jwtProvider.getAuthentication(accessToken);

        // 3. Delete Refresh Token in Redis if exists
        if (redisTemplate.opsForValue().get("RT:" + authentication.getName()) != null) {
            redisTemplate.delete("RT:" + authentication.getName());
        }

        // 4. Delete Access Token from Redis Whitelist
        if (redisTemplate.opsForValue().get("AT:" + authentication.getName()) != null) {
            redisTemplate.delete("AT:" + authentication.getName());
        }
    }

    @Transactional
    public TokenDto reissue(String accessToken, String refreshToken) {
        // 1. Validate Refresh Token
        if (!jwtProvider.validateToken(refreshToken)) {
            throw new IllegalArgumentException("Invalid Refresh Token.");
        }

        // 2. Get User info from Access Token (even if expired, we need the info)
        Authentication authentication = jwtProvider.getAuthentication(accessToken);

        // 3. Get Refresh Token from Redis based on Use email
        String redisRefreshToken = redisTemplate.opsForValue().get("RT:" + authentication.getName());
        if (ObjectUtils.isEmpty(redisRefreshToken)) {
            throw new IllegalArgumentException("Logged out user.");
        }

        // 4. Compare both refresh tokens
        if (!redisRefreshToken.equals(refreshToken)) {
            throw new IllegalArgumentException("Refresh Token does not match.");
        }

        // 5. Generate new Token pair
        TokenDto tokenDto = jwtProvider.generateTokenDto(authentication);

        // 6. Update Refresh Token in Redis
        redisTemplate.opsForValue().set(
                "RT:" + authentication.getName(),
                tokenDto.getRefreshToken(),
                tokenDto.getRefreshTokenExpiresIn(),
                TimeUnit.MILLISECONDS);

        // 7. Update Access Token in Redis (Whitelist)
        redisTemplate.opsForValue().set(
                "AT:" + authentication.getName(),
                tokenDto.getAccessToken(),
                tokenDto.getAccessTokenExpiresIn(),
                TimeUnit.MILLISECONDS);

        return tokenDto;
    }
}
