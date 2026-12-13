package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.charge.AttributionDeCas;
import ca.vinaitsolution.telesoin.domain.charge.RoleAupresDeLUsager;
import ca.vinaitsolution.telesoin.domain.charge.Trace;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * L'attribution d'un usager à un intervenant dans un rôle (critère 5.10, Liquibase 091), en ajout seul : sa fin
 * s'inscrit à part ({@link FinDAttributionDeCasJpa}), et la base, sur PostgreSQL, refuse de réécrire l'une ou l'autre.
 */
@Entity
@Immutable
@Table(name = "attribution_de_cas")
public class AttributionDeCasJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "usager_id", nullable = false)
    private UUID usagerId;

    @Column(name = "intervenant", length = 128, nullable = false)
    private String intervenant;

    @Column(name = "role_valeur_id", nullable = false)
    private UUID role;

    @Column(name = "debut", nullable = false)
    private LocalDate debut;

    @Column(name = "attribuee_par", length = 128, nullable = false)
    private String attribueePar;

    @Column(name = "attribuee_a", nullable = false)
    private Instant attribueeA;

    protected AttributionDeCasJpa() {
    }

    static AttributionDeCasJpa de(AttributionDeCas attribution) {
        AttributionDeCasJpa ligne = new AttributionDeCasJpa();
        ligne.identifiant = attribution.identifiant();
        ligne.etablissement = attribution.etablissement().code();
        ligne.usagerId = attribution.usager().valeur();
        ligne.intervenant = attribution.intervenant();
        ligne.role = attribution.role().valeur().valeur();
        ligne.debut = attribution.debut();
        ligne.attribueePar = attribution.attribuee().par();
        ligne.attribueeA = attribution.attribuee().le();
        return ligne;
    }

    UUID role() {
        return role;
    }

    AttributionDeCas versDomaine(boolean exclusif, Optional<AttributionDeCas.Fin> fin) {
        return new AttributionDeCas(identifiant, new IdentifiantEtablissement(etablissement),
                new IdentifiantUsager(usagerId), intervenant, new RoleAupresDeLUsager(new IdentifiantValeur(role),
                exclusif), debut, new Trace(attribueePar, attribueeA), fin);
    }

    @Override
    public UUID getId() {
        return identifiant;
    }
}
