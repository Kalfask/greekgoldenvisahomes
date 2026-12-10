package com.agora;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
class AgoraApplicationIT {

	@Test
	void contextLoads() {
	}

	@Test
	void deliberatelyFails() {
		org.assertj.core.api.Assertions.assertThat(1).isEqualTo(2);
	}

}
