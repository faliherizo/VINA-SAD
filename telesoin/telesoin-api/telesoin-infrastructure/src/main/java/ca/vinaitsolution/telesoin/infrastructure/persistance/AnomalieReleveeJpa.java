package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.planification.AnomalieRelevee;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Une anomalie relevée par la veille de l'agenda (critère 6.7, ADR-0117, Liquibase 158), par équipe et par empreinte.
 * Elle ne s'écrit que par {@link AnomaliesReleveesRepository} : insérée si elle est nouvelle, sinon remplacée.
 */
@Entity
@Table(name = "anomalie_relevee")
@IdClass(AnomalieReleveeJpa.Cle.class)
public class AnomalieReleveeJpa {

    @Id
    @Column(name = "etablissement", length = 32)
    private String etablissement;

    @Id
    @Column(name = "equipe_id")
    private UUID equipe;

    @Id
    @Column(name = "empreinte", length = 64)
    private String empreinte;

    @Column(name = "rang", nullable = false)
    private int rang;

    @Column(name = "resolue_le")
    private Instant resolueLe;

    @Column(name = "en_cours", nullable = false)
    private boolean enCours;

    @Column(name = "intervention_le", nullable = false)
    private Instant interventionLe;

    protected AnomalieReleveeJpa() {
    }

    AnomalieRelevee versDomaine() {
        return new AnomalieRelevee(empreinte, rang, Optional.ofNullable(resolueLe), enCours, interventionLe);
    }

    /** Clé composite : l'établissement, l'équipe et l'empreinte de l'anomalie. */
    public static class Cle implements Serializable {

        private static final long serialVersionUID = 1L;

        private String etablissement;
        private UUID equipe;
        private String empreinte;

        public Cle() {
        }

        public Cle(String etablissement, UUID equipe, String empreinte) {
            this.etablissement = etablissement;
            this.equipe = equipe;
            this.empreinte = empreinte;
        }

        @Override
        public boolean equals(Object autre) {
            return autre instanceof Cle cle && Objects.equals(etablissement, cle.etablissement)
                    && Objects.equals(equipe, cle.equipe) && Objects.equals(empreinte, cle.empreinte);
        }

        @Override
        public int hashCode() {
            return Objects.hash(etablissement, equipe, empreinte);
        }
    }
}
