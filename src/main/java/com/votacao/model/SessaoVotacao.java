package com.votacao.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * Representa a sessão de votação aberta para uma pauta específica.
 * Cada pauta pode ter no máximo uma sessão de votação.
 */
@Entity
@Table(name = "sessao_votacao")
@Getter
@Setter
@NoArgsConstructor
public class SessaoVotacao {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "pauta_id", nullable = false, unique = true)
    private Pauta pauta;

    @Column(nullable = false)
    private LocalDateTime abertura = LocalDateTime.now();

    @Column(nullable = false)
    private LocalDateTime encerramento;

    public SessaoVotacao(Pauta pauta, LocalDateTime encerramento) {
        this.pauta = pauta;
        this.encerramento = encerramento;
    }

    /** Retorna verdadeiro se a sessão ainda está aberta no momento atual. */
    public boolean isAberta() {
        return LocalDateTime.now().isBefore(encerramento);
    }
}
