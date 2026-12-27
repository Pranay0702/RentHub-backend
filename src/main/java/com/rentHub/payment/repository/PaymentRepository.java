package com.rentHub.payment.repository;

import com.rentHub.payment.entity.Payment;
import com.rentHub.payment.entity.Payment.PaymentStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface PaymentRepository extends JpaRepository<Payment, UUID> {

    List<Payment> findByPayer_IdOrderByCreatedAtDesc(UUID payerId);

    List<Payment> findByBooking_Property_Landlord_IdOrderByCreatedAtDesc(UUID landlordId);

    List<Payment> findByBooking_IdAndPaymentStatus(UUID bookingId, PaymentStatus status);

    Optional<Payment> findFirstByBooking_IdAndMonthNumberOrderByCreatedAtDesc(UUID bookingId, Integer monthNumber);

    Optional<Payment> findFirstByTransactionReference(String transactionReference);

    Optional<Payment> findFirstByGatewayReference(String gatewayReference);

    /** Online payments the student started but nobody has heard the result of. */
    @Query("""
            SELECT p.id FROM Payment p
            WHERE p.paymentStatus = :status AND p.paymentMethod IN :methods AND p.createdAt BETWEEN :from AND :to
            """)
    List<UUID> findIdsStartedBetween(@Param("status") PaymentStatus status, @Param("methods") List<String> methods,
                                     @Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    @Query("SELECT p.booking.id FROM Payment p WHERE p.id = :id")
    Optional<UUID> findBookingIdById(@Param("id") UUID id);

    boolean existsByBooking_IdAndMonthNumberAndPaymentStatus(UUID bookingId, Integer monthNumber, PaymentStatus status);

    long countByBooking_IdAndPaymentStatus(UUID bookingId, PaymentStatus status);

    @Query("""
            SELECT COALESCE(SUM(p.amount), 0) FROM Payment p
            WHERE p.booking.property.landlord.id = :landlordId
              AND p.paymentStatus = :status
            """)
    BigDecimal totalForLandlord(@Param("landlordId") UUID landlordId, @Param("status") PaymentStatus status);
}
