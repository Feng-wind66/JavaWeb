package cn.edu.grade;

import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.transaction.support.TransactionTemplate;

@SpringBootApplication
public class GradebookApplication {
  public static void main(String[] args) {
    SpringApplication.run(GradebookApplication.class, args);
  }

  @Bean
  BCryptPasswordEncoder passwords() {
    return new BCryptPasswordEncoder();
  }

  // 建表幂等；只有空库执行示例 DML，重启时保留教师修改和复核记录。
  @Bean
  ApplicationRunner seed(JdbcTemplate db, TransactionTemplate tx) {
    return args ->
        tx.executeWithoutResult(
            s -> {
              if (db.queryForObject("select count(*) from account", Integer.class) == 0) {
                var sql = new ResourceDatabasePopulator(new ClassPathResource("db/data.sql"));
                sql.setSqlScriptEncoding("UTF-8");
                sql.execute(db.getDataSource());
              }
            });
  }
}
