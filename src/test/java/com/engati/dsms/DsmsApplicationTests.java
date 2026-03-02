package com.engati.dsms;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = {
		"dsms.script-migration.enabled=false"
})
class DsmsApplicationTests {

	@Test
	void contextLoads() {
	}

}
