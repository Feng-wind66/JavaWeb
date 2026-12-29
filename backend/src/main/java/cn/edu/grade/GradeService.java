package cn.edu.grade;

import static cn.edu.grade.ApiError.*;

import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class GradeService {
  record Mark(Long student_id, Integer usual, Integer exam) {}

  record Sheet(Integer version, List<Mark> rows) {}

  record Decision(Integer version, String action, String note) {}

  record Resolution(String action, String reply, Integer usual, Integer exam) {}

  private final GradeMapper mapper;
  private final JdbcTemplate db;

  GradeService(GradeMapper mapper, JdbcTemplate db) {
    this.mapper = mapper;
    this.db = db;
  }

  @Transactional(
      readOnly = true,
      isolation = org.springframework.transaction.annotation.Isolation.REPEATABLE_READ)
  public Map<String, Object> sheet(User user, long id) {
    var row = mapper.requireOffering(user, id, false);
    return Map.of("version", row.get("version"), "rows", mapper.roster(id));
  }

  // 行锁串行化写操作，版本号阻止过期浏览器页面覆盖较新的内容。
  private String lock(User user, long id, Integer expected) {
    var row = mapper.requireOffering(user, id, true);
    if (!Objects.equals(expected, row.get("version"))) throw new ApiError(409, "该成绩单已经更新，请刷新后重试");
    return (String) row.get("status");
  }

  static boolean valid(Integer score) {
    return score != null && score >= 0 && score <= 100;
  }

  @Transactional
  public void save(User user, long id, Sheet sheet) {
    allow(user.is("TEACHER"));
    check(Set.of("DRAFT", "RETURNED").contains(lock(user, id, sheet.version())), "当前状态不能修改");
    check(sheet.rows() != null && !sheet.rows().isEmpty(), "没有需要保存的成绩");
    var seen = new HashSet<Long>();
    for (var m : sheet.rows()) {
      check(m != null && m.student_id() != null && seen.add(m.student_id()), "学生编号缺失或重复");
      check(
          (m.usual() == null || valid(m.usual())) && (m.exam() == null || valid(m.exam())),
          "成绩应为 0 到 100 的整数");
      int n =
          db.update(
              "update grade set usual=?,exam=? where offering_id=? and student_id=?",
              m.usual(),
              m.exam(),
              id,
              m.student_id());
      check(n == 1, "包含未选修本课程的学生，整批未保存");
    }
    db.update("update offering set version=version+1 where id=?", id);
    mapper.log(user, id, "保存成绩", "保存 " + seen.size() + " 条记录");
  }

  @Transactional
  public void transition(User user, long id, Decision decision) {
    String current = lock(user, id, decision.version());
    String next, label, note = "";
    if ("SUBMIT".equals(decision.action())) {
      allow(user.is("TEACHER"));
      check(current.equals("DRAFT") || current.equals("RETURNED"), "只能提交草稿或退回的成绩单");
      boolean complete =
          Boolean.TRUE.equals(
              db.queryForObject(
                  """
                  select count(*)>0 and count(*)=count(total) from result where offering_id=?
                  """,
                  Boolean.class,
                  id));
      check(complete, "尚有未录入的成绩，请补齐平时分和期末分");
      next = "SUBMITTED";
      label = "提交审核";
    } else {
      allow(user.is("ADMIN"));
      check("SUBMITTED".equals(current), "只能审核已提交的成绩单");
      if ("RETURN".equals(decision.action())) {
        next = "RETURNED";
        label = "退回修改";
        note = required(decision.note(), 250);
      } else {
        check("PUBLISH".equals(decision.action()), "无效的审核操作");
        next = "PUBLISHED";
        label = "发布成绩";
      }
    }
    db.update("update offering set status=?, note=?, version=version+1 where id=?", next, note, id);
    mapper.log(user, id, label, note.isEmpty() ? current + " → " + next : note);
  }

  @Transactional
  public void appeal(User user, long id, String reason) {
    allow(user.is("STUDENT"));
    reason = required(reason, 250);
    int n =
        db.update(
            """
            insert into appeal(offering_id,student_id,reason,status,before_usual,before_exam)
            select g.offering_id,g.student_id,?,'PENDING',g.usual,g.exam from grade g
            join offering o on o.id=g.offering_id
            where g.offering_id=? and g.student_id=? and o.status='PUBLISHED'
            """,
            reason,
            id,
            user.id());
    check(n == 1, "仅可复核本人已发布的成绩");
    mapper.log(user, id, "申请复核", reason);
  }

  @Transactional
  public void resolve(User user, long appealId, Resolution req) {
    allow(user.is("TEACHER"));
    var list = db.queryForList("select * from appeal where id=? for update", appealId);
    if (list.isEmpty()) throw new ApiError(404, "该复核申请不存在");
    var p = list.getFirst();
    long id = ((Number) p.get("offering_id")).longValue();
    var o = mapper.requireOffering(user, id, true);
    check("PENDING".equals(p.get("status")) && "PUBLISHED".equals(o.get("status")), "复核已结束或状态有误");
    String reply = required(req.reply(), 250);
    boolean change = "CHANGE".equals(req.action());
    check(change || "KEEP".equals(req.action()), "请选择复核结论");
    if (change) {
      check(valid(req.usual()) && valid(req.exam()), "请输入 0 到 100 的整数");
      check(
          !req.usual().equals(p.get("before_usual")) || !req.exam().equals(p.get("before_exam")),
          "分数没有变化，请选择维持原分");
      db.update(
          "update grade set usual=?,exam=? where offering_id=? and student_id=?",
          req.usual(),
          req.exam(),
          id,
          p.get("student_id"));
      db.update("update offering set version=version+1 where id=?", id);
    }
    db.update(
        "update appeal set status=?,reply=?,resolved_at=localtimestamp where id=?",
        change ? "CHANGED" : "KEPT",
        reply,
        appealId);
    mapper.log(user, id, change ? "复核更正" : "复核维持", "#" + appealId + " " + reply);
  }
}
