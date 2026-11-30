package com.bookworm.service;

import com.bookworm.dto.Dtos.BookDetail;
import com.bookworm.dto.Dtos.BookSummary;
import com.bookworm.dto.Dtos.CategoryDto;
import com.bookworm.dto.Dtos.PageDto;
import com.bookworm.dto.Dtos.ReviewDto;
import com.bookworm.dto.Dtos.ReviewRequest;
import com.bookworm.entity.Book;
import com.bookworm.entity.BookFormat;
import com.bookworm.entity.Category;
import com.bookworm.entity.Review;
import com.bookworm.repository.BookRepository;
import com.bookworm.repository.CategoryRepository;
import com.bookworm.repository.OrderRepository;
import com.bookworm.repository.ReviewRepository;
import com.bookworm.repository.UserRepository;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import javax.persistence.criteria.Join;
import javax.persistence.criteria.JoinType;
import javax.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CatalogueService {

    private final BookRepository bookRepository;
    private final CategoryRepository categoryRepository;
    private final ReviewRepository reviewRepository;
    private final OrderRepository orderRepository;
    private final UserRepository userRepository;
    private final Mapper mapper;

    public List<CategoryDto> categories() {
        return categoryRepository.findAll(Sort.by("name")).stream()
                .map(c -> CategoryDto.builder().id(c.getId()).name(c.getName()).build())
                .collect(Collectors.toList());
    }

    public PageDto<BookSummary> search(String q, Long categoryId, String language, BookFormat format,
                                       BigDecimal minPrice, BigDecimal maxPrice, String sort, int page, int size) {
        Specification<Book> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (q != null && !q.trim().isEmpty()) {
                String like = "%" + q.trim().toLowerCase(Locale.ROOT) + "%";
                Join<Object, Object> author = root.join("author", JoinType.LEFT);
                predicates.add(cb.or(cb.like(cb.lower(root.get("title")), like),
                        cb.like(cb.lower(author.get("name")), like)));
            }
            if (categoryId != null) {
                predicates.add(cb.equal(root.join("categories").get("id"), categoryId));
            }
            if (language != null && !language.trim().isEmpty()) {
                predicates.add(cb.equal(cb.lower(root.get("language")), language.trim().toLowerCase(Locale.ROOT)));
            }
            if (format != null) {
                predicates.add(cb.equal(root.get("format"), format));
            }
            if (minPrice != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("price"), minPrice));
            }
            if (maxPrice != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("price"), maxPrice));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
        Pageable pageable = PageRequest.of(page, size, sortFor(sort));
        Page<Book> result = bookRepository.findAll(spec, pageable);
        return PageDto.<BookSummary>builder()
                .content(result.getContent().stream().map(mapper::toSummary).collect(Collectors.toList()))
                .page(result.getNumber()).size(result.getSize())
                .totalElements(result.getTotalElements()).totalPages(result.getTotalPages())
                .build();
    }

    private Sort sortFor(String sort) {
        if (sort == null) {
            return Sort.by(Sort.Direction.DESC, "copiesSold");
        }
        switch (sort) {
            case "priceAsc":
                return Sort.by(Sort.Direction.ASC, "price");
            case "priceDesc":
                return Sort.by(Sort.Direction.DESC, "price");
            case "rating":
                return Sort.by(Sort.Direction.DESC, "averageRating");
            case "newest":
                return Sort.by(Sort.Direction.DESC, "launchDate");
            default:
                return Sort.by(Sort.Direction.DESC, "copiesSold");
        }
    }

    public List<BookSummary> bestsellers() {
        return toSummaries(bookRepository.findTop10ByOrderByCopiesSoldDesc());
    }

    public List<BookSummary> newLaunches() {
        return toSummaries(bookRepository.findTop10ByOrderByLaunchDateDesc());
    }

    /** Books from categories of the user's past purchases; falls back to bestsellers. */
    public List<BookSummary> recommended(Long userId) {
        List<Book> purchased = orderRepository.findPurchasedBooks(userId);
        if (purchased.isEmpty()) {
            return bestsellers();
        }
        Set<Long> categoryIds = new HashSet<>();
        Set<Long> purchasedIds = new HashSet<>();
        for (Book b : purchased) {
            purchasedIds.add(b.getId());
            for (Category c : b.getCategories()) {
                categoryIds.add(c.getId());
            }
        }
        List<Book> books = categoryIds.isEmpty() ? new ArrayList<>()
                : bookRepository.findByCategoriesExcluding(categoryIds, purchasedIds, PageRequest.of(0, 10));
        return books.isEmpty() ? bestsellers() : toSummaries(books);
    }

    public BookDetail detail(Long bookId, Long userId) {
        Book book = bookRepository.getRequired(bookId);
        boolean inWishlist = userId != null
                && userRepository.getRequired(userId).getWishlist().stream().anyMatch(b -> b.getId().equals(bookId));
        return mapper.toDetail(book, inWishlist);
    }

    public List<BookSummary> related(Long bookId) {
        Book book = bookRepository.getRequired(bookId);
        Set<Long> categoryIds = book.getCategories().stream().map(Category::getId).collect(Collectors.toSet());
        if (categoryIds.isEmpty()) {
            return new ArrayList<>();
        }
        Set<Long> exclude = new HashSet<>();
        exclude.add(bookId);
        return toSummaries(bookRepository.findByCategoriesExcluding(categoryIds, exclude, PageRequest.of(0, 5)));
    }

    public PageDto<ReviewDto> reviews(Long bookId, int page, int size) {
        bookRepository.getRequired(bookId);
        Page<Review> result = reviewRepository.findByBookIdOrderByCreatedAtDesc(bookId, PageRequest.of(page, size));
        return PageDto.<ReviewDto>builder()
                .content(result.getContent().stream().map(mapper::toDto).collect(Collectors.toList()))
                .page(result.getNumber()).size(result.getSize())
                .totalElements(result.getTotalElements()).totalPages(result.getTotalPages())
                .build();
    }

    @Transactional
    public ReviewDto addReview(Long bookId, Long userId, ReviewRequest request) {
        Book book = bookRepository.getRequired(bookId);
        Review review = new Review();
        review.setBook(book);
        review.setUser(userRepository.getRequired(userId));
        review.setRating(request.getRating());
        review.setComment(request.getComment());
        review.setCreatedAt(LocalDateTime.now());
        reviewRepository.saveAndFlush(review);
        Double average = reviewRepository.averageRating(bookId);
        book.setAverageRating(average == null ? 0 : Math.round(average * 10) / 10.0);
        return mapper.toDto(review);
    }

    private List<BookSummary> toSummaries(List<Book> books) {
        return books.stream().map(mapper::toSummary).collect(Collectors.toList());
    }
}
