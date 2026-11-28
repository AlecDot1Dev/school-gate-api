package dev.alecescasa.schoolgate;

import org.springframework.boot.SpringApplication;

public class TestSchoolGateApiApplication {

	public static void main(String[] args) {
		SpringApplication.from(SchoolGateApiApplication::main).with(TestcontainersConfiguration.class).run(args);
	}

}
