package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partenaire.DisponibiliteDuPartenaire;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/** Une disponibilité déclarée par un partenaire (critère 8.4; ADR-0077, Liquibase 119), en ajout seul. */
@Entity
@Immutable
@Table(name = "disponibilite_partenaire")
public class DisponibiliteDuPartenaireJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "partenaire_id", nullable = false)
    private UUID partenaire;

    @Column(name = "du", nullable = false)
    private LocalDate du;

    @Column(name = "au", nullable = false)
    private LocalDate au;

    @Column(name = "places", nullable = false)
    private int places;

    @Column(name = "precision_texte", length = 500)
    private String precision;

    @Column(name = "declaree_par", length = 128, nullable = false)
    private String declareePar;

    @Column(name = "declaree_le", nullable = false)
    private Instant declareeLe;

    protected DisponibiliteDuPartenaireJpa() {
    }

    static DisponibiliteDuPartenaireJpa de(DisponibiliteDuPartenaire une) {
        DisponibiliteDuPartenaireJpa ligne = new DisponibiliteDuPartenaireJpa();
        ligne.identifiant = une.identifiant();
        ligne.etablissement = une.etablissement().code();
        ligne.partenaire = une.partenaire();
        ligne.du = une.du();
        ligne.au = une.au();
        ligne.places = une.places();
        ligne.precision = une.precision();
        ligne.declareePar = une.par();
        ligne.declareeLe = une.le();
        return ligne;
    }

    DisponibiliteDuPartenaire versDomaine() {
        return new DisponibiliteDuPartenaire(identifiant, new IdentifiantEtablissement(etablissement), partenaire, du,
                au, places, precision, declareePar, declareeLe);
    }

    @Override
    public UUID getId() {
        return identifiant;
    }
}
