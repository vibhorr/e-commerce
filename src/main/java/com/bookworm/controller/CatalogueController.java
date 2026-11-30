package com.bookworm.controller;

import com.bookworm.dto.Dtos.BookDetail;
import com.bookworm.dto.Dtos.BookSummary;
import com.bookworm.dto.Dtos.CategoryDto;
import com.bookworm.dto.Dtos.PageDto;
import com.bookworm.dto.Dtos.ReviewDto;
import com.bookworm.dto.Dtos.ReviewRequest;
import com.bookworm.entity.BookFormat;
import com.bookworm.service.CatalogueService;
import java.math.BigDecimal;
import java.util.List;
import javax.validation.Valid;
import javax.validation.constraints.Max;
import javax.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@Validated
public class CatalogueController {

    private final CatalogueService catalogueService;

    @GetMapping("/categories")
    public List<CategoryDto> categories() {
        return catalogueService.categories();
    }

    @GetMapping("/books")
    public PageDto<BookSummary> search(@RequestParam(required = false) String q,
                                       @RequestParam(required = false) Long categoryId,
                                       @RequestParam(required = false) String language,
                                       @RequestParam(required = false) BookFormat format,
                                       @RequestParam(required = false) BigDecimal minPrice,
                                       @RequestParam(required = false) BigDecimal maxPrice,
                                       @RequestParam(defaultValue = "relevance") String sort,
                                       @RequestParam(defaultValue = "0") @Min(0) int page,
                                       @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return catalogueService.search(q, categoryId, language, format, minPrice, maxPrice, sort, page, size);
    }

    @GetMapping("/books/recommended")
    public List<BookSummary> recommended(@AuthenticationPrincipal Long userId) {
        return catalogueService.recommended(userId);
    }

    @GetMapping("/books/bestsellers")
    public List<BookSummary> bestsellers() {
        return catalogueService.bestsellers();
    }

    @GetMapping("/books/new-launches")
    public List<BookSummary> newLaunches() {
        return catalogueService.newLaunches();
    }

    @GetMapping("/books/{bookId}")
    public BookDetail detail(@PathVariable Long bookId, @AuthenticationPrincipal Long userId) {
        return catalogueService.detail(bookId, userId);
    }

    @GetMapping("/books/{bookId}/related")
    public List<BookSummary> related(@PathVariable Long bookId) {
        return catalogueService.related(bookId);
    }

    @GetMapping("/books/{bookId}/reviews")
    public PageDto<ReviewDto> reviews(@PathVariable Long bookId,
                                      @RequestParam(defaultValue = "0") @Min(0) int page,
                                      @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return catalogueService.reviews(bookId, page, size);
    }

    @PostMapping("/books/{bookId}/reviews")
    @ResponseStatus(HttpStatus.CREATED)
    public ReviewDto addReview(@PathVariable Long bookId, @AuthenticationPrincipal Long userId,
                               @Valid @RequestBody ReviewRequest request) {
        return catalogueService.addReview(bookId, userId, request);
    }
}
