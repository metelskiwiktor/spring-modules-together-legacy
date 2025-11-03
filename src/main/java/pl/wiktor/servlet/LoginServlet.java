package pl.wiktor.servlet;

import com.fasterxml.jackson.databind.ObjectMapper;
import pl.wiktor.model.User;
import pl.wiktor.repository.H2UserRepository;
import pl.wiktor.repository.UserRepository;
import pl.wiktor.security.JwtUtil;
import pl.wiktor.security.PasswordUtil;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Map;

public class LoginServlet extends HttpServlet {
    private UserRepository userRepository;
    private ObjectMapper objectMapper;

    @Override
    public void init() throws ServletException {
        userRepository = H2UserRepository.getInstance();
        objectMapper = new ObjectMapper();
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");

        try {
            // Parse login request
            Map<String, String> loginRequest = objectMapper.readValue(request.getReader(), Map.class);
            String username = loginRequest.get("username");
            String password = loginRequest.get("password");

            // Validation
            if (username == null || username.trim().isEmpty() ||
                password == null || password.trim().isEmpty()) {
                response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
                objectMapper.writeValue(response.getWriter(),
                        Map.of("error", "Username and password are required"));
                return;
            }

            // Find user
            User user = userRepository.findByUsername(username);
            if (user == null) {
                response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                objectMapper.writeValue(response.getWriter(),
                        Map.of("error", "Invalid username or password"));
                return;
            }

            // Check password
            if (!PasswordUtil.checkPassword(password, user.getPassword())) {
                response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                objectMapper.writeValue(response.getWriter(),
                        Map.of("error", "Invalid username or password"));
                return;
            }

            // Generate JWT token
            String token = JwtUtil.generateToken(username);

            // Return success response with token
            response.setStatus(HttpServletResponse.SC_OK);
            objectMapper.writeValue(response.getWriter(),
                    Map.of(
                            "token", token,
                            "username", username,
                            "message", "Login successful"
                    ));

        } catch (IOException e) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            objectMapper.writeValue(response.getWriter(),
                    Map.of("error", "Invalid request format"));
        } catch (Exception e) {
            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            objectMapper.writeValue(response.getWriter(),
                    Map.of("error", "Internal server error"));
        }
    }
}
