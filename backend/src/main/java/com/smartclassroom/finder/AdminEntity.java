package com.smartclassroom.finder;
import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name="admins")
public class AdminEntity {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="university_id") private UniversityEntity university;
 @Column(nullable=false,length=120) private String name;
 @Column(nullable=false,unique=true,length=254) private String email;
 @Column(name="contact_number",length=40) private String contactNumber;
 @Column(name="password_hash",nullable=false,length=100) private String passwordHash;
 @Column(nullable=false,length=24) private String role="UNIVERSITY_ADMIN";
 @Column(nullable=false,length=20) private String status="PENDING";
 @Column(name="created_at",nullable=false,updatable=false) private Instant createdAt;
 protected AdminEntity() {}
 public AdminEntity(UniversityEntity university,String name,String email,String contactNumber,String passwordHash){this.university=university;this.name=name;this.email=email;this.contactNumber=contactNumber;this.passwordHash=passwordHash;}
 @PrePersist void created(){if(createdAt==null)createdAt=Instant.now();}
 public Long getId(){return id;} public UniversityEntity getUniversity(){return university;} public String getName(){return name;} public String getEmail(){return email;} public String getPasswordHash(){return passwordHash;} public String getRole(){return role;} public String getStatus(){return status;}
}
