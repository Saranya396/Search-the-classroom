package com.smartclassroom.finder;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import static org.junit.jupiter.api.Assertions.*;

@DataJpaTest(properties={"spring.flyway.enabled=false","spring.jpa.hibernate.ddl-auto=create-drop"})
class AdminRepositoryTest {
 @Autowired AdminRepository admins;
 @Autowired UniversityRepository universities;

 @Test void persistsPendingAdminAndFindsEmailWithoutCaseSensitivity() {
  UniversityEntity university=universities.saveAndFlush(new UniversityEntity("Northwood University"));
  AdminEntity admin=admins.saveAndFlush(new AdminEntity(university,"Avery Admin","avery@northwood.edu",null,"bcrypt-hash"));
  AdminEntity found=admins.findByEmailIgnoreCaseAndRole("AVERY@NORTHWOOD.EDU","UNIVERSITY_ADMIN").orElseThrow();
  assertEquals(admin.getId(),found.getId());
  assertEquals("PENDING",found.getStatus());
  assertEquals(university.getId(),found.getUniversity().getId());
 }
}
