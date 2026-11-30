package com.bookworm.repository;

import com.bookworm.entity.Book;
import com.bookworm.exception.ApiException;
import java.util.Collection;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface BookRepository extends JpaRepository<Book, Long>, JpaSpecificationExecutor<Book> {

    List<Book> findTop10ByOrderByCopiesSoldDesc();

    List<Book> findTop10ByOrderByLaunchDateDesc();

    /** Callers must pass non-empty collections. */
    @Query("select distinct b from Book b join b.categories c "
            + "where c.id in :categoryIds and b.id not in :excludeIds order by b.copiesSold desc")
    List<Book> findByCategoriesExcluding(@Param("categoryIds") Collection<Long> categoryIds,
                                         @Param("excludeIds") Collection<Long> excludeIds,
                                         Pageable pageable);

    default Book getRequired(Long id) {
        return findById(id).orElseThrow(() -> ApiException.notFound("Book not found"));
    }
}
