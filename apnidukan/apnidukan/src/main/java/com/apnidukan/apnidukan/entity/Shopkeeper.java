package com.apnidukan.apnidukan.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "shopkeepers")
@Getter
@Setter
@NoArgsConstructor
public class Shopkeeper extends TimestampedEntity {
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    private User user;
    @Column(name = "business_name", length = 180)
    private String businessName;
    @Column(name = "verification_status", nullable = false, length = 24)
    private String verificationStatus;
    @Column(name = "cashfree_vendor_id", unique = true, length = 120)
    private String cashfreeVendorId;
    @Column(name = "cashfree_vendor_status", length = 24)
    private String cashfreeVendorStatus;
}
