package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/** Un service couvert par une entente avec un partenaire (Liquibase 092), en ajout seul. */
@Entity
@Immutable
@Table(name = "entente_partenaire_service")
public class ServiceDEntenteJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "entente_id", nullable = false)
    private UUID entente;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "service_valeur_id", nullable = false)
    private UUID service;

    protected ServiceDEntenteJpa() {
    }

    static ServiceDEntenteJpa de(UUID entente, String etablissement, IdentifiantValeur service, int rang) {
        ServiceDEntenteJpa ligne = new ServiceDEntenteJpa();
        ligne.identifiant = IdentifiantsDerives.derive(entente, "service", rang);
        ligne.entente = entente;
        ligne.etablissement = etablissement;
        ligne.service = service.valeur();
        return ligne;
    }

    UUID entente() {
        return entente;
    }

    IdentifiantValeur service() {
        return new IdentifiantValeur(service);
    }

    @Override
    public UUID getId() {
        return identifiant;
    }
}
