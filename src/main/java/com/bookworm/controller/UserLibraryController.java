package com.bookworm.controller;

import com.bookworm.dto.Dtos.AuthorDto;
import com.bookworm.dto.Dtos.BookSummary;
import com.bookworm.service.UserService;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Wishlist and writers. */
@RestController
@RequiredArgsConstructor
public class UserLibraryController {

    private final UserService userService;

    @GetMapping("/wishlist")
    public List<BookSummary> wishlist(@AuthenticationPrincipal Long userId) {
        return userService.wishlist(userId);
    }

    @PutMapping("/wishlist/{bookId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void addToWishlist(@AuthenticationPrincipal Long userId, @PathVariable Long bookId) {
        userService.addToWishlist(userId, bookId);
    }

    @DeleteMapping("/wishlist/{bookId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeFromWishlist(@AuthenticationPrincipal Long userId, @PathVariable Long bookId) {
        userService.removeFromWishlist(userId, bookId);
    }

    @GetMapping("/authors/{authorId}")
    public AuthorDto author(@PathVariable Long authorId, @AuthenticationPrincipal Long userId) {
        return userService.author(authorId, userId);
    }

    @PutMapping("/authors/{authorId}/follow")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void follow(@AuthenticationPrincipal Long userId, @PathVariable Long authorId) {
        userService.follow(userId, authorId);
    }

    @DeleteMapping("/authors/{authorId}/follow")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void unfollow(@AuthenticationPrincipal Long userId, @PathVariable Long authorId) {
        userService.unfollow(userId, authorId);
    }

    @GetMapping("/users/me/writers")
    public List<AuthorDto> myWriters(@AuthenticationPrincipal Long userId) {
        return userService.followedWriters(userId);
    }
}
