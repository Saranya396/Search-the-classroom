package com.smartclassroom.finder;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
public interface UniversityRepository extends JpaRepository<UniversityEntity,Long> {
 boolean existsByNameIgnoreCase(String name);
}
