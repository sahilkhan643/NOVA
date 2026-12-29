package com.nova.address.repository;

import com.nova.address.entity.CustomerAddress;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AddressRepository extends JpaRepository<CustomerAddress, Long> {
    List<CustomerAddress> findAllByUser_IdOrderByDefaultAddressDescCreatedAtDesc(Long userId);
    Optional<CustomerAddress> findByIdAndUser_Id(Long id, Long userId);
}
