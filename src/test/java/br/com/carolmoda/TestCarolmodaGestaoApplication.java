package br.com.carolmoda;

import org.springframework.boot.SpringApplication;

public class TestCarolmodaGestaoApplication {

	public static void main(String[] args) {
		SpringApplication.from(CarolmodaGestaoApplication::main).with(TestcontainersConfiguration.class).run(args);
	}

}
