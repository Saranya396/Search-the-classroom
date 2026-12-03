package com.smartclassroom.finder;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import javax.crypto.SecretKey;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;

@Service
public class JwtService {
 private final SecretKey key;
 private final long hours;
 public JwtService(@Value("${app.jwt.secret}") String secret, @Value("${app.jwt.expiration-hours}") long hours) {
  if(secret.getBytes(StandardCharsets.UTF_8).length < 32) throw new IllegalStateException("JWT_SECRET must contain at least 32 bytes");
  this.key=Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8)); this.hours=hours;
 }
 public String create(AdminPrincipal p) {
  Instant now=Instant.now();
  return Jwts.builder().subject(p.email()).claim("id",p.id()).claim("universityId",p.universityId()).claim("role",p.role()).issuedAt(Date.from(now)).expiration(Date.from(now.plusSeconds(hours*3600))).signWith(key).compact();
 }
 public AdminPrincipal parse(String token) {
  Claims c=Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload();
  return new AdminPrincipal(c.get("id",Long.class),c.get("universityId",Long.class),c.get("role",String.class),c.getSubject());
 }
}
