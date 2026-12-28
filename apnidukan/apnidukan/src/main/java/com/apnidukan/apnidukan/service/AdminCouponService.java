package com.apnidukan.apnidukan.service;

import com.apnidukan.apnidukan.dto.request.AdminCouponRequest;
import com.apnidukan.apnidukan.dto.response.AdminCouponResponse;
import com.apnidukan.apnidukan.entity.AuditLog;
import com.apnidukan.apnidukan.entity.Coupon;
import com.apnidukan.apnidukan.exception.ApiException;
import com.apnidukan.apnidukan.repository.AuditLogRepository;
import com.apnidukan.apnidukan.repository.CouponRepository;
import com.apnidukan.apnidukan.repository.UserRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;
import java.util.Set;

@Service
public class AdminCouponService {
    private final CouponRepository couponRepository;
    private final AuditLogRepository auditLogRepository;
    private final UserRepository userRepository;
    private final ObjectMapper objectMapper;

    public AdminCouponService(CouponRepository couponRepository, AuditLogRepository auditLogRepository,
                              UserRepository userRepository, ObjectMapper objectMapper) {
        this.couponRepository = couponRepository;
        this.auditLogRepository = auditLogRepository;
        this.userRepository = userRepository;
        this.objectMapper = objectMapper;
    }

    @Transactional(readOnly = true)
    public Page<AdminCouponResponse> list(int page, int size) {
        validatePage(page, size);
        return couponRepository.findAllByOrderByCreatedAtDesc(PageRequest.of(page, size)).map(this::response);
    }

    @Transactional
    public AdminCouponResponse create(Long adminId, AdminCouponRequest request) {
        validate(request);
        String code = request.code().trim().toUpperCase();
        if (couponRepository.existsByCodeIgnoreCase(code)) {
            throw new ApiException(HttpStatus.CONFLICT, "COUPON_CODE_EXISTS", "Coupon code already exists");
        }
        Coupon coupon = new Coupon();
        apply(coupon, request);
        coupon.setCode(code);
        coupon.setUsageCount(0);
        coupon.setActive(true);
        coupon = couponRepository.save(coupon);
        audit(adminId, "COUPON_CREATED", coupon, null, Map.of("active", true, "code", code));
        return response(coupon);
    }

    @Transactional
    public AdminCouponResponse update(Long adminId, Long couponId, AdminCouponRequest request) {
        validate(request);
        Coupon coupon = couponRepository.findByIdForUpdate(couponId).orElseThrow(this::notFound);
        String code = request.code().trim().toUpperCase();
        if (couponRepository.existsByCodeIgnoreCaseAndIdNot(code, couponId)) {
            throw new ApiException(HttpStatus.CONFLICT, "COUPON_CODE_EXISTS", "Coupon code already exists");
        }
        String oldCode = coupon.getCode();
        apply(coupon, request);
        coupon.setCode(code);
        audit(adminId, "COUPON_UPDATED", coupon, Map.of("code", oldCode),
                Map.of("code", code, "discountType", coupon.getDiscountType()));
        return response(coupon);
    }

    @Transactional
    public AdminCouponResponse setActive(Long adminId, Long couponId, boolean active) {
        Coupon coupon = couponRepository.findByIdForUpdate(couponId).orElseThrow(this::notFound);
        boolean previous = coupon.isActive();
        coupon.setActive(active);
        audit(adminId, active ? "COUPON_ACTIVATED" : "COUPON_DEACTIVATED", coupon,
                Map.of("active", previous), Map.of("active", active));
        return response(coupon);
    }

    private void apply(Coupon coupon, AdminCouponRequest request) {
        coupon.setDescription(request.description());
        coupon.setDiscountType(request.discountType().trim().toUpperCase());
        coupon.setDiscountValue(request.discountValue());
        coupon.setMaximumDiscount(request.maximumDiscount());
        coupon.setMinimumOrderAmount(request.minimumOrderAmount());
        coupon.setStartsAt(request.startsAt());
        coupon.setExpiresAt(request.expiresAt());
        coupon.setUsageLimit(request.usageLimit());
    }

    private void validate(AdminCouponRequest request) {
        String discountType = request.discountType().trim().toUpperCase();
        if (!Set.of("PERCENTAGE", "FIXED").contains(discountType)
                || ("PERCENTAGE".equals(discountType)
                && request.discountValue().compareTo(new java.math.BigDecimal("100")) > 0)
                || (request.startsAt() != null && request.expiresAt() != null
                && !request.startsAt().isBefore(request.expiresAt()))) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_COUPON",
                    "Coupon type, discount, or validity dates are invalid");
        }
    }

    private void audit(Long adminId, String action, Coupon coupon,
                       Map<String, Object> oldValues, Map<String, Object> newValues) {
        AuditLog log = new AuditLog();
        log.setActor(userRepository.findById(adminId).orElseThrow(() ->
                new ApiException(HttpStatus.NOT_FOUND, "USER_NOT_FOUND", "Admin user not found")));
        log.setAction(action);
        log.setEntityType("COUPON");
        log.setEntityId(coupon.getId());
        try {
            log.setOldValues(oldValues == null ? null : objectMapper.writeValueAsString(oldValues));
            log.setNewValues(objectMapper.writeValueAsString(newValues));
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Unable to serialize coupon audit data", exception);
        }
        auditLogRepository.save(log);
    }

    private AdminCouponResponse response(Coupon coupon) {
        return new AdminCouponResponse(coupon.getId(), coupon.getCode(), coupon.getDescription(),
                coupon.getDiscountType(), coupon.getDiscountValue(), coupon.getMaximumDiscount(),
                coupon.getMinimumOrderAmount(), coupon.getStartsAt(), coupon.getExpiresAt(),
                coupon.getUsageLimit(), coupon.getUsageCount(), coupon.isActive());
    }

    private void validatePage(int page, int size) {
        if (page < 0 || size < 1 || size > 100) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_PAGE",
                    "page must be non-negative and size must be between 1 and 100");
        }
    }

    private ApiException notFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "COUPON_NOT_FOUND", "Coupon not found");
    }
}
