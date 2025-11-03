package pl.wiktor.servlet;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import pl.wiktor.model.User;
import pl.wiktor.repository.InMemoryUserRepository;
import pl.wiktor.repository.UserRepository;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

@WebServlet("/api/register")
public class RegisterServlet extends HttpServlet {
    private UserRepository userRepository;
    private ObjectMapper objectMapper;

    @Override
    public void init() throws ServletException {
        userRepository = InMemoryUserRepository.getInstance();
        objectMapper = new ObjectMapper();
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");

        try {
            // Parse request body
            User user = objectMapper.readValue(request.getReader(), User.class);

            // Validation
            Map<String, String> errors = validateUser(user);
            if (!errors.isEmpty()) {
                response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
                objectMapper.writeValue(response.getWriter(), Map.of("errors", errors));
                return;
            }

            // Check if username exists
            if (userRepository.existsByUsername(user.getUsername())) {
                response.setStatus(HttpServletResponse.SC_CONFLICT);
                objectMapper.writeValue(response.getWriter(),
                        Map.of("error", "Username already exists"));
                return;
            }

            // Check if email exists
            if (userRepository.existsByEmail(user.getEmail())) {
                response.setStatus(HttpServletResponse.SC_CONFLICT);
                objectMapper.writeValue(response.getWriter(),
                        Map.of("error", "Email already exists"));
                return;
            }

            // Save user
            User savedUser = userRepository.save(user);

            // Return success response (without password)
            Map<String, Object> responseBody = new HashMap<>();
            responseBody.put("id", savedUser.getId());
            responseBody.put("username", savedUser.getUsername());
            responseBody.put("email", savedUser.getEmail());
            responseBody.put("message", "User registered successfully");

            response.setStatus(HttpServletResponse.SC_CREATED);
            objectMapper.writeValue(response.getWriter(), responseBody);

        } catch (IOException e) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            objectMapper.writeValue(response.getWriter(),
                    Map.of("error", "Invalid JSON format"));
        } catch (Exception e) {
            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            objectMapper.writeValue(response.getWriter(),
                    Map.of("error", "Internal server error"));
        }
    }

    private Map<String, String> validateUser(User user) {
        Map<String, String> errors = new HashMap<>();

        if (user.getUsername() == null || user.getUsername().trim().isEmpty()) {
            errors.put("username", "Username is required");
        } else if (user.getUsername().length() < 3) {
            errors.put("username", "Username must be at least 3 characters");
        }

        if (user.getPassword() == null || user.getPassword().trim().isEmpty()) {
            errors.put("password", "Password is required");
        } else if (user.getPassword().length() < 6) {
            errors.put("password", "Password must be at least 6 characters");
        }

        if (user.getEmail() == null || user.getEmail().trim().isEmpty()) {
            errors.put("email", "Email is required");
        } else if (!user.getEmail().matches("^[A-Za-z0-9+_.-]+@(.+)$")) {
            errors.put("email", "Invalid email format");
        }

        return errors;
    }
}
