package com.smartclassroom.finder;
import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name="universities")
public class UniversityEntity {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @Column(nullable=false,unique=true,length=180) private String name;
 @Column(name="created_at",nullable=false,updatable=false) private Instant createdAt;
 protected UniversityEntity() {}
 public UniversityEntity(String name){this.name=name;}
 @PrePersist void created(){if(createdAt==null)createdAt=Instant.now();}
 public Long getId(){return id;} public String getName(){return name;} public void setName(String name){this.name=name;}
}
