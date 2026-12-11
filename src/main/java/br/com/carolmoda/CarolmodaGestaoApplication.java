package br.com.carolmoda;

import java.util.TimeZone;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class CarolmodaGestaoApplication {

	/** Fuso da loja: o fechamento do dia e os vencimentos dependem dele. */
	public static final String FUSO_HORARIO = "America/Sao_Paulo";

	public static void main(String[] args) {
		TimeZone.setDefault(TimeZone.getTimeZone(FUSO_HORARIO));
		SpringApplication.run(CarolmodaGestaoApplication.class, args);
	}

}
