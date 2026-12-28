package com.apnidukan.apnidukan.repository;

import com.apnidukan.apnidukan.entity.ShopOperatingHours;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ShopOperatingHoursRepository extends JpaRepository<ShopOperatingHours, Long> {
    List<ShopOperatingHours> findAllByShop_IdOrderByDayOfWeekAsc(Long shopId);

    List<ShopOperatingHours> findAllByShop_IdInOrderByDayOfWeekAsc(List<Long> shopIds);

    void deleteAllByShop_Id(Long shopId);
}
