package com.votacao.repository;

import com.votacao.model.Voto;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

@Repository
public interface VotoRepository extends JpaRepository<Voto, Long> {

    boolean existsBySessaoIdAndAssociadoId(Long sessaoId, String associadoId);

    long countBySessaoId(Long sessaoId);

    @Query("SELECT COUNT(v) FROM Voto v WHERE v.sessao.id = :sessaoId AND v.resposta = true")
    long countSimBySessaoId(Long sessaoId);

    @Query("SELECT COUNT(v) FROM Voto v WHERE v.sessao.id = :sessaoId AND v.resposta = false")
    long countNaoBySessaoId(Long sessaoId);
}
