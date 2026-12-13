package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.planification.CompetenceDIntervenant;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;
import org.hibernate.annotations.DynamicUpdate;

/**
 * Une compétence reconnue à un intervenant (critère 5.3, Liquibase 086), avec sa date de validité (US-582, Liquibase
 * 226). Reconnue de nouveau, seule sa validité se réécrit ({@link DynamicUpdate}); retirée, la ligne s'efface. Une
 * compétence n'est reconnue qu'une fois par intervenant : la base y veille ({@code uq_competence_intervenant}).
 */
@Entity
@Table(name = "competence_intervenant")
@DynamicUpdate
public class CompetenceDIntervenantJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "etablissement", length = 32, nullable = false, updatable = false)
    private String etablissement;

    @Column(name = "intervenant", length = 128, nullable = false, updatable = false)
    private String intervenant;

    @Column(name = "competence_valeur_id", nullable = false, updatable = false)
    private UUID competence;

    @Column(name = "attribuee_par", length = 128, nullable = false, updatable = false)
    private String attribueePar;

    @Column(name = "attribuee_a", nullable = false, updatable = false)
    private Instant attribueeA;

    @Column(name = "valide_jusqu_au")
    private LocalDate valideJusquau;

    protected CompetenceDIntervenantJpa() {
    }

    static CompetenceDIntervenantJpa de(UUID identifiant, CompetenceDIntervenant competence) {
        CompetenceDIntervenantJpa ligne = new CompetenceDIntervenantJpa();
        ligne.identifiant = identifiant;
        ligne.etablissement = competence.etablissement().code();
        ligne.intervenant = competence.intervenant();
        ligne.competence = competence.competence().valeur();
        ligne.attribueePar = competence.attribueePar();
        ligne.attribueeA = competence.attribueeA();
        ligne.valideJusquau = competence.valideJusquau().orElse(null);
        return ligne;
    }

    /** Reconnue de nouveau : seule sa validité change (renouvellement d'un permis, d'une formation). */
    void renouveler(Optional<LocalDate> validite) {
        valideJusquau = validite.orElse(null);
    }

    String intervenant() {
        return intervenant;
    }

    CompetenceDIntervenant versDomaine() {
        return new CompetenceDIntervenant(new IdentifiantEtablissement(etablissement), intervenant,
                new IdentifiantValeur(competence), attribueePar, attribueeA, Optional.ofNullable(valideJusquau));
    }

    @Override
    public UUID getId() {
        return identifiant;
    }
}
