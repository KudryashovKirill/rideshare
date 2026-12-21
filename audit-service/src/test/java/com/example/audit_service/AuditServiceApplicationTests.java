package com.example.audit_service;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = "spring.datasource.url=${AUDIT_TEST_DB_URL:${SPRING_DATASOURCE_URL:jdbc:postgresql://localhost:5433/audit}}")
class AuditServiceApplicationTests {

	@Test
	void contextLoads() {
	}

}
