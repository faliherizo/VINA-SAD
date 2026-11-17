package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.plateforme.DecisionDeLOrganisme;
import ca.vinaitsolution.telesoin.domain.plateforme.EcritDeLOrganisme;
import ca.vinaitsolution.telesoin.domain.plateforme.NatureDeLaDecisionIa;
import ca.vinaitsolution.telesoin.domain.plateforme.TraceDeSaisie;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

/** Restriction ou retrait d'une autorisation d'IA (10.26.03); jamais modifié. */
@Entity
@Table(name = "decision_autorisation_ia")
@IdClass(DecisionAutorisationIaJpa.Cle.class)
public class DecisionAutorisationIaJpa {

    @Id
    @Column(name = "autorisation")
    private UUID autorisation;

    @Id
    @Column(name = "saisie_a")
    private Instant saisieA;

    @Enumerated(EnumType.STRING)
    @Column(name = "nature", length = 16, nullable = false, updatable = false)
    private NatureDeLaDecisionIa nature;

    @Column(name = "reference", length = 200, nullable = false, updatable = false)
    private String reference;

    @Column(name = "date_ecrit", nullable = false, updatable = false)
    private LocalDate dateEcrit;

    @Column(name = "effectif_du", nullable = false, updatable = false)
    private LocalDate effectifDu;

    @Column(name = "texte", length = 4000, nullable = false, updatable = false)
    private String texte;

    @Column(name = "saisie_par", length = 128, nullable = false, updatable = false)
    private String saisiePar;

    protected DecisionAutorisationIaJpa() {
    }

    DecisionAutorisationIaJpa(UUID autorisation, DecisionDeLOrganisme decision) {
        this.autorisation = autorisation;
        this.saisieA = decision.saisie().a();
        this.nature = decision.nature();
        this.reference = decision.ecrit().reference();
        this.dateEcrit = decision.ecrit().date();
        this.effectifDu = decision.effectifDu();
        this.texte = decision.texte();
        this.saisiePar = decision.saisie().auteur();
    }

    UUID autorisation() {
        return autorisation;
    }

    DecisionDeLOrganisme versDomaine() {
        return new DecisionDeLOrganisme(nature, new EcritDeLOrganisme(reference, dateEcrit), effectifDu, texte,
                new TraceDeSaisie(saisiePar, saisieA));
    }

    /** Clé composite : une décision par autorisation et instant de saisie. */
    public static class Cle implements Serializable {
        private UUID autorisation;
        private Instant saisieA;

        public Cle() {
        }

        public Cle(UUID autorisation, Instant saisieA) {
            this.autorisation = autorisation;
            this.saisieA = saisieA;
        }

        @Override
        public boolean equals(Object autre) {
            return autre instanceof Cle c && Objects.equals(autorisation, c.autorisation)
                    && Objects.equals(saisieA, c.saisieA);
        }

        @Override
        public int hashCode() {
            return Objects.hash(autorisation, saisieA);
        }
    }
}
