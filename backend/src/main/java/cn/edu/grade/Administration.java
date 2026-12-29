package cn.edu.grade;

import static cn.edu.grade.ApiError.*;

import java.math.BigDecimal;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class Administration {
  record Create(
      String name,
      String login,
      String role,
      String password,
      Long major_id,
      Long cohort_id,
      String code,
      BigDecimal credits,
      String term,
      Long course_id,
      Long teacher_id,
      Integer weight) {}

  final JdbcTemplate db;
  final GradeMapper mapper;
  final BCryptPasswordEncoder passwords;

  Administration(JdbcTemplate db, GradeMapper mapper, BCryptPasswordEncoder passwords) {
    this.db = db;
    this.mapper = mapper;
    this.passwords = passwords;
  }

  @Transactional
  public void create(User user, String type, Create input) {
    allow(user.is("ADMIN"));
    String detail;
    switch (type) {
      case "majors" -> {
        detail = "新增专业 " + required(input.name(), 40);
        db.update("insert into major(name) values(?)", input.name().strip());
      }
      case "cohorts" -> {
        detail = "新增班级 " + required(input.name(), 40);
        check(input.major_id() != null, "请选择专业");
        db.update(
            "insert into cohort(name,major_id) values(?,?)",
            input.name().strip(),
            input.major_id());
      }
      case "courses" -> {
        var credits = input.credits();
        String code = required(input.code(), 20);
        check(code.matches("[A-Za-z0-9_-]+"), "课程代码仅支持字母、数字、横线及下划线");
        check(
            credits != null
                && credits.scale() <= 1
                && credits.doubleValue() >= 0.5
                && credits.doubleValue() <= 12,
            "学分范围为 0.5 到 12，最多一位小数");
        db.update(
            "insert into course(code,name,credits) values(?,?,?)",
            code,
            required(input.name(), 40),
            credits);
        detail = "新增课程 " + code;
      }
      case "accounts" -> {
        String role = input.role(), login = required(input.login(), 30);
        check("TEACHER".equals(role) || "STUDENT".equals(role), "只可注册教师或学生");
        check(login.matches("[A-Za-z0-9][A-Za-z0-9_-]{2,29}"), "账号需为 3 到 30 位字母或数字，可含横线、下划线");
        check(
            input.password() != null && input.password().matches("[!-~]{8,32}"),
            "密码需为 8 到 32 位非空格英文、数字或符号");
        Long cohort = "STUDENT".equals(role) ? input.cohort_id() : null;
        if ("STUDENT".equals(role)) lockCohort(cohort);
        db.update(
            "insert into account(login,name,role,password_hash,cohort_id) values(?,?,?,?,?)",
            login,
            required(input.name(), 40),
            role,
            passwords.encode(input.password()),
            cohort);
        detail = "注册账号 " + login;
      }
      case "offerings" -> {
        String term = required(input.term(), 16);
        check(
            term.matches("[0-9]{4}-[0-9]{4}-[12]")
                && Integer.parseInt(term.substring(5, 9))
                    == Integer.parseInt(term.substring(0, 4)) + 1,
            "学期格式示例 2026-2027-1");
        check(GradeService.valid(input.weight()) && input.course_id() != null, "请检查课程或平时分占比");
        lockCohort(input.cohort_id());
        check(
            db.queryForObject(
                    "select count(*) from account where role='TEACHER' and id=?",
                    Integer.class,
                    input.teacher_id())
                == 1,
            "请选择任课教师");
        // 开课时创建班级名册快照。后续注册的学生不影响已开课的历史记录。
        Long id =
            db.queryForObject(
                """
select id from final table (insert into offering(term,course_id,cohort_id,teacher_id,weight,status)
values (?,?,?,?,?,'DRAFT'))
""",
                Long.class,
                term,
                input.course_id(),
                input.cohort_id(),
                input.teacher_id(),
                input.weight());
        int count =
            db.update(
                """
                insert into grade(offering_id,student_id)
                select ?,id from account where cohort_id=? and role='STUDENT'
                """,
                id,
                input.cohort_id());
        check(count > 0, "请先为该班级注册学生");
        mapper.log(user, id, "新增开课", term + "，名册 " + count + " 人");
        return;
      }
      default -> throw new ApiError(404, "没有该操作");
    }
    mapper.log(user, null, "教务维护", detail);
  }

  private void lockCohort(Long id) {
    check(
        id != null && !db.queryForList("select id from cohort where id=? for update", id).isEmpty(),
        "请选择班级");
  }
}
