package ca.vinaitsolution.telesoin.infrastructure.persistance;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/** Un territoire desservi selon une version de la fiche d'un partenaire (Liquibase 092), en ajout seul. */
@Entity
@Immutable
@Table(name = "partenaire_version_territoire")
public class TerritoireDePartenaireJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "version_id", nullable = false)
    private UUID version;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "territoire", length = 64, nullable = false)
    private String territoire;

    protected TerritoireDePartenaireJpa() {
    }

    static TerritoireDePartenaireJpa de(UUID version, String etablissement, String territoire, int rang) {
        TerritoireDePartenaireJpa ligne = new TerritoireDePartenaireJpa();
        ligne.identifiant = IdentifiantsDerives.derive(version, "territoire", rang);
        ligne.version = version;
        ligne.etablissement = etablissement;
        ligne.territoire = territoire;
        return ligne;
    }

    UUID version() {
        return version;
    }

    String territoire() {
        return territoire;
    }

    @Override
    public UUID getId() {
        return identifiant;
    }
}
