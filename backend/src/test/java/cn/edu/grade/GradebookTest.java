package cn.edu.grade;

import static org.junit.jupiter.api.Assertions.*;

import java.net.URI;
import java.net.http.*;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;

@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties =
        "spring.datasource.url=jdbc:h2:mem:school;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1")
class GradebookTest {
  @LocalServerPort int port;
  @Autowired JdbcTemplate db;
  final HttpClient client = HttpClient.newHttpClient();

  class Browser {
    String cookie;

    String send(String path, String body, int expected) throws Exception {
      var builder = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/api/" + path));
      if (cookie != null) builder.header("Cookie", cookie);
      if (body != null)
        builder
            .header("Content-Type", "application/json")
            .method(
                path.endsWith("/scores") ? "PUT" : "POST",
                HttpRequest.BodyPublishers.ofString(body));
      var r = client.send(builder.build(), HttpResponse.BodyHandlers.ofString());
      assertEquals(
          expected,
          r.statusCode(),
          path + " " + r.body().substring(0, Math.min(150, r.body().length())));
      r.headers().firstValue("set-cookie").ifPresent(v -> cookie = v.split(";")[0]);
      return r.body();
    }
  }

  Browser login(String name) throws Exception {
    var b = new Browser();
    String response =
        b.send("login", "{\"login\":\"" + name + "\",\"password\":\"Grade@2026\"}", 200);
    assertFalse(response.contains("password"));
    return b;
  }

  String save(String rows) {
    return "{\"version\":0,\"rows\":[" + rows + "]}";
  }

  String row(long id, int usual, int exam) {
    return "{\"student_id\":" + id + ",\"usual\":" + usual + ",\"exam\":" + exam + "}";
  }

  String decision(int version, String name, String reason) {
    return "{\"version\":" + version + ",\"action\":\"" + name + "\",\"note\":\"" + reason + "\"}";
  }

  @Test
  void loginRequiredAndLogout() throws Exception {
    var anon = new Browser();
    anon.send("workspace", null, 401);
    anon.send("login", "{\"login\":\"admin\",\"password\":\"wrong\"}", 401);
    var a = login("admin");
    assertFalse(a.send("workspace", null, 200).contains("password_hash"));
    a.send("logout", "{}", 200);
    a.send("workspace", null, 401);
  }

  @Test
  void permissionsAndPrivacy() throws Exception {
    var s = login("20250021");
    String data = s.send("workspace", null, 200);
    assertFalse(data.contains("SUBMITTED"));
    assertFalse(data.contains("20250022"));
    s.send("offerings/2", null, 403);
    s.send("admin/majors", "{\"name\":\"测试\"}", 403);
    s.send("offerings/3/appeals", "{\"reason\":\"非本人课程\"}", 400);
    login("T002").send("offerings/1", null, 403);
    login("T001").send("offerings/2/transition", decision(0, "PUBLISH", ""), 403);
  }

  @Test
  void rejectsIncompleteAndInvalidBatchesAtomically() throws Exception {
    var t = login("T001");
    t.send("offerings/1/transition", decision(0, "SUBMIT", ""), 400);
    for (String bad :
        new String[] {
          row(101, 101, 0),
          row(101, -1, 25),
          row(210, 82, 92),
          row(102, 20, 60),
          "{\"student_id\":101,\"usual\":59.5,\"exam\":60}"
        }) {
      t.send("offerings/1/scores", save(row(102, 0, 0) + "," + bad), 400);
    }
    assertNotEquals(
        0,
        db.queryForObject(
            "select usual from grade where offering_id=1 and student_id=102", Integer.class));
  }

  @Test
  void draftReturnPublishAndOptimisticLock() throws Exception {
    var t = login("T003");
    var admin = login("admin");
    String path = "offerings/14/";
    var batch =
        save(
            IntStream.rangeClosed(121, 140)
                .mapToObj(i -> row(i, 65, 60))
                .collect(Collectors.joining(",")));
    t.send(path + "scores", batch, 200);
    t.send(path + "scores", batch, 409);
    // 65×30%+60×70%=61.5，四舍五入后为 62。
    assertEquals(
        62,
        db.queryForObject(
            "select total from result where offering_id=14 and student_id=121", Integer.class));
    t.send(path + "transition", decision(1, "SUBMIT", ""), 200);
    admin.send(path + "transition", decision(2, "RETURN", ""), 400);
    admin.send(path + "transition", decision(2, "RETURN", "复查原卷"), 200);
    t.send(path + "transition", decision(3, "SUBMIT", ""), 200);
    admin.send(path + "transition", decision(4, "PUBLISH", ""), 200);
    t.send(path + "scores", batch.replace("version\":0", "version\":5"), 400);
    assertTrue(login("20250021").send("workspace", null, 200).contains("\"total\":62"));
  }

  @Test
  void appealMayBeProcessedOnlyOnce() throws Exception {
    var s = login("20250002");
    String reason = "{\"reason\":\"核对卷面\"}";
    s.send("offerings/7/appeals", reason, 200);
    s.send("offerings/7/appeals", reason, 409);
    long id =
        db.queryForObject(
            "select id from appeal where offering_id=7 and student_id=102", Long.class);
    String path = "appeals/" + id + "/resolve",
        change =
            """
            {"action":"CHANGE","reply":"核对后更正","usual":100,"exam":0}
            """;
    login("T001").send(path, change, 403);
    var teacher = login("T002");
    teacher.send(path, change, 200);
    teacher.send(path, change, 400);
    assertEquals(
        30,
        db.queryForObject(
            "select total from result where offering_id=7 and student_id=102", Integer.class));
    assertTrue(s.send("workspace", null, 200).contains("核对后更正"));
  }

  @Test
  void enrollmentUsesFrozenClassRoster() throws Exception {
    var a = login("admin");
    a.send("admin/majors", "{\"name\":\"智能制造\"}", 200);
    long major = db.queryForObject("select id from major where name='智能制造'", Long.class);
    a.send("admin/cohorts", "{\"name\":\"智造2601班\",\"major_id\":" + major + "}", 200);
    long c = db.queryForObject("select id from cohort where name='智造2601班'", Long.class);
    String offering =
        "{\"term\":\"2026-2027-2\",\"course_id\":1,\"teacher_id\":11,\"weight\":40,\"cohort_id\":"
            + c
            + "}";
    a.send("admin/offerings", offering, 400);
    String user =
        "{\"role\":\"STUDENT\",\"name\":\"测试生\",\"password\":\"Grade@2026\",\"login\":\"S101\",\"cohort_id\":"
            + c
            + "}";
    a.send("admin/accounts", user, 200);
    a.send("admin/offerings", offering, 200);
    a.send("admin/offerings", offering, 409);
    a.send("admin/accounts", user.replace("S101", "S102"), 200);
    assertEquals(
        1,
        db.queryForObject(
            "select count(*) from grade g join offering o on g.offering_id=o.id where"
                + " o.cohort_id=?",
            Integer.class,
            c));
    login("S101");
  }
}
