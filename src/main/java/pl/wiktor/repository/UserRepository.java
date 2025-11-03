package pl.wiktor.repository;

import pl.wiktor.model.User;

public interface UserRepository {
    User save(User user);
    User findByUsername(String username);
    boolean existsByUsername(String username);
    boolean existsByEmail(String email);
}
