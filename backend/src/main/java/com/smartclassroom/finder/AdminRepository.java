package com.smartclassroom.finder;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
public interface AdminRepository extends JpaRepository<AdminEntity,Long> {
 Optional<AdminEntity> findByEmailIgnoreCaseAndRole(String email,String role);
 boolean existsByEmailIgnoreCase(String email);
}
