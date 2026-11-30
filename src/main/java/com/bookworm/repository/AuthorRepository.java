package com.bookworm.repository;

import com.bookworm.entity.Author;
import com.bookworm.exception.ApiException;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AuthorRepository extends JpaRepository<Author, Long> {

    default Author getRequired(Long id) {
        return findById(id).orElseThrow(() -> ApiException.notFound("Author not found"));
    }
}
