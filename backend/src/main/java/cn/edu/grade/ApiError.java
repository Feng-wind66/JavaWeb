package cn.edu.grade;

import java.util.Map;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.*;

final class ApiError extends RuntimeException {
  final int status;

  ApiError(int status, String message) {
    super(message);
    this.status = status;
  }

  static void check(boolean ok, String message) {
    if (!ok) throw new ApiError(400, message);
  }

  static void allow(boolean ok) {
    if (!ok) throw new ApiError(403, "无权进行此操作");
  }

  static String required(String value, int max) {
    String t = value == null ? "" : value.strip();
    check(!t.isEmpty() && t.length() <= max, "请填写必填项，内容不能超过 " + max + " 个字符");
    return t;
  }
}

@RestControllerAdvice
class ErrorHandler {
  @ExceptionHandler(ApiError.class)
  ResponseEntity<?> application(ApiError e) {
    return ResponseEntity.status(e.status).body(Map.of("message", e.getMessage()));
  }

  @ExceptionHandler(DataIntegrityViolationException.class)
  ResponseEntity<?> duplicate() {
    return ResponseEntity.status(409).body(Map.of("message", "记录已存在或关联信息有误，请检查后重试"));
  }

  @ExceptionHandler(HttpMessageNotReadableException.class)
  ResponseEntity<?> invalid() {
    return ResponseEntity.badRequest().body(Map.of("message", "请求格式不正确，成绩应为 0 到 100 的整数"));
  }
}
