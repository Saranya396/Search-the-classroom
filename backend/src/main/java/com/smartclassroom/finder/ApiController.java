package com.smartclassroom.finder;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.security.MessageDigest;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.*;

@RestController
@RequestMapping("/api")
@Transactional
public class ApiController {
 private final JdbcTemplate db; private final PasswordEncoder passwords; private final JwtService jwt; private final String bootstrapSecret; private final UniversityRepository universityRepository; private final AdminRepository adminRepository;
 public ApiController(JdbcTemplate db,PasswordEncoder passwords,JwtService jwt,UniversityRepository universityRepository,AdminRepository adminRepository,@Value("${app.super-admin-bootstrap-secret}") String bootstrapSecret){this.db=db;this.passwords=passwords;this.jwt=jwt;this.bootstrapSecret=bootstrapSecret;this.universityRepository=universityRepository;this.adminRepository=adminRepository;}

 public record RegisterRequest(@NotBlank @Size(max=120) String name,@NotBlank @Size(max=180) String universityName,@NotBlank @Email String email,String contactNumber,@Size(min=8,max=100) String password){}
 public record LoginRequest(@NotBlank @Email String email,@NotBlank String password){}
 @GetMapping("/universities") public List<Map<String,Object>> universities(){return db.queryForList("SELECT id,name FROM universities ORDER BY name");}
 @GetMapping("/buildings/public") public List<Map<String,Object>> publicBuildings(@RequestParam long universityId){return buildingsQuery(universityId);}
 private List<Map<String,Object>> buildingsQuery(long uni){return db.queryForList("SELECT id,university_id AS \"universityId\",name,address FROM buildings WHERE university_id=? ORDER BY name",uni);}
 @GetMapping("/time-slots/public") public List<Map<String,Object>> publicSlots(@RequestParam(required=false) Long universityId){if(universityId==null)return db.queryForList("SELECT id,name,start_time AS \"startTime\",end_time AS \"endTime\",university_id AS \"universityId\" FROM time_slots ORDER BY start_time");return db.queryForList("SELECT id,name,start_time AS \"startTime\",end_time AS \"endTime\",university_id AS \"universityId\" FROM time_slots WHERE university_id=? ORDER BY start_time",universityId);}
 @GetMapping("/classrooms/search") public List<Map<String,Object>> search(@RequestParam long universityId,@RequestParam(required=false) Long buildingId,@RequestParam LocalDate date,@RequestParam long timeSlotId){
  Map<String,Object> slot=one("SELECT id FROM time_slots WHERE id=? AND university_id=?",timeSlotId,universityId); if(slot==null)throw bad("Selected time slot does not belong to this university.");
  DayOfWeek day=date.getDayOfWeek(); String sql="SELECT c.id,c.room_number AS \"roomNumber\",c.floor,c.capacity,b.name AS \"buildingName\",b.id AS \"buildingId\" FROM classrooms c JOIN buildings b ON b.id=c.building_id WHERE b.university_id=?"+(buildingId==null?"":" AND b.id=?")+" ORDER BY b.name,c.floor,c.room_number";
  List<Map<String,Object>> rooms=buildingId==null?db.queryForList(sql,universityId):db.queryForList(sql,universityId,buildingId);
  List<Map<String,Object>> availableRooms=new ArrayList<>();
  for(Map<String,Object> room:rooms){Long id=((Number)room.get("id")).longValue();Map<String,Object> override=one("SELECT is_available AS \"isAvailable\" FROM date_overrides WHERE classroom_id=? AND date=? AND time_slot_id=?",id,date,timeSlotId);
   Map<String,Object> weekly=override==null?one("SELECT is_available AS \"isAvailable\" FROM weekly_schedules WHERE classroom_id=? AND day_of_week=? AND time_slot_id=?",id,day.name(),timeSlotId):null; Boolean available=AvailabilityResolver.resolve(override==null?null:(Boolean)override.get("isAvailable"),weekly==null?null:(Boolean)weekly.get("isAvailable"));
   if(Boolean.TRUE.equals(available)){room.put("date",date.toString());room.put("dayOfWeek",day.name());room.put("availabilityStatus","AVAILABLE");availableRooms.add(room);}
  }return availableRooms;
 }
 @PostMapping("/auth/register") public ResponseEntity<?> register(@Valid @RequestBody RegisterRequest in){
  if(in.password()==null||in.password().length()<8)throw bad("Password must be at least 8 characters.");
  String universityName=in.universityName().trim(),email=in.email().trim().toLowerCase(Locale.ROOT);
  if(universityRepository.existsByNameIgnoreCase(universityName))throw bad("This university is already registered. Contact its administrator or platform support.");
  if(adminRepository.existsByEmailIgnoreCase(email))throw bad("This email is already registered.");
  UniversityEntity university=universityRepository.saveAndFlush(new UniversityEntity(universityName));
  adminRepository.saveAndFlush(new AdminEntity(university,in.name().trim(),email,in.contactNumber(),passwords.encode(in.password())));
  return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("message","Registration submitted for approval."));
 }
 @PostMapping("/auth/login") public Map<String,Object> login(@Valid @RequestBody LoginRequest in){
  AdminEntity a=adminRepository.findByEmailIgnoreCaseAndRole(in.email().trim().toLowerCase(Locale.ROOT),"UNIVERSITY_ADMIN").orElse(null);
  if(a==null||!passwords.matches(in.password(),a.getPasswordHash()))throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,"Email or password is incorrect.");
  if(!"APPROVED".equals(a.getStatus()))throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Your university registration is pending approval or was rejected.");
  Long universityId=a.getUniversity().getId();
  AdminPrincipal p=new AdminPrincipal(a.getId(),universityId,"UNIVERSITY_ADMIN",a.getEmail());
  return Map.of("token",jwt.create(p),"id",p.id(),"universityId",p.universityId(),"name",a.getName(),"email",p.email(),"universityName",universityName(p.universityId()),"role",p.role());
 }
 @PostMapping("/super-admin/bootstrap") public ResponseEntity<?> bootstrap(@RequestBody Map<String,String> in){
  if(bootstrapSecret==null||bootstrapSecret.isBlank())throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Super admin bootstrap is disabled.");
  String supplied=in.getOrDefault("bootstrapSecret","");
  if(!MessageDigest.isEqual(bootstrapSecret.getBytes(),supplied.getBytes()))throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Invalid bootstrap secret.");
  if(count("SELECT count(*) FROM admins WHERE role='SUPER_ADMIN'")>0)throw bad("A super admin already exists.");
  String email=required(in,"email").toLowerCase();String pass=required(in,"password");if(pass.length()<12)throw bad("Super admin password must be at least 12 characters.");
  Long id=db.queryForObject("INSERT INTO admins(university_id,name,email,password_hash,role,status) VALUES (NULL,?,?,?,'SUPER_ADMIN','APPROVED') RETURNING id",Long.class,required(in,"name"),email,passwords.encode(pass));
  return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("message","Super admin created.","id",id));
 }
 @PostMapping("/super-admin/login") public Map<String,Object> superLogin(@Valid @RequestBody LoginRequest in){
  Map<String,Object>a=one("SELECT id,name,email,password_hash AS \"passwordHash\" FROM admins WHERE email=? AND role='SUPER_ADMIN' AND status='APPROVED'",in.email().toLowerCase());
  if(a==null||!passwords.matches(in.password(),(String)a.get("passwordHash")))throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,"Email or password is incorrect.");
  AdminPrincipal p=new AdminPrincipal(num(a.get("id")),null,"SUPER_ADMIN",(String)a.get("email"));return Map.of("token",jwt.create(p),"id",p.id(),"name",a.get("name"),"email",p.email(),"role",p.role());
 }
 @GetMapping("/super-admin/pending-registrations") public List<Map<String,Object>> pending(@AuthenticationPrincipal AdminPrincipal p){superAdmin(p);return db.queryForList("SELECT a.id,a.name,a.email,a.contact_number AS \"contactNumber\",u.id AS \"universityId\",u.name AS \"universityName\",a.created_at AS \"createdAt\" FROM admins a JOIN universities u ON u.id=a.university_id WHERE a.status='PENDING' AND a.role='UNIVERSITY_ADMIN' ORDER BY a.created_at");}
 @PutMapping("/super-admin/registrations/{id}/approve") public Map<String,Object> approve(@AuthenticationPrincipal AdminPrincipal p,@PathVariable long id){superAdmin(p);int n=db.update("UPDATE admins SET status='APPROVED' WHERE id=? AND status='PENDING' AND role='UNIVERSITY_ADMIN'",id);if(n==0)throw missing("Pending registration");return Map.of("message","Registration approved.");}
 @PutMapping("/super-admin/registrations/{id}/reject") public Map<String,Object> reject(@AuthenticationPrincipal AdminPrincipal p,@PathVariable long id){superAdmin(p);int n=db.update("UPDATE admins SET status='REJECTED' WHERE id=? AND status='PENDING' AND role='UNIVERSITY_ADMIN'",id);if(n==0)throw missing("Pending registration");return Map.of("message","Registration rejected.");}
 @GetMapping("/buildings") public List<Map<String,Object>> getBuildings(@AuthenticationPrincipal AdminPrincipal p){return buildingsQuery(uni(p));}
 @PostMapping("/buildings") public ResponseEntity<?> addBuilding(@AuthenticationPrincipal AdminPrincipal p,@RequestBody Map<String,Object> in){long u=uni(p);String name=required(in,"name");Long id=db.queryForObject("INSERT INTO buildings(university_id,name,address) VALUES (?,?,?) RETURNING id",Long.class,u,name,in.get("address"));return ResponseEntity.status(201).body(Map.of("id",id,"name",name,"address",Objects.toString(in.get("address"),"")));}
 @PutMapping("/buildings/{id}") public Map<String,Object> updateBuilding(@AuthenticationPrincipal AdminPrincipal p,@PathVariable long id,@RequestBody Map<String,Object> in){int n=db.update("UPDATE buildings SET name=?,address=?,updated_at=now() WHERE id=? AND university_id=?",required(in,"name"),in.get("address"),id,uni(p));if(n==0)throw missing("Building");return Map.of("message","Building updated.");}
 @DeleteMapping("/buildings/{id}") public Map<String,Object> deleteBuilding(@AuthenticationPrincipal AdminPrincipal p,@PathVariable long id){int n=db.update("DELETE FROM buildings b WHERE b.id=? AND b.university_id=? AND NOT EXISTS(SELECT 1 FROM classrooms c WHERE c.building_id=b.id)",id,uni(p));if(n==0)throw bad("Building was not found or still contains classrooms.");return Map.of("message","Building deleted.");}
 @GetMapping("/classrooms") public List<Map<String,Object>> getRooms(@AuthenticationPrincipal AdminPrincipal p){return roomQuery(uni(p));}
 private List<Map<String,Object>> roomQuery(long u){return db.queryForList("SELECT c.id,c.room_number AS \"roomNumber\",c.floor,c.capacity,b.id AS \"buildingId\",b.name AS \"buildingName\" FROM classrooms c JOIN buildings b ON b.id=c.building_id WHERE b.university_id=? ORDER BY b.name,c.floor,c.room_number",u);}
 @PostMapping("/classrooms") public ResponseEntity<?> addRoom(@AuthenticationPrincipal AdminPrincipal p,@RequestBody Map<String,Object> in){long u=uni(p),b=number(in,"buildingId");ownBuilding(u,b);int floor=integer(in,"floor"),capacity=integer(in,"capacity");if(floor<0||capacity<1)throw bad("Floor must be non-negative and capacity must be positive.");Long id=db.queryForObject("INSERT INTO classrooms(building_id,room_number,floor,capacity) VALUES (?,?,?,?) RETURNING id",Long.class,b,required(in,"roomNumber"),floor,capacity);return ResponseEntity.status(201).body(Map.of("id",id));}
 @PutMapping("/classrooms/{id}") public Map<String,Object> updateRoom(@AuthenticationPrincipal AdminPrincipal p,@PathVariable long id,@RequestBody Map<String,Object> in){long u=uni(p),b=number(in,"buildingId");ownBuilding(u,b);int floor=integer(in,"floor"),capacity=integer(in,"capacity");if(floor<0||capacity<1)throw bad("Floor must be non-negative and capacity must be positive.");int n=db.update("UPDATE classrooms c SET building_id=?,room_number=?,floor=?,capacity=?,updated_at=now() FROM buildings b WHERE c.building_id=b.id AND b.university_id=? AND c.id=?",b,required(in,"roomNumber"),floor,capacity,u,id);if(n==0)throw missing("Classroom");return Map.of("message","Classroom updated.");}
 @DeleteMapping("/classrooms/{id}") public Map<String,Object> deleteRoom(@AuthenticationPrincipal AdminPrincipal p,@PathVariable long id){int n=db.update("DELETE FROM classrooms c USING buildings b WHERE c.building_id=b.id AND b.university_id=? AND c.id=? AND NOT EXISTS(SELECT 1 FROM weekly_schedules w WHERE w.classroom_id=c.id) AND NOT EXISTS(SELECT 1 FROM date_overrides o WHERE o.classroom_id=c.id)",uni(p),id);if(n==0)throw bad("Classroom was not found or still has schedule records.");return Map.of("message","Classroom deleted.");}
 @GetMapping("/time-slots") public List<Map<String,Object>> getSlots(@AuthenticationPrincipal AdminPrincipal p){return publicSlots(uni(p));}
 @PostMapping("/time-slots") public ResponseEntity<?> addSlot(@AuthenticationPrincipal AdminPrincipal p,@RequestBody Map<String,Object> in){long u=uni(p);String start=required(in,"startTime"),end=required(in,"endTime");if(count("SELECT count(*) FROM time_slots WHERE university_id=? AND start_time < ? AND end_time > ?",u,end,start)>0)throw bad("Time slot overlaps an existing slot.");Long id=db.queryForObject("INSERT INTO time_slots(university_id,name,start_time,end_time) VALUES (?,?,?,?) RETURNING id",Long.class,u,required(in,"name"),start,end);return ResponseEntity.status(201).body(Map.of("id",id));}
 @PutMapping("/time-slots/{id}") public Map<String,Object> updateSlot(@AuthenticationPrincipal AdminPrincipal p,@PathVariable long id,@RequestBody Map<String,Object> in){long u=uni(p);String start=required(in,"startTime"),end=required(in,"endTime");if(count("SELECT count(*) FROM time_slots WHERE university_id=? AND id<>? AND start_time < ? AND end_time > ?",u,id,end,start)>0)throw bad("Time slot overlaps an existing slot.");int n=db.update("UPDATE time_slots SET name=?,start_time=?,end_time=?,updated_at=now() WHERE id=? AND university_id=?",required(in,"name"),start,end,id,u);if(n==0)throw missing("Time slot");return Map.of("message","Time slot updated.");}
 @DeleteMapping("/time-slots/{id}") public Map<String,Object> deleteSlot(@AuthenticationPrincipal AdminPrincipal p,@PathVariable long id){int n=db.update("DELETE FROM time_slots t WHERE t.id=? AND t.university_id=? AND NOT EXISTS(SELECT 1 FROM weekly_schedules w WHERE w.time_slot_id=t.id) AND NOT EXISTS(SELECT 1 FROM date_overrides o WHERE o.time_slot_id=t.id)",id,uni(p));if(n==0)throw bad("Time slot was not found or is already used in a schedule.");return Map.of("message","Time slot deleted.");}
 @PostMapping("/schedules/weekly") public ResponseEntity<?> addWeekly(@AuthenticationPrincipal AdminPrincipal p,@RequestBody Map<String,Object> in){long u=uni(p),room=number(in,"classroomId"),slot=number(in,"timeSlotId");ownRoom(u,room);ownSlot(u,slot);String day=required(in,"dayOfWeek").toUpperCase(Locale.ROOT);if(!List.of("MONDAY","TUESDAY","WEDNESDAY","THURSDAY","FRIDAY","SATURDAY","SUNDAY").contains(day))throw bad("Invalid weekday.");db.update("INSERT INTO weekly_schedules(classroom_id,time_slot_id,day_of_week,subject,is_available) VALUES (?,?,?,?,?) ON CONFLICT(classroom_id,day_of_week,time_slot_id) DO UPDATE SET subject=EXCLUDED.subject,is_available=EXCLUDED.is_available,updated_at=now()",room,slot,day,in.get("subject"),Boolean.parseBoolean(Objects.toString(in.get("isAvailable"),"false")));return ResponseEntity.status(201).body(Map.of("message","Weekly schedule saved."));}
 @GetMapping("/schedules/weekly") public List<Map<String,Object>> weekly(@AuthenticationPrincipal AdminPrincipal p){return db.queryForList("SELECT w.id,w.day_of_week AS \"dayOfWeek\",w.subject,w.is_available AS \"isAvailable\",c.id AS \"classroomId\",c.room_number AS \"roomNumber\",t.id AS \"timeSlotId\",t.name AS \"timeSlotName\" FROM weekly_schedules w JOIN classrooms c ON c.id=w.classroom_id JOIN buildings b ON b.id=c.building_id JOIN time_slots t ON t.id=w.time_slot_id WHERE b.university_id=? ORDER BY w.day_of_week,t.start_time",uni(p));}
 @PostMapping("/schedules/override") public ResponseEntity<?> addOverride(@AuthenticationPrincipal AdminPrincipal p,@RequestBody Map<String,Object> in){long u=uni(p),room=number(in,"classroomId"),slot=number(in,"timeSlotId");ownRoom(u,room);ownSlot(u,slot);boolean available=Boolean.parseBoolean(Objects.toString(in.get("isAvailable"),"false"));db.update("INSERT INTO date_overrides(classroom_id,time_slot_id,date,reason,is_available) VALUES (?,?,?,?,?) ON CONFLICT(classroom_id,date,time_slot_id) DO UPDATE SET reason=EXCLUDED.reason,is_available=EXCLUDED.is_available,updated_at=now()",room,slot,LocalDate.parse(required(in,"date")),in.get("reason"),available);return ResponseEntity.status(201).body(Map.of("message","Date override saved."));}
 @GetMapping("/schedules/overrides") public List<Map<String,Object>> overrides(@AuthenticationPrincipal AdminPrincipal p){return db.queryForList("SELECT o.id,o.date,o.reason,o.is_available AS \"isAvailable\",c.id AS \"classroomId\",c.room_number AS \"roomNumber\",t.id AS \"timeSlotId\",t.name AS \"timeSlotName\" FROM date_overrides o JOIN classrooms c ON c.id=o.classroom_id JOIN buildings b ON b.id=c.building_id JOIN time_slots t ON t.id=o.time_slot_id WHERE b.university_id=? ORDER BY o.date DESC",uni(p));}
 @DeleteMapping("/schedules/weekly/{id}") public Map<String,Object> deleteWeekly(@AuthenticationPrincipal AdminPrincipal p,@PathVariable long id){int n=db.update("DELETE FROM weekly_schedules w USING classrooms c,buildings b WHERE w.classroom_id=c.id AND c.building_id=b.id AND b.university_id=? AND w.id=?",uni(p),id);if(n==0)throw missing("Schedule entry");return Map.of("message","Schedule entry deleted.");}
 @DeleteMapping("/schedules/overrides/{id}") public Map<String,Object> deleteOverride(@AuthenticationPrincipal AdminPrincipal p,@PathVariable long id){int n=db.update("DELETE FROM date_overrides o USING classrooms c,buildings b WHERE o.classroom_id=c.id AND c.building_id=b.id AND b.university_id=? AND o.id=?",uni(p),id);if(n==0)throw missing("Date override");return Map.of("message","Date override deleted.");}
 @GetMapping("/dashboard/recent") public List<Map<String,Object>> recent(@AuthenticationPrincipal AdminPrincipal p){long u=uni(p);return db.queryForList("SELECT event,details,updated_at AS \"createdAt\" FROM (SELECT 'Building added' AS event,b.name AS details,b.updated_at FROM buildings b WHERE b.university_id=? UNION ALL SELECT 'Classroom added',c.room_number || ' · ' || b.name,c.updated_at FROM classrooms c JOIN buildings b ON b.id=c.building_id WHERE b.university_id=? UNION ALL SELECT 'Time slot created',t.name,t.updated_at FROM time_slots t WHERE t.university_id=? UNION ALL SELECT 'Weekly schedule changed',COALESCE(w.subject,c.room_number),w.updated_at FROM weekly_schedules w JOIN classrooms c ON c.id=w.classroom_id JOIN buildings b ON b.id=c.building_id WHERE b.university_id=? UNION ALL SELECT 'Date override changed',COALESCE(o.reason,c.room_number),o.updated_at FROM date_overrides o JOIN classrooms c ON c.id=o.classroom_id JOIN buildings b ON b.id=c.building_id WHERE b.university_id=?) changes ORDER BY updated_at DESC LIMIT 8",u,u,u,u,u);}
 @GetMapping("/dashboard") public Map<String,Object> dashboard(@AuthenticationPrincipal AdminPrincipal p){long u=uni(p);return Map.of("buildings",count("SELECT count(*) FROM buildings WHERE university_id=?",u),"classrooms",count("SELECT count(*) FROM classrooms c JOIN buildings b ON b.id=c.building_id WHERE b.university_id=?",u),"weeklyEntries",count("SELECT count(*) FROM weekly_schedules w JOIN classrooms c ON c.id=w.classroom_id JOIN buildings b ON b.id=c.building_id WHERE b.university_id=?",u),"overrides",count("SELECT count(*) FROM date_overrides o JOIN classrooms c ON c.id=o.classroom_id JOIN buildings b ON b.id=c.building_id WHERE b.university_id=?",u));}
 private void superAdmin(AdminPrincipal p){if(p==null||!"SUPER_ADMIN".equals(p.role()))throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Platform admin access required.");}
 private long uni(AdminPrincipal p){if(p==null||!"UNIVERSITY_ADMIN".equals(p.role())||p.universityId()==null)throw new ResponseStatusException(HttpStatus.FORBIDDEN,"University admin access required.");return p.universityId();}
 private String universityName(long id){return db.queryForObject("SELECT name FROM universities WHERE id=?",String.class,id);}
 private void ownBuilding(long u,long b){if(count("SELECT count(*) FROM buildings WHERE id=? AND university_id=?",b,u)==0)throw missing("Building");}
 private void ownRoom(long u,long r){if(count("SELECT count(*) FROM classrooms c JOIN buildings b ON b.id=c.building_id WHERE c.id=? AND b.university_id=?",r,u)==0)throw missing("Classroom");}
 private void ownSlot(long u,long s){if(count("SELECT count(*) FROM time_slots WHERE id=? AND university_id=?",s,u)==0)throw missing("Time slot");}
 private Map<String,Object> one(String sql,Object...args){List<Map<String,Object>> x=db.queryForList(sql,args);return x.isEmpty()?null:x.get(0);}
 private long count(String sql,Object...args){Long n=db.queryForObject(sql,Long.class,args);return n==null?0:n;}
 private long number(Map<String,Object> m,String k){Object v=m.get(k);if(v==null)throw bad(k+" is required.");try{return Long.parseLong(v.toString());}catch(Exception e){throw bad(k+" must be a number.");}}
 private int integer(Map<String,Object> m,String k){return Math.toIntExact(number(m,k));}
 private String required(Map<String,?> m,String k){Object v=m.get(k);if(v==null||v.toString().isBlank())throw bad(k+" is required.");return v.toString().trim();}
 private Long num(Object n){return ((Number)n).longValue();}
 private ResponseStatusException bad(String m){return new ResponseStatusException(HttpStatus.BAD_REQUEST,m);}
 private ResponseStatusException missing(String m){return new ResponseStatusException(HttpStatus.NOT_FOUND,m+" was not found.");}
 @ExceptionHandler(DataIntegrityViolationException.class) public ResponseEntity<?> duplicate(DataIntegrityViolationException e){return ResponseEntity.status(409).body(Map.of("message","A record with these details already exists."));}
}
