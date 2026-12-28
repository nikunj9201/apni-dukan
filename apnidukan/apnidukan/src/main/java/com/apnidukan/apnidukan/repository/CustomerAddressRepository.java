package com.apnidukan.apnidukan.repository;

import com.apnidukan.apnidukan.entity.CustomerAddress;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CustomerAddressRepository extends JpaRepository<CustomerAddress, Long> {
    List<CustomerAddress> findAllByCustomer_IdOrderByIdAsc(Long customerId);

    Optional<CustomerAddress> findByIdAndCustomer_Id(Long addressId, Long customerId);

    Optional<CustomerAddress> findFirstByCustomer_IdOrderByIdAsc(Long customerId);

    Optional<CustomerAddress> findFirstByCustomer_IdAndIdNotOrderByIdAsc(Long customerId, Long excludedAddressId);
}
