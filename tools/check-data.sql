-- 空库初始化后执行，用于核对数据。业务操作会改变统计值。
SELECT role,COUNT(*) AS accounts FROM account GROUP BY role;
SELECT term,status,COUNT(*) AS sheets FROM offering GROUP BY term,status ORDER BY term,status;
SELECT COUNT(*) AS enrolled,COUNT(total) AS completed,COUNT(*)-COUNT(total) AS incomplete FROM result;
SELECT status,COUNT(*) AS requests FROM appeal GROUP BY status;
-- 以下两条查询的初始结果均为空。
SELECT o.id FROM offering o LEFT JOIN grade g ON g.offering_id=o.id
 GROUP BY o.id HAVING COUNT(g.student_id)<>20;
SELECT g.offering_id,g.student_id FROM grade g JOIN offering o ON g.offering_id=o.id
 JOIN account a ON a.id=g.student_id
 WHERE a.cohort_id<>o.cohort_id OR a.role<>'STUDENT';
