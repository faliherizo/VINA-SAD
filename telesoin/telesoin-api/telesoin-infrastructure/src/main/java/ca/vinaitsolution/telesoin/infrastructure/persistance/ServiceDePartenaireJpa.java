package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/** Un service offert selon une version de la fiche d'un partenaire (Liquibase 092), en ajout seul. */
@Entity
@Immutable
@Table(name = "partenaire_version_service")
public class ServiceDePartenaireJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "version_id", nullable = false)
    private UUID version;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "service_valeur_id", nullable = false)
    private UUID service;

    protected ServiceDePartenaireJpa() {
    }

    static ServiceDePartenaireJpa de(UUID version, String etablissement, IdentifiantValeur service, int rang) {
        ServiceDePartenaireJpa ligne = new ServiceDePartenaireJpa();
        ligne.identifiant = IdentifiantsDerives.derive(version, "service", rang);
        ligne.version = version;
        ligne.etablissement = etablissement;
        ligne.service = service.valeur();
        return ligne;
    }

    UUID version() {
        return version;
    }

    IdentifiantValeur service() {
        return new IdentifiantValeur(service);
    }

    @Override
    public UUID getId() {
        return identifiant;
    }
}
