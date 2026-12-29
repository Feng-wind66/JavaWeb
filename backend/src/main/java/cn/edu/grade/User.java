package cn.edu.grade;

import jakarta.servlet.http.HttpSession;

record User(long id, String login, String name, String role, String cohort) {
  boolean is(String r) {
    return role.equals(r);
  }

  static User current(HttpSession session) {
    if (session.getAttribute("user") instanceof User u) return u;
    throw new ApiError(401, "请重新登录");
  }
}
