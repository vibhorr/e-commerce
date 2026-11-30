package com.bookworm.repository;

import com.bookworm.entity.Book;
import com.bookworm.entity.Order;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OrderRepository extends JpaRepository<Order, Long> {

    Page<Order> findByUserIdOrderByPlacedAtDesc(Long userId, Pageable pageable);

    Optional<Order> findByIdAndUserId(Long id, Long userId);

    boolean existsByDeliveryAddressId(Long addressId);

    @Query("select distinct oi.book from OrderItem oi "
            + "where oi.order.user.id = :userId and oi.order.status <> com.bookworm.entity.OrderStatus.CANCELLED")
    List<Book> findPurchasedBooks(@Param("userId") Long userId);
}
