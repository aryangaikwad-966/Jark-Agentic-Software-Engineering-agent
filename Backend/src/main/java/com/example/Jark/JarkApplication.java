package com.example.Jark;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;

@SpringBootApplication
@EnableAsync
public class JarkApplication {

	public static void main(String[] args) {
		SpringApplication.run(JarkApplication.class, args);
	}

}
