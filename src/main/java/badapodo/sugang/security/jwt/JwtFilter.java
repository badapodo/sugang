package badapodo.sugang.security.jwt;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.util.ObjectUtils;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

@Slf4j
@RequiredArgsConstructor
public class JwtFilter extends OncePerRequestFilter {

    public static final String AUTHORIZATION_HEADER = "Authorization";
    public static final String BEARER_PREFIX = "Bearer ";

    private final JwtProvider jwtProvider;
    private final RedisTemplate<String, String> redisTemplate;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {

        // 1. Resolve token from Request Header
        String jwt = resolveToken(request);

        // 2. Validate token
        if (StringUtils.hasText(jwt) && jwtProvider.validateToken(jwt)) {
            // Check if token is in Redis (Whitelist)
            String storedToken = redisTemplate.opsForValue().get("AT:" + jwtProvider.getAuthentication(jwt).getName());

            // Temporarily disable Redis whitelist check for performance test
            // if (!ObjectUtils.isEmpty(storedToken) && storedToken.equals(jwt)) {
                Authentication authentication = jwtProvider.getAuthentication(jwt);
//                log.info("=== JWT Principal 검문 ===");
//                log.info("Type: " + (authentication.getPrincipal() != null ? authentication.getPrincipal().getClass().getName() : "null"));
//                log.info("Value: " + authentication.getPrincipal());

                SecurityContextHolder.getContext().setAuthentication(authentication);
            // } else {
            //     log.info("Token not found in Whitelist or user logged out.");
            // }
        }

        filterChain.doFilter(request, response);
    }

    // Extract token from Request Header
    private String resolveToken(HttpServletRequest request) {
        String bearerToken = request.getHeader(AUTHORIZATION_HEADER);
        if (StringUtils.hasText(bearerToken) && bearerToken.startsWith(BEARER_PREFIX)) {
            return bearerToken.substring(7);
        }
        return null;
    }
}
