package cn.edu.grade;

import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
class GradeMapper {
  private final JdbcTemplate db;

  GradeMapper(JdbcTemplate db) {
    this.db = db;
  }

  // 各角色共用的开课信息。学生查询只联结自己的已发布成绩。
  static final String BASE =
      """
      select o.id, o.term, o.weight, o.version, o.status,
          c.name as course, c.code, c.credits, h.name as cohort,
          m.name as major, a.name as teacher
      """;
  static final String RELATIONS =
      """
      from offering o join course c on o.course_id=c.id
      join cohort h on o.cohort_id=h.id join major m on h.major_id=m.id
      join account a on o.teacher_id=a.id
      """;

  List<Map<String, Object>> offerings(User user) {
    if (user.is("STUDENT")) {
      return db.queryForList(
          BASE
              + ", r.usual, r.exam, r.total "
              + RELATIONS
              + """
              join result r on r.offering_id=o.id
              where o.status='PUBLISHED' and r.student_id=? order by o.term desc, o.id
              """,
          user.id());
    }
    String scope = user.is("ADMIN") ? "" : " where o.teacher_id=? ";
    Object[] args = user.is("ADMIN") ? new Object[0] : new Object[] {user.id()};
    return db.queryForList(
        BASE
            + ", o.note, x.size, x.filled, x.mean, x.passed "
            + RELATIONS
            + """
            join (select offering_id, count(*) as size, count(total) as filled,
                  round(avg(total),1) as mean, sum(case when total>=60 then 1 else 0 end) as passed
                  from result group by offering_id) x on x.offering_id=o.id
            """
            + scope
            + " order by o.term desc, o.id",
        args);
  }

  List<Map<String, Object>> appeals(User user) {
    String guard =
        switch (user.role()) {
          case "ADMIN" -> "1=1";
          case "TEACHER" -> "o.teacher_id=?";
          default -> "p.student_id=?";
        };
    Object[] args = user.is("ADMIN") ? new Object[0] : new Object[] {user.id()};
    return db.queryForList(
        """
        select p.*, c.name as course, h.name as cohort, o.weight, o.term,
               s.name as student, s.login, a.name as teacher, r.usual, r.exam, r.total
        from appeal p join offering o on o.id=p.offering_id
        join course c on c.id=o.course_id join cohort h on h.id=o.cohort_id
        join account s on s.id=p.student_id join account a on a.id=o.teacher_id
        join result r on r.student_id=p.student_id and r.offering_id=p.offering_id where
        """
            + guard
            + " order by case when p.status='PENDING' then 0 else 1 end, p.created_at desc",
        args);
  }

  Map<String, Object> workspace(User user) {
    Map<String, Object> data = new LinkedHashMap<>();
    data.put("user", user);
    data.put("offerings", offerings(user));
    data.put("appeals", appeals(user));
    if (user.is("ADMIN")) {
      data.put("majors", db.queryForList("select * from major order by id"));
      data.put(
          "cohorts",
          db.queryForList(
              """
select h.id,h.name,m.name as major, (select count(*) from account where cohort_id=h.id) as size
from cohort h join major m on m.id=h.major_id order by h.id
"""));
      data.put("courses", db.queryForList("select * from course order by id"));
      data.put(
          "accounts",
          db.queryForList(
              """
              select a.id,a.login,a.name,a.role,h.name as cohort from account a
              left join cohort h on h.id=a.cohort_id order by a.id
              """));
      data.put(
          "events",
          db.queryForList(
              """
              select l.id,l.action,l.detail,l.created_at,a.name as actor,c.name as course,
                     h.name as cohort,o.term from event_log l join account a on a.id=l.actor_id
              left join offering o on o.id=l.offering_id left join course c on c.id=o.course_id
              left join cohort h on h.id=o.cohort_id order by l.created_at desc,l.id desc limit 200
              """));
    }
    return data;
  }

  Map<String, Object> requireOffering(User u, long id, boolean lock) {
    ApiError.allow(!u.is("STUDENT"));
    var list =
        db.queryForList("select * from offering where id=?" + (lock ? " for update" : ""), id);
    if (list.isEmpty()) throw new ApiError(404, "开课记录不存在");
    var row = list.getFirst();
    ApiError.allow(u.is("ADMIN") || ((Number) row.get("teacher_id")).longValue() == u.id());
    return row;
  }

  List<Map<String, Object>> roster(long id) {
    return db.queryForList(
        """
        select r.student_id, a.login, a.name, r.usual, r.exam, r.total
        from result r join account a on r.student_id=a.id where offering_id=? order by a.login
        """,
        id);
  }

  void log(User user, Long id, String action, String detail) {
    db.update(
        "insert into event_log (actor_id,offering_id,action,detail) values (?,?,?,?)",
        user.id(),
        id,
        action,
        detail);
  }
}
