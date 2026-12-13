package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.horaire.HoraireType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * Un secteur desservi par une version d'horaire type (critère 5.1, Liquibase 080), en ajout seul. Son identifiant est
 * dérivé de la version et du code de territoire ({@link IdentifiantsDerives}).
 */
@Entity
@Immutable
@Table(name = "horaire_type_secteur")
public class SecteurDHoraireTypeJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "horaire_id", nullable = false)
    private UUID horaire;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "code_territoire", length = 64, nullable = false)
    private String territoire;

    protected SecteurDHoraireTypeJpa() {
    }

    static SecteurDHoraireTypeJpa de(HoraireType version, String territoire) {
        SecteurDHoraireTypeJpa ligne = new SecteurDHoraireTypeJpa();
        ligne.identifiant = IdentifiantsDerives.derive(version.identifiant(), "secteur:" + territoire, 0);
        ligne.horaire = version.identifiant();
        ligne.etablissement = version.etablissement().code();
        ligne.territoire = territoire;
        return ligne;
    }

    UUID horaire() {
        return horaire;
    }

    String territoire() {
        return territoire;
    }

    @Override
    public UUID getId() {
        return identifiant;
    }
}
