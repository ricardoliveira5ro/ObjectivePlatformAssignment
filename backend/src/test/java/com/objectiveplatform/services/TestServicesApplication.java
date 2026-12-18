package com.objectiveplatform.services;

import org.springframework.boot.SpringApplication;

public class TestServicesApplication {

	public static void main(String[] args) {
		SpringApplication.from(ServicesApplication::main).with(TestcontainersConfiguration.class).run(args);
	}

}
