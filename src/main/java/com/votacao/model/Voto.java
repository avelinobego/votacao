package com.votacao.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * Representa o voto de um associado em uma sessão de votação.
 * Cada associado pode votar apenas uma vez por sessão/pauta.
 */
@Entity
@Table(
    name = "voto",
    uniqueConstraints = @UniqueConstraint(
        name = "uq_voto_associado_sessao",
        columnNames = {"sessao_id", "associado_id"}
    )
)
@Getter
@Setter
@NoArgsConstructor
public class Voto {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "sessao_id", nullable = false)
    private SessaoVotacao sessao;

    @Column(name = "associado_id", nullable = false, length = 50)
    private String associadoId;

    /** true = Sim, false = Não */
    @Column(nullable = false)
    private Boolean resposta;

    @Column(name = "votado_em", nullable = false, updatable = false)
    private LocalDateTime votadoEm = LocalDateTime.now();

    public Voto(SessaoVotacao sessao, String associadoId, Boolean resposta) {
        this.sessao = sessao;
        this.associadoId = associadoId;
        this.resposta = resposta;
    }
}
