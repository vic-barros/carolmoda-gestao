package br.com.carolmoda;

import java.util.TimeZone;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

import br.com.carolmoda.shared.util.Datas;

@SpringBootApplication
public class CarolmodaGestaoApplication {

	public static void main(String[] args) {
		// O relógio do sistema (ConfiguracaoDoRelogio) já usa o fuso da loja; isto vale para o resto (logs, JDBC).
		TimeZone.setDefault(TimeZone.getTimeZone(Datas.FUSO_DA_LOJA));
		SpringApplication.run(CarolmodaGestaoApplication.class, args);
	}

}
