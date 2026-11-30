package com.bookworm.service;

import com.bookworm.dto.Dtos.AuthorDto;
import com.bookworm.dto.Dtos.BookSummary;
import com.bookworm.dto.Dtos.GiftPointsDto;
import com.bookworm.dto.Dtos.UserDto;
import com.bookworm.entity.Author;
import com.bookworm.entity.Book;
import com.bookworm.entity.User;
import com.bookworm.repository.AuthorRepository;
import com.bookworm.repository.BookRepository;
import com.bookworm.repository.UserRepository;
import java.math.BigDecimal;
import java.util.List;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Profile, gift points, wishlist and followed writers. */
@Service
@RequiredArgsConstructor
@Transactional
public class UserService {

    private final UserRepository userRepository;
    private final BookRepository bookRepository;
    private final AuthorRepository authorRepository;
    private final Mapper mapper;

    @Transactional(readOnly = true)
    public UserDto me(Long userId) {
        return mapper.toDto(userRepository.getRequired(userId));
    }

    @Transactional(readOnly = true)
    public GiftPointsDto giftPoints(Long userId) {
        int balance = userRepository.getRequired(userId).getGiftPoints();
        return GiftPointsDto.builder().balance(balance).value(BigDecimal.valueOf(balance)).build();
    }

    @Transactional(readOnly = true)
    public List<BookSummary> wishlist(Long userId) {
        return userRepository.getRequired(userId).getWishlist().stream()
                .map(mapper::toSummary).collect(Collectors.toList());
    }

    public void addToWishlist(Long userId, Long bookId) {
        Book book = bookRepository.getRequired(bookId);
        userRepository.getRequired(userId).getWishlist().add(book);
    }

    public void removeFromWishlist(Long userId, Long bookId) {
        Book book = bookRepository.getRequired(bookId);
        userRepository.getRequired(userId).getWishlist().remove(book);
    }

    @Transactional(readOnly = true)
    public AuthorDto author(Long authorId, Long userId) {
        Author author = authorRepository.getRequired(authorId);
        boolean followed = userId != null && userRepository.getRequired(userId).getFollowedWriters().contains(author);
        return toDto(author, followed);
    }

    @Transactional(readOnly = true)
    public List<AuthorDto> followedWriters(Long userId) {
        return userRepository.getRequired(userId).getFollowedWriters().stream()
                .map(a -> toDto(a, true)).collect(Collectors.toList());
    }

    public void follow(Long userId, Long authorId) {
        Author author = authorRepository.getRequired(authorId);
        userRepository.getRequired(userId).getFollowedWriters().add(author);
    }

    public void unfollow(Long userId, Long authorId) {
        Author author = authorRepository.getRequired(authorId);
        userRepository.getRequired(userId).getFollowedWriters().remove(author);
    }

    private AuthorDto toDto(Author a, boolean followed) {
        return AuthorDto.builder().id(a.getId()).name(a.getName()).photoUrl(a.getPhotoUrl()).bio(a.getBio())
                .followed(followed)
                .books(a.getBooks().stream().map(mapper::toSummary).collect(Collectors.toList()))
                .build();
    }
}
