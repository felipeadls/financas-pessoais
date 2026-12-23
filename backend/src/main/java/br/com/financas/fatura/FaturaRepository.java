package br.com.financas.fatura;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface FaturaRepository extends JpaRepository<Fatura, String> {

    List<Fatura> findAllByOrderByVencimentoDesc();
}
