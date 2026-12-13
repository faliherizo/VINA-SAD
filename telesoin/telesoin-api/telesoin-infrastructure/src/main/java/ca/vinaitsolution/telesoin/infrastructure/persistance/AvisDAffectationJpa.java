package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.route.AvisDAffectation;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * Un avis d'affectation adressé à un intervenant (critère 6.5; ADR-0069, Liquibase 113), en ajout seul; sa prise de
 * connaissance s'inscrit à part ({@link PriseDeConnaissanceDAvisJpa}).
 */
@Entity
@Immutable
@Table(name = "avis_d_affectation")
public class AvisDAffectationJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "intervenant", length = 128, nullable = false)
    private String intervenant;

    @Column(name = "occurrence_id", nullable = false)
    private UUID occurrence;

    @Column(name = "debut", nullable = false)
    private Instant debut;

    @Enumerated(EnumType.STRING)
    @Column(name = "nature", length = 16, nullable = false)
    private AvisDAffectation.Nature nature;

    @Column(name = "motif", length = 600, nullable = false)
    private String motif;

    @Column(name = "par", length = 128, nullable = false)
    private String par;

    @Column(name = "le", nullable = false)
    private Instant le;

    protected AvisDAffectationJpa() {
    }

    static AvisDAffectationJpa de(AvisDAffectation avis) {
        AvisDAffectationJpa ligne = new AvisDAffectationJpa();
        ligne.identifiant = avis.identifiant();
        ligne.etablissement = avis.etablissement().code();
        ligne.intervenant = avis.intervenant();
        ligne.occurrence = avis.occurrence();
        ligne.debut = avis.debut();
        ligne.nature = avis.nature();
        ligne.motif = avis.motif();
        ligne.par = avis.par();
        ligne.le = avis.le();
        return ligne;
    }

    AvisDAffectation versDomaine(Instant prisLe) {
        return new AvisDAffectation(identifiant, new IdentifiantEtablissement(etablissement), intervenant, occurrence,
                debut, nature, motif, par, le, Optional.ofNullable(prisLe));
    }

    @Override
    public UUID getId() {
        return identifiant;
    }
}
