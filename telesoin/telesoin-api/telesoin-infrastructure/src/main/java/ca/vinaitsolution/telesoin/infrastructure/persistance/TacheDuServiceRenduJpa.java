package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.servicerendu.ServiceRendu;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/** Une tâche réalisée d'une version de service rendu (critère 7.2, Liquibase 089), en ajout seul. */
@Entity
@Immutable
@Table(name = "service_rendu_tache")
public class TacheDuServiceRenduJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "version_id", nullable = false)
    private UUID versionId;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "usager_id")
    private UUID usagerId;

    @Column(name = "tache_valeur_id", nullable = false)
    private UUID tacheValeurId;

    protected TacheDuServiceRenduJpa() {
    }

    /** La ligne de cette tâche; son identifiant de ligne n'a pas de sens au domaine, l'adaptateur le tire. */
    static TacheDuServiceRenduJpa de(ServiceRendu service, UUID ligne, UUID version, IdentifiantValeur tache) {
        TacheDuServiceRenduJpa nouvelle = new TacheDuServiceRenduJpa();
        nouvelle.identifiant = ligne;
        nouvelle.versionId = version;
        nouvelle.etablissement = service.entete().etablissement().code();
        nouvelle.usagerId = service.entete().usager().map(IdentifiantUsager::valeur).orElse(null);
        nouvelle.tacheValeurId = tache.valeur();
        return nouvelle;
    }

    UUID versionId() {
        return versionId;
    }

    IdentifiantValeur tache() {
        return new IdentifiantValeur(tacheValeurId);
    }

    @Override
    public UUID getId() {
        return identifiant;
    }
}
