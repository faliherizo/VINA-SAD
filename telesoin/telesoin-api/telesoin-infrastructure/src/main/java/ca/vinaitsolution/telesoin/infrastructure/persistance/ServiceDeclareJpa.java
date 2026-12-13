package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partenaire.ServiceDeclareParLePartenaire;
import ca.vinaitsolution.telesoin.domain.partenaire.ServiceDeclareParLePartenaire.Prestation;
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
 * Un service déclaré par un partenaire sous un mandat (critère 8.5; ADR-0081, Liquibase 122), en ajout seul : la
 * décision qui le reconnaît ou non s'inscrit à part ({@link DecisionSurServiceDeclareJpa}).
 */
@Entity
@Immutable
@Table(name = "service_declare_partenaire")
public class ServiceDeclareJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "mandat_id", nullable = false)
    private UUID mandat;

    @Column(name = "partenaire_id", nullable = false)
    private UUID partenaire;

    @Column(name = "usager_id", nullable = false)
    private UUID usager;

    @Column(name = "rendu", nullable = false)
    private LocalDate rendu;

    @Column(name = "duree_minutes", nullable = false)
    private int dureeMinutes;

    @Column(name = "description", length = 2000, nullable = false)
    private String description;

    @Column(name = "declare_par", length = 128, nullable = false)
    private String declarePar;

    @Column(name = "declare_le", nullable = false)
    private Instant declareLe;

    protected ServiceDeclareJpa() {
    }

    static ServiceDeclareJpa de(ServiceDeclareParLePartenaire service) {
        Prestation prestation = service.prestation();
        ServiceDeclareJpa ligne = new ServiceDeclareJpa();
        ligne.identifiant = service.identifiant();
        ligne.etablissement = service.etablissement().code();
        ligne.mandat = service.mandat();
        ligne.partenaire = service.partenaire();
        ligne.usager = service.usager().valeur();
        ligne.rendu = prestation.rendu();
        ligne.dureeMinutes = prestation.dureeEnMinutes();
        ligne.description = prestation.description();
        ligne.declarePar = service.declarePar();
        ligne.declareLe = service.declareLe();
        return ligne;
    }

    /** Le service relu, avec la décision prise sur lui s'il y en a une. */
    ServiceDeclareParLePartenaire versDomaine(DecisionSurServiceDeclareJpa decision) {
        return new ServiceDeclareParLePartenaire(identifiant, new IdentifiantEtablissement(etablissement), mandat,
                partenaire, new IdentifiantUsager(usager), new Prestation(rendu, dureeMinutes, description), declarePar,
                declareLe, Optional.ofNullable(decision).map(DecisionSurServiceDeclareJpa::versDomaine));
    }

    @Override
    public UUID getId() {
        return identifiant;
    }
}
