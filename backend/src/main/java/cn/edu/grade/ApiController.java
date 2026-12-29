package cn.edu.grade;

import static cn.edu.grade.User.current;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import java.util.Map;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
class ApiController {
  private final GradeMapper mapper;
  private final GradeService service;
  private final Administration admin;
  private final JdbcTemplate db;
  private final BCryptPasswordEncoder passwords;

  ApiController(
      GradeMapper mapper,
      GradeService service,
      Administration admin,
      JdbcTemplate db,
      BCryptPasswordEncoder passwords) {
    this.mapper = mapper;
    this.service = service;
    this.admin = admin;
    this.db = db;
    this.passwords = passwords;
  }

  record Login(String login, String password) {}

  record Reason(String reason) {}

  @GetMapping("/health")
  Map<String, String> health() {
    boolean ready = db.queryForObject("select count(*) from account", Integer.class) > 0;
    if (!ready) throw new ApiError(503, "正在初始化");
    return Map.of("status", "UP");
  }

  @PostMapping(value = "/login", consumes = MediaType.APPLICATION_JSON_VALUE)
  User login(@RequestBody Login input, HttpServletRequest request) {
    var users =
        db.queryForList(
            """
            select a.id,a.login,a.name,a.role,a.password_hash,h.name as cohort
            from account a left join cohort h on h.id=a.cohort_id where a.login=?
            """,
            input.login() == null ? "" : input.login().strip());
    if (users.isEmpty()
        || input.password() == null
        || input.password().length() > 64
        || !passwords.matches(input.password(), (String) users.getFirst().get("password_hash")))
      throw new ApiError(401, "账号或密码不正确");
    var u = users.getFirst();
    User user =
        new User(
            ((Number) u.get("id")).longValue(),
            (String) u.get("login"),
            (String) u.get("name"),
            (String) u.get("role"),
            (String) u.get("cohort"));
    var old = request.getSession(false);
    if (old != null) old.invalidate();
    request.getSession(true).setAttribute("user", user);
    return user;
  }

  @PostMapping(value = "/logout", consumes = MediaType.APPLICATION_JSON_VALUE)
  void logout(HttpSession s) {
    s.invalidate();
  }

  @GetMapping("/workspace")
  Map<String, Object> workspace(HttpSession s) {
    return mapper.workspace(current(s));
  }

  @GetMapping("/offerings/{id}")
  Map<String, Object> roster(HttpSession s, @PathVariable long id) {
    return service.sheet(current(s), id);
  }

  @PutMapping(value = "/offerings/{id}/scores", consumes = MediaType.APPLICATION_JSON_VALUE)
  void save(HttpSession s, @PathVariable long id, @RequestBody GradeService.Sheet sheet) {
    service.save(current(s), id, sheet);
  }

  @PostMapping(value = "/offerings/{id}/transition", consumes = MediaType.APPLICATION_JSON_VALUE)
  void transition(HttpSession s, @PathVariable long id, @RequestBody GradeService.Decision req) {
    service.transition(current(s), id, req);
  }

  @PostMapping(value = "/offerings/{id}/appeals", consumes = MediaType.APPLICATION_JSON_VALUE)
  void appeal(HttpSession s, @PathVariable long id, @RequestBody Reason req) {
    service.appeal(current(s), id, req.reason());
  }

  @PostMapping(value = "/appeals/{id}/resolve", consumes = MediaType.APPLICATION_JSON_VALUE)
  void resolve(HttpSession s, @PathVariable long id, @RequestBody GradeService.Resolution req) {
    service.resolve(current(s), id, req);
  }

  @PostMapping(value = "/admin/{type}", consumes = MediaType.APPLICATION_JSON_VALUE)
  void create(HttpSession s, @PathVariable String type, @RequestBody Administration.Create req) {
    admin.create(current(s), type, req);
  }
}
