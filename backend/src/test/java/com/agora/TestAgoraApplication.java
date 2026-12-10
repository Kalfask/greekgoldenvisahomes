package com.agora;

import org.springframework.boot.SpringApplication;

public class TestAgoraApplication {

	public static void main(String[] args) {
		SpringApplication.from(AgoraApplication::main).with(TestcontainersConfiguration.class).run(args);
	}

}
