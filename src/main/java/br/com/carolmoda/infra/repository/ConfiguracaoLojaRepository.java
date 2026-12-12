package br.com.carolmoda.infra.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import br.com.carolmoda.infra.model.ConfiguracaoLoja;

public interface ConfiguracaoLojaRepository extends JpaRepository<ConfiguracaoLoja, Integer> {
}
