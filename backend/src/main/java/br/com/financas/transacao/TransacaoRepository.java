package br.com.financas.transacao;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TransacaoRepository extends JpaRepository<Transacao, Long> {

    List<Transacao> findByDataBetweenOrderByDataDescIdDesc(LocalDate inicio, LocalDate fim);

    List<Transacao> findByEstabelecimento(String estabelecimento);

    List<Transacao> findByChaveIn(Collection<String> chaves);

    List<Transacao> findByPendenteTrue();

    List<Transacao> findByOrigem(String origem);

    long countByEstabelecimento(String estabelecimento);

    Optional<Transacao> findFirstByOrderByDataAsc();

    Optional<Transacao> findFirstByOrderByDataDesc();

    @Query("select distinct t.pessoa from Transacao t where t.pessoa is not null order by t.pessoa")
    List<String> pessoas();

    @Query("select distinct t.fonte from Transacao t where t.fonte is not null order by t.fonte")
    List<String> fontes();

    @Query("select t.chave from Transacao t where t.chave in :chaves")
    Set<String> chavesExistentes(@Param("chaves") Collection<String> chaves);
}
