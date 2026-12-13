package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partenaire.Coordonnees;
import ca.vinaitsolution.telesoin.domain.partenaire.Responsable;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * Un responsable nommé par une version de la fiche d'un partenaire, à son rang (Liquibase 092), en ajout seul. Son
 * adresse n'est pas tenue : seuls son téléphone et son courriel le sont.
 */
@Entity
@Immutable
@Table(name = "partenaire_version_responsable")
public class ResponsableDePartenaireJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "version_id", nullable = false)
    private UUID version;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "rang", nullable = false)
    private int rang;

    @Column(name = "nom", length = 200, nullable = false)
    private String nom;

    @Column(name = "fonction", length = 200)
    private String fonction;

    @Column(name = "telephone", length = 40)
    private String telephone;

    @Column(name = "courriel", length = 200)
    private String courriel;

    protected ResponsableDePartenaireJpa() {
    }

    static ResponsableDePartenaireJpa de(UUID version, String etablissement, Responsable responsable, int rang) {
        ResponsableDePartenaireJpa ligne = new ResponsableDePartenaireJpa();
        ligne.identifiant = IdentifiantsDerives.derive(version, "responsable", rang);
        ligne.version = version;
        ligne.etablissement = etablissement;
        ligne.rang = rang;
        ligne.nom = responsable.nom();
        ligne.fonction = responsable.fonction();
        ligne.telephone = responsable.coordonnees().telephone();
        ligne.courriel = responsable.coordonnees().courriel();
        return ligne;
    }

    UUID version() {
        return version;
    }

    Responsable versDomaine() {
        return new Responsable(nom, fonction, new Coordonnees(null, telephone, courriel));
    }

    @Override
    public UUID getId() {
        return identifiant;
    }
}
