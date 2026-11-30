package com.bookworm.repository;

import com.bookworm.entity.User;
import com.bookworm.exception.ApiException;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCase(String email);

    default User getRequired(Long id) {
        return findById(id).orElseThrow(() -> ApiException.unauthorized("User not found"));
    }
}
