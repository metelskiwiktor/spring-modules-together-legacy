package pl.wiktor.filter;

import com.fasterxml.jackson.databind.ObjectMapper;
import pl.wiktor.security.JwtUtil;

import javax.servlet.*;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Map;

public class AuthFilter implements Filter {
    private ObjectMapper objectMapper;

    @Override
    public void init(FilterConfig filterConfig) throws ServletException {
        objectMapper = new ObjectMapper();
    }

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {

        HttpServletRequest httpRequest = (HttpServletRequest) request;
        HttpServletResponse httpResponse = (HttpServletResponse) response;

        httpResponse.setContentType("application/json");
        httpResponse.setCharacterEncoding("UTF-8");

        try {
            // Get Authorization header
            String authHeader = httpRequest.getHeader("Authorization");

            if (authHeader == null || !authHeader.startsWith("Bearer ")) {
                httpResponse.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                objectMapper.writeValue(httpResponse.getWriter(),
                        Map.of("error", "Missing or invalid Authorization header"));
                return;
            }

            // Extract token
            String token = authHeader.substring(7); // Remove "Bearer " prefix

            // Validate token
            if (!JwtUtil.validateToken(token)) {
                httpResponse.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                objectMapper.writeValue(httpResponse.getWriter(),
                        Map.of("error", "Invalid or expired token"));
                return;
            }

            // Check if token is expired
            if (JwtUtil.isTokenExpired(token)) {
                httpResponse.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                objectMapper.writeValue(httpResponse.getWriter(),
                        Map.of("error", "Token has expired"));
                return;
            }

            // Extract username and add to request attributes
            String username = JwtUtil.getUsernameFromToken(token);
            httpRequest.setAttribute("username", username);

            // Continue the filter chain
            chain.doFilter(request, response);

        } catch (Exception e) {
            httpResponse.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            objectMapper.writeValue(httpResponse.getWriter(),
                    Map.of("error", "Authentication failed: " + e.getMessage()));
        }
    }

    @Override
    public void destroy() {
        // Cleanup if needed
    }
}
