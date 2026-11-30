package com.bookworm;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class BookwormFlowTest {

    @Autowired
    private MockMvc mvc;
    @Autowired
    private ObjectMapper json;
    @Autowired
    private CategoryRepository categories;
    @Autowired
    private PublisherRepository publishers;
    @Autowired
    private AuthorRepository authors;
    @Autowired
    private BookRepository books;
    @Autowired
    private CouponRepository coupons;

    private static Long minimalismId;
    private static Long pathId;

    @BeforeEach
    void seed() {
        if (books.count() > 0) {
            return;
        }
        Category selfHelp = categories.save(new Category("Self-help"));
        Publisher publisher = publishers.save(new Publisher("ABC Publishers"));
        minimalismId = book("Joy of Minimalism", "Daniel Reed", selfHelp, publisher, "149").getId();
        pathId = book("The Path to Success", "James Wright", selfHelp, publisher, "359").getId();
        coupons.save(new Coupon("SAVE100", new BigDecimal("100")));
    }

    private Book book(String title, String authorName, Category category, Publisher publisher, String price) {
        Author author = new Author();
        author.setName(authorName);
        author = authors.save(author);
        Book b = new Book();
        b.setTitle(title);
        b.setAuthor(author);
        b.setPublisher(publisher);
        b.getCategories().add(category);
        b.setFormat(BookFormat.PAPERBACK);
        b.setLanguage("English");
        b.setPrice(new BigDecimal(price));
        b.setLaunchDate(LocalDate.now());
        b.getGenres().add("Self Help");
        return books.save(b);
    }

    private JsonNode body(org.springframework.test.web.servlet.ResultActions r) throws Exception {
        return json.readTree(r.andReturn().getResponse().getContentAsString());
    }

    private String register(String email) throws Exception {
        mvc.perform(post("/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content("{\"firstName\":\"Test\",\"lastName\":\"User\",\"email\":\"" + email
                        + "\",\"password\":\"password123\"}"))
                .andExpect(status().isCreated());
        JsonNode token = body(mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"password\":\"password123\"}"))
                .andExpect(status().isOk()));
        return "Bearer " + token.get("accessToken").asText();
    }

    private static final String ADDRESS = "{\"firstName\":\"Test\",\"lastName\":\"User\",\"addressLine\":\"1 Main St\","
            + "\"email\":\"t@example.com\",\"city\":\"Pune\",\"pin\":\"411001\",\"phone\":\"+919999999999\","
            + "\"state\":\"MH\",\"country\":\"India\",\"saved\":true}";

    private void addToCart(String auth, Long bookId, int qty) throws Exception {
        mvc.perform(post("/cart/items").header("Authorization", auth).contentType(MediaType.APPLICATION_JSON)
                .content("{\"bookId\":" + bookId + ",\"quantity\":" + qty + "}")).andExpect(status().isOk());
    }

    @Test
    void protectedEndpointsRequireToken() throws Exception {
        mvc.perform(get("/cart")).andExpect(status().isUnauthorized());
        mvc.perform(get("/categories")).andExpect(status().isOk());
    }

    @Test
    void duplicateRegistrationAndBadLogin() throws Exception {
        register("dup@example.com");
        mvc.perform(post("/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content("{\"firstName\":\"A\",\"lastName\":\"B\",\"email\":\"dup@example.com\","
                        + "\"password\":\"password123\"}")).andExpect(status().isConflict());
        mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"dup@example.com\",\"password\":\"wrong-password\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void browseAndSearch() throws Exception {
        mvc.perform(get("/books").param("q", "daniel")).andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].title").value("Joy of Minimalism"));
        mvc.perform(get("/books").param("minPrice", "200")).andExpect(jsonPath("$.content", hasSize(1)));
        mvc.perform(get("/books/{id}", minimalismId)).andExpect(status().isOk())
                .andExpect(jsonPath("$.publisher.name").value("ABC Publishers"));
        mvc.perform(get("/books/{id}/related", minimalismId)).andExpect(jsonPath("$", hasSize(1)));
        mvc.perform(get("/books/999999")).andExpect(status().isNotFound());
    }

    @Test
    void fullPurchaseCancelAndBuyAgain() throws Exception {
        String auth = register("buyer@example.com");

        // Cart: 149 + 359 = 508, tax 12% = 60.96, minus SAVE100 coupon
        addToCart(auth, minimalismId, 1);
        addToCart(auth, pathId, 1);
        mvc.perform(put("/cart/coupon").header("Authorization", auth).contentType(MediaType.APPLICATION_JSON)
                .content("{\"code\":\"save100\"}")).andExpect(status().isOk())
                .andExpect(jsonPath("$.totals.subtotal").value(508.00))
                .andExpect(jsonPath("$.totals.tax").value(60.96))
                .andExpect(jsonPath("$.totals.couponDiscount").value(100.00))
                .andExpect(jsonPath("$.totals.totalAmount").value(468.96));
        mvc.perform(put("/cart/coupon").header("Authorization", auth).contentType(MediaType.APPLICATION_JSON)
                .content("{\"code\":\"NOPE\"}")).andExpect(status().isBadRequest());

        // Order with a new address, redeeming the 100 welcome gift points
        JsonNode order = body(mvc.perform(post("/orders").header("Authorization", auth)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"address\":" + ADDRESS + ",\"redeemGiftPoints\":true}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING_PAYMENT"))
                .andExpect(jsonPath("$.totals.giftPointsDiscount").value(100.00))
                .andExpect(jsonPath("$.totals.totalAmount").value(368.96)));
        long orderId = order.get("id").asLong();

        // Payment fails for an invalid card, then succeeds
        mvc.perform(post("/orders/{id}/payments", orderId).header("Authorization", auth)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"method\":\"CREDIT_CARD\",\"card\":{\"number\":\"1234\",\"nameOnCard\":\"T U\","
                        + "\"cvv\":\"123\",\"expiry\":\"01/2099\"}}"))
                .andExpect(status().isPaymentRequired())
                .andExpect(jsonPath("$.status").value("FAILED"));
        mvc.perform(post("/orders/{id}/payments", orderId).header("Authorization", auth)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"method\":\"CREDIT_CARD\",\"card\":{\"number\":\"4111-1111-1111-1111\","
                        + "\"nameOnCard\":\"T U\",\"cvv\":\"123\",\"expiry\":\"01/2099\"}}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("SUCCESS"))
                .andExpect(jsonPath("$.amount").value(368.96))
                .andExpect(jsonPath("$.cardLast4").value("1111"))
                .andExpect(jsonPath("$.message").value("Your purchase is successful"));

        // Confirmation, cleared cart, gift points deducted, card data never returned
        mvc.perform(get("/orders/{id}", orderId).header("Authorization", auth))
                .andExpect(jsonPath("$.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.items", hasSize(2)));
        mvc.perform(get("/cart").header("Authorization", auth)).andExpect(jsonPath("$.items", hasSize(0)));
        mvc.perform(get("/users/me/gift-points").header("Authorization", auth))
                .andExpect(jsonPath("$.balance").value(0));
        mvc.perform(get("/orders/{id}/payments", orderId).header("Authorization", auth))
                .andExpect(jsonPath("$.number").doesNotExist()).andExpect(jsonPath("$.cvv").doesNotExist());

        // Cannot pay twice
        mvc.perform(post("/orders/{id}/payments", orderId).header("Authorization", auth)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"method\":\"UPI\",\"upiId\":\"a@b\"}")).andExpect(status().isConflict());

        // Another user cannot see the order
        String other = register("other@example.com");
        mvc.perform(get("/orders/{id}", orderId).header("Authorization", other)).andExpect(status().isNotFound());

        // Buy again, then cancel within 48 hours (points refunded)
        mvc.perform(post("/orders/{id}/buy-again", orderId).header("Authorization", auth))
                .andExpect(status().isOk()).andExpect(jsonPath("$.items", hasSize(2)));
        mvc.perform(post("/orders/{id}/cancel", orderId).header("Authorization", auth))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("CANCELLED"));
        mvc.perform(post("/orders/{id}/cancel", orderId).header("Authorization", auth))
                .andExpect(status().isConflict());
        mvc.perform(get("/users/me/gift-points").header("Authorization", auth))
                .andExpect(jsonPath("$.balance").value(100));
        mvc.perform(get("/orders").header("Authorization", auth))
                .andExpect(jsonPath("$.content", hasSize(1)));
    }

    @Test
    void reviewsWishlistAndWriters() throws Exception {
        String auth = register("reader@example.com");
        mvc.perform(post("/books/{id}/reviews", minimalismId).header("Authorization", auth)
                .contentType(MediaType.APPLICATION_JSON).content("{\"rating\":5,\"comment\":\"Great\"}"))
                .andExpect(status().isCreated());
        mvc.perform(post("/books/{id}/reviews", minimalismId).header("Authorization", auth)
                .contentType(MediaType.APPLICATION_JSON).content("{\"rating\":9}"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/books/{id}", minimalismId)).andExpect(jsonPath("$.averageRating").value(5.0));
        mvc.perform(get("/books/{id}/reviews", minimalismId)).andExpect(jsonPath("$.content", hasSize(1)));

        mvc.perform(put("/wishlist/{id}", pathId).header("Authorization", auth)).andExpect(status().isNoContent());
        mvc.perform(get("/wishlist").header("Authorization", auth)).andExpect(jsonPath("$", hasSize(1)));
        mvc.perform(get("/books/{id}", pathId).header("Authorization", auth))
                .andExpect(jsonPath("$.inWishlist").value(true));
        mvc.perform(delete("/wishlist/{id}", pathId).header("Authorization", auth))
                .andExpect(status().isNoContent());

        Long authorId = body(mvc.perform(get("/books/{id}", minimalismId))).get("author").get("id").asLong();
        mvc.perform(put("/authors/{id}/follow", authorId).header("Authorization", auth))
                .andExpect(status().isNoContent());
        mvc.perform(get("/users/me/writers").header("Authorization", auth))
                .andExpect(jsonPath("$", hasSize(1)));
    }

    @Test
    void addressCrudAndValidation() throws Exception {
        String auth = register("addr@example.com");
        JsonNode created = body(mvc.perform(post("/addresses").header("Authorization", auth)
                .contentType(MediaType.APPLICATION_JSON).content(ADDRESS)).andExpect(status().isCreated()));
        mvc.perform(get("/addresses").header("Authorization", auth)).andExpect(jsonPath("$", hasSize(1)));
        mvc.perform(post("/addresses").header("Authorization", auth).contentType(MediaType.APPLICATION_JSON)
                .content("{}")).andExpect(status().isBadRequest());
        mvc.perform(delete("/addresses/{id}", created.get("id").asLong()).header("Authorization", auth))
                .andExpect(status().isNoContent());
        mvc.perform(get("/addresses").header("Authorization", auth))
                .andExpect(jsonPath("$", hasSize(0)));
    }
}
