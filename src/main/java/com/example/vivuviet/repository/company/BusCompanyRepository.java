package com.example.vivuviet.repository.company;

import com.example.vivuviet.entity.company.BusCompany;
import com.example.vivuviet.util.Enums.BusCompanyStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface BusCompanyRepository extends JpaRepository<BusCompany, UUID> {

    Optional<BusCompany> findBySlug(String slug);

    Optional<BusCompany> findByIdAndStatus(UUID id, BusCompanyStatus status);
}
