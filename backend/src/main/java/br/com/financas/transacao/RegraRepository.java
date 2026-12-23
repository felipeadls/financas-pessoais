package br.com.financas.transacao;

import org.springframework.data.jpa.repository.JpaRepository;

public interface RegraRepository extends JpaRepository<Regra, String> {
}
