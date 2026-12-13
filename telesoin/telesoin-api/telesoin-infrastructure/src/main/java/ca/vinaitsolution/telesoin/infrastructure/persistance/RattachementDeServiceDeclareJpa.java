package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partenaire.ServiceDeclareParLePartenaire;
import ca.vinaitsolution.telesoin.domain.partenaire.ServicesRendusDesServicesDeclares.Rattachement;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * Le rattachement d'un service déclaré reconnu au service rendu d'une occurrence (ADR-0135, Liquibase 182), en ajout
 * seul : une fois par service reconnu (clé primaire), et un service rendu ne porte qu'une déclaration (contrainte
 * d'unicité).
 */
@Entity
@Immutable
@Table(name = "service_declare_rattache")
public class RattachementDeServiceDeclareJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "service_id")
    private UUID service;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "usager_id", nullable = false)
    private UUID usager;

    @Column(name = "occurrence_id", nullable = false)
    private UUID occurrence;

    @Column(name = "service_rendu_id", nullable = false)
    private UUID serviceRendu;

    @Column(name = "rattache_le", nullable = false)
    private Instant rattacheLe;

    protected RattachementDeServiceDeclareJpa() {
    }

    /** Le rattachement, daté de la décision qui a reconnu le service. */
    static RattachementDeServiceDeclareJpa de(ServiceDeclareParLePartenaire reconnu, Rattachement rattachement) {
        RattachementDeServiceDeclareJpa ligne = new RattachementDeServiceDeclareJpa();
        ligne.service = reconnu.identifiant();
        ligne.etablissement = reconnu.etablissement().code();
        ligne.usager = reconnu.usager().valeur();
        ligne.occurrence = rattachement.occurrence();
        ligne.serviceRendu = rattachement.serviceRendu();
        ligne.rattacheLe = reconnu.decision().orElseThrow().le();
        return ligne;
    }

    @Override
    public UUID getId() {
        return service;
    }
}
