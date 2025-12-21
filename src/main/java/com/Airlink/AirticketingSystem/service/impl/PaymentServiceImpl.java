package com.Airlink.AirticketingSystem.service.impl;

import java.time.LocalDateTime;
import java.util.UUID;

import org.modelmapper.ModelMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.Airlink.AirticketingSystem.dto.PaymentResponseDTO;
import com.Airlink.AirticketingSystem.exception.BadRequestException;
import com.Airlink.AirticketingSystem.exception.ResourceNotFoundException;
import com.Airlink.AirticketingSystem.model.Booking;
import com.Airlink.AirticketingSystem.model.Payment;
import com.Airlink.AirticketingSystem.model.enums.BookingStatus;
import com.Airlink.AirticketingSystem.model.enums.PaymentMethod;
import com.Airlink.AirticketingSystem.model.enums.PaymentStatus;
import com.Airlink.AirticketingSystem.repository.BookingRepository;
import com.Airlink.AirticketingSystem.repository.PaymentRepository;
import com.Airlink.AirticketingSystem.service.PaymentService;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

@Service
@Transactional
public class PaymentServiceImpl implements PaymentService {

    @Autowired
    private PaymentRepository paymentRepository;

    @Autowired
    private BookingRepository bookingRepository;

    @Autowired
    private ModelMapper modelMapper;

    @PersistenceContext
    private EntityManager entityManager;

    @Override
    @Transactional
    public PaymentResponseDTO createPayment(Long bookingId, Double amount, PaymentMethod method, PaymentStatus status) {
        // Verify booking exists (this will throw if not found)
        if (!bookingRepository.existsById(bookingId)) {
            throw new ResourceNotFoundException("Booking", bookingId);
        }

        // Check if payment already exists for this booking
        if (paymentRepository.existsByBooking_Id(bookingId)) {
            throw new BadRequestException("Payment already exists for this booking. Use update instead.");
        }

        // Generate unique payment reference
        String paymentReference = generateUniquePaymentReference();
        LocalDateTime paymentDate = LocalDateTime.now();

        // Use native SQL to insert payment without loading booking entity
        // This completely avoids Hibernate cascade issues
        entityManager.createNativeQuery(
                "INSERT INTO payments (booking_id, amount, method, status, payment_reference, payment_date) " +
                        "VALUES (:bookingId, :amount, :method, :status, :paymentReference, :paymentDate)")
                .setParameter("bookingId", bookingId)
                .setParameter("amount", amount)
                .setParameter("method", method.name())
                .setParameter("status", status.name())
                .setParameter("paymentReference", paymentReference)
                .setParameter("paymentDate", paymentDate)
                .executeUpdate();

        // Flush to ensure the insert is committed
        entityManager.flush();

        // Retrieve the created payment by reference
        Payment savedPayment = paymentRepository.findByPaymentReference(paymentReference)
                .orElseThrow(() -> new RuntimeException("Failed to retrieve created payment"));

        // Update booking status if payment is completed
        if (status == PaymentStatus.COMPLETED) {
            Booking bookingToUpdate = bookingRepository.findById(bookingId)
                    .orElseThrow(() -> new ResourceNotFoundException("Booking", bookingId));
            bookingToUpdate.setStatus(BookingStatus.CONFIRMED);
            bookingRepository.saveAndFlush(bookingToUpdate);
        }

        return convertToDTO(savedPayment);
    }

    @Override
    @Transactional(readOnly = true)
    public PaymentResponseDTO getPaymentById(Long id) {
        Payment payment = paymentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Payment", id));
        return convertToDTO(payment);
    }

    @Override
    @Transactional(readOnly = true)
    public PaymentResponseDTO getPaymentByReference(String reference) {
        Payment payment = paymentRepository.findByPaymentReference(reference)
                .orElseThrow(() -> new ResourceNotFoundException("Payment with reference: " + reference));
        return convertToDTO(payment);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<PaymentResponseDTO> getAllPayments(Pageable pageable) {
        return paymentRepository.findAll(pageable)
                .map(this::convertToDTO);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<PaymentResponseDTO> getPaymentsByStatus(PaymentStatus status, Pageable pageable) {
        return paymentRepository.findAllByStatus(status, pageable)
                .map(this::convertToDTO);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<PaymentResponseDTO> getPaymentsByBooking(Long bookingId, Pageable pageable) {
        return paymentRepository.findAllByBooking_Id(bookingId, pageable)
                .map(this::convertToDTO);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<PaymentResponseDTO> getPaymentsByUser(Long userId, Pageable pageable) {
        return paymentRepository.findByBooking_User_Id(userId, pageable)
                .map(this::convertToDTO);
    }

    @Override
    @Transactional
    public PaymentResponseDTO updatePaymentStatus(Long id, PaymentStatus newStatus) {
        // Get the payment with its booking using a fresh database query
        Payment payment = paymentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Payment", id));

        // Get the current status before updating
        PaymentStatus oldStatus = payment.getStatus();

        // If status is not changing, just return the current payment
        if (newStatus == oldStatus) {
            return convertToDTO(payment);
        }

        // Update the status
        payment.setStatus(newStatus);

        // If the payment is being marked as COMPLETED
        if (newStatus == PaymentStatus.COMPLETED) {
            // Get the booking with its relationships
            Booking booking = bookingRepository.findById(payment.getBooking().getId())
                    .orElseThrow(() -> new ResourceNotFoundException("Booking", payment.getBooking().getId()));

            // Update the booking status
            booking.setStatus(BookingStatus.CONFIRMED);

            // Ensure the booking's payment reference is set
            if (booking.getPayment() == null) {
                booking.setPayment(payment);
            }

            // Save the booking with updated status
            bookingRepository.saveAndFlush(booking);
        }

        // Save the payment
        Payment updatedPayment = paymentRepository.saveAndFlush(payment);

        return convertToDTO(updatedPayment);
    }

    @Override
    public void deletePayment(Long id) {
        Payment payment = paymentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Payment", id));
        paymentRepository.delete(payment);
    }

    private String generateUniquePaymentReference() {
        String reference;
        do {
            reference = "PAY-" + UUID.randomUUID().toString().substring(0, 12).toUpperCase();
        } while (paymentRepository.existsByPaymentReference(reference));
        return reference;
    }

    private PaymentResponseDTO convertToDTO(Payment payment) {
        PaymentResponseDTO dto = new PaymentResponseDTO();
        dto.setId(payment.getId());
        dto.setPaymentReference(payment.getPaymentReference());
        dto.setAmount(payment.getAmount());
        dto.setPaymentMethod(payment.getMethod() != null ? payment.getMethod().toString() : null);
        dto.setPaymentStatus(payment.getStatus() != null ? payment.getStatus().toString() : null);
        dto.setPaymentDate(payment.getPaymentDate());
        return dto;
    }
}
