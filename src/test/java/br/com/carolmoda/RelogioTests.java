package br.com.carolmoda;

import java.time.LocalDateTime;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import com.jayway.jsonpath.JsonPath;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * O sistema inteiro anda com o relógio único: o que é gravado, as telas do dia, vencimentos, atrasos e prazo de troca.
 * Antes, testar "daqui a 40 dias" exigia mudar datas direto no banco.
 */
@Transactional
class RelogioTests extends TesteDeApi {

	long maria;

	@BeforeEach
	void preparar() throws Exception {
		enviar("/api/caixa/abrir", "{\"trocoInicial\": 100}").andExpect(status().isCreated());
		maria = id(enviar("/api/clientes", "{\"nome\": \"Maria das Dores\", \"telefone\": \"79998124410\"}"));
	}

	@Test
	void vendaEGravadaNaHoraDoRelogioEApareceNoDiaDele() throws Exception {
		relogio.irPara(LocalDateTime.of(2027, 3, 10, 10, 0));
		long venda = vender("{\"valorTotal\": 50, \"pagamentos\": [{\"forma\": \"DINHEIRO\", \"valor\": 50}]}");

		mvc.perform(get("/api/vendas/" + venda).session(sessao))
				.andExpect(jsonPath("$.registradaEm").value(org.hamcrest.Matchers.startsWith("2027-03-10T10:00")));
		mvc.perform(get("/api/vendas").session(sessao))
				.andExpect(jsonPath("$.data").value("2027-03-10"))
				.andExpect(jsonPath("$.vendas[0].id").value(venda));
	}

	@Test
	void parcelaVenceHojeEDepoisFicaVencidaComDiasDeAtraso() throws Exception {
		relogio.irPara(LocalDateTime.of(2027, 1, 15, 10, 0));
		vender("""
				{"valorTotal": 300, "clienteId": %d, "pagamentos": [{"forma": "CREDIARIO", "valor": 300}],
				 "crediario": {"parcelas": 2}}""".formatted(maria));
		extrato().andExpect(jsonPath("$.contas[0].parcelas[0].vencimento").value("2027-02-15"))
				.andExpect(jsonPath("$.contas[0].parcelas[0].situacao").value("A_VENCER"));

		relogio.irPara(LocalDateTime.of(2027, 2, 15, 9, 0));
		extrato().andExpect(jsonPath("$.contas[0].parcelas[0].situacao").value("VENCE_HOJE"));
		mvc.perform(get("/api/notificacoes/contador").session(sessao)).andExpect(jsonPath("$.vencemHoje").value(1));

		relogio.irPara(LocalDateTime.of(2027, 2, 20, 9, 0));
		extrato().andExpect(jsonPath("$.contas[0].parcelas[0].situacao").value("VENCIDA"))
				.andExpect(jsonPath("$.contas[0].parcelas[0].diasDeAtraso").value(5))
				.andExpect(jsonPath("$.contas[0].parcelas[1].situacao").value("A_VENCER"));
		mvc.perform(get("/api/notificacoes/painel").session(sessao))
				.andExpect(jsonPath("$.data").value("2027-02-20"))
				.andExpect(jsonPath("$.vencidas.length()").value(1))
				.andExpect(jsonPath("$.vencidas[0].clienteId").value(maria));
	}

	@Test
	void prazoDeTrocaContaOsDiasDoRelogio() throws Exception {
		relogio.irPara(LocalDateTime.of(2027, 1, 10, 10, 0));
		long venda = vender("{\"valorTotal\": 80, \"pagamentos\": [{\"forma\": \"PIX_CNPJ\", \"valor\": 80}]}");

		relogio.irPara(LocalDateTime.of(2027, 1, 17, 18, 0)); // 7 dias: ainda dá (prazo padrão)
		devolver(venda, "20").andExpect(status().isCreated());

		relogio.irPara(LocalDateTime.of(2027, 1, 18, 9, 0)); // 8 dias: passou
		devolver(venda, "20").andExpect(status().isUnprocessableContent())
				.andExpect(jsonPath("$.mensagem").value("Esta venda é de 10/01/2027 e já passou o prazo de troca de 7 dias."));
	}

	@Test
	void primeiroVencimentoPadraoEUmMesDepoisDoDiaDoRelogio() throws Exception {
		relogio.irPara(LocalDateTime.of(2027, 5, 31, 15, 0));
		mvc.perform(get("/api/crediario/simulacao?valor=100&parcelas=2").session(sessao))
				.andExpect(jsonPath("$[0].vencimento").value("2027-06-30"))
				.andExpect(jsonPath("$[1].vencimento").value("2027-07-30"));
	}

	// ----- apoio

	ResultActions enviar(String rota, String json) throws Exception {
		return mvc.perform(post(rota).session(sessao).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(json));
	}

	long id(ResultActions r) throws Exception {
		return ((Number) JsonPath.read(r.andReturn().getResponse().getContentAsString(), "$.id")).longValue();
	}

	long vender(String json) throws Exception {
		return id(enviar("/api/vendas", json).andExpect(status().isCreated()));
	}

	ResultActions devolver(long venda, String valor) throws Exception {
		return enviar("/api/vendas/%d/devolucoes".formatted(venda),
				"{\"valor\": %s, \"motivo\": \"Troca\", \"destino\": \"CREDITO\", \"clienteId\": %d}".formatted(valor, maria));
	}

	ResultActions extrato() throws Exception {
		return mvc.perform(get("/api/crediario/clientes/%d/extrato".formatted(maria)).session(sessao));
	}

}
