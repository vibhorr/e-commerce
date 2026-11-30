package com.bookworm.config;

import com.bookworm.entity.Author;
import com.bookworm.entity.Book;
import com.bookworm.entity.BookFormat;
import com.bookworm.entity.Category;
import com.bookworm.entity.Coupon;
import com.bookworm.entity.Publisher;
import com.bookworm.repository.AuthorRepository;
import com.bookworm.repository.BookRepository;
import com.bookworm.repository.CategoryRepository;
import com.bookworm.repository.CouponRepository;
import com.bookworm.repository.PublisherRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Seeds the catalogue shown in the wireframes on first start (skipped when books already exist). */
@Component
@Profile("!test")
@RequiredArgsConstructor
public class DataSeeder implements CommandLineRunner {

    private static final String[] CATEGORIES = {
        "Romance", "Mystery", "Science Fiction", "Fantasy", "Historical", "Biography", "Self-help", "Memoir",
        "Travel", "Cooking", "Children's", "Young Adult", "Comics & Graphic Novels", "Poetry", "Drama",
        "Science", "Philosophy", "Religion", "Language Learning"
    };

    private final CategoryRepository categoryRepository;
    private final PublisherRepository publisherRepository;
    private final AuthorRepository authorRepository;
    private final BookRepository bookRepository;
    private final CouponRepository couponRepository;

    @Override
    @Transactional
    public void run(String... args) {
        if (bookRepository.count() > 0) {
            return;
        }
        Map<String, Category> categories = new LinkedHashMap<>();
        for (String name : CATEGORIES) {
            categories.put(name, categoryRepository.save(new Category(name)));
        }
        Publisher abc = publisherRepository.save(new Publisher("ABC Publishers"));

        // title, author, category, format, genres, price, copies sold, days since launch
        add("The Art of Focus", "Arjun Patel", abc, categories.get("Self-help"), BookFormat.PAPERBACK,
                "Practical guide to mastering focus & boosting productivity every day.", "399", 820, 200,
                "Non-fiction", "Self Help");
        add("The Art of Learning", "Raj Patel", abc, categories.get("Self-help"), BookFormat.PAPERBACK,
                "Master the mindset and methods for effective lifelong learning.", "259", 640, 180,
                "Non-fiction", "Self Help");
        add("The Path to Success", "James Wright", abc, categories.get("Self-help"), BookFormat.PAPERBACK,
                "A practical guide to achieving goals with clarity and confidence.", "359", 910, 150,
                "Non-fiction", "Self Help");
        add("The Midnight Hour", "James Adams", abc, categories.get("Mystery"), BookFormat.PAPERBACK,
                "Haunting tale of a man's journey & the shadows of a forgotten past.", "299", 1500, 90,
                "Fiction", "Thriller", "Horror");
        add("Beneath the Stars", "Jessica Martin", abc, categories.get("Romance"), BookFormat.HARDCOVER,
                "A heartwarming tale, where two souls discover who you need.", "499", 1320, 80,
                "Fiction", "Love", "Drama");
        add("The Final Frontier", "Laura Mitchell", abc, categories.get("Science Fiction"), BookFormat.PAPERBACK,
                "A mission to space secrets to courage, friendship and hope.", "359", 1210, 60,
                "Fiction", "Thriller");
        Book minimalism = add("Joy of Minimalism", "Daniel Reed", abc, categories.get("Self-help"),
                BookFormat.PAPERBACK, "Declutter your life to uncover peace, clarity, and joy.", "149", 145, 20,
                "Non-fiction", "Self Help");
        minimalism.setBackCoverUrl("/covers/joy-of-minimalism-back.png");
        minimalism.getAuthor().setBio("Daniel Reed is a writer, minimalist, and productivity coach based in San "
                + "Francisco. With a passion for intentional living, Daniel has dedicated his career to helping "
                + "individuals simplify their lives. He is the author of The Joy of Minimalism.");
        add("The Vanishing House", "Clara Nelson", abc, categories.get("Mystery"), BookFormat.EBOOK,
                "A chilling mystery within a house that disappears.", "99", 75, 10, "Fiction", "Horror");
        add("The Lost Kitten", "Emily Parker", abc, categories.get("Children's"), BookFormat.HARDCOVER,
                "A story of courage, friendship, and feline adventure.", "339", 210, 5,
                "Fiction", "Children");

        couponRepository.save(new Coupon("SAVE100", new BigDecimal("100")));
    }

    private Book add(String title, String authorName, Publisher publisher, Category category, BookFormat format,
                     String description, String price, int copiesSold, int daysSinceLaunch, String... genres) {
        Author author = authorRepository.findAll().stream()
                .filter(a -> a.getName().equals(authorName)).findFirst().orElseGet(() -> {
                    Author created = new Author();
                    created.setName(authorName);
                    created.setBio(authorName + " is an author published by " + publisher.getName() + ".");
                    return authorRepository.save(created);
                });
        Book book = new Book();
        book.setTitle(title);
        book.setAuthor(author);
        book.setPublisher(publisher);
        book.getCategories().add(category);
        book.setFormat(format);
        book.setLanguage("English");
        book.setDescription(description);
        book.setPrice(new BigDecimal(price));
        book.setCopiesSold(copiesSold);
        book.setLaunchDate(LocalDate.now().minusDays(daysSinceLaunch));
        book.getGenres().addAll(Arrays.asList(genres));
        return bookRepository.save(book);
    }
}
