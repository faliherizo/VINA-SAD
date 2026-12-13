package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.cles.EvenementDeCle;
import ca.vinaitsolution.telesoin.domain.cles.NatureDEvenementDeCle;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/** Un événement du cycle de vie des clés (Devis 16.10, ADR-0060, Liquibase 104 / 291), en ajout seul. */
@Entity
@Immutable
@Table(name = "registre_des_cles")
public class EvenementDeCleJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "nature", length = 16, nullable = false)
    private String nature;

    @Column(name = "version_de_cle", length = 500)
    private String versionDeCle;

    @Column(name = "par", length = 128, nullable = false)
    private String par;

    @Column(name = "le", nullable = false)
    private Instant le;

    @Column(name = "motif", length = 500, nullable = false)
    private String motif;

    protected EvenementDeCleJpa() {
    }

    static EvenementDeCleJpa de(EvenementDeCle evenement) {
        EvenementDeCleJpa ligne = new EvenementDeCleJpa();
        ligne.identifiant = evenement.identifiant();
        ligne.etablissement = evenement.etablissement().code();
        ligne.nature = evenement.nature().name();
        ligne.versionDeCle = evenement.versionDeCle();
        ligne.par = evenement.par();
        ligne.le = evenement.le();
        ligne.motif = evenement.motif();
        return ligne;
    }

    EvenementDeCle versDomaine() {
        return new EvenementDeCle(identifiant, new IdentifiantEtablissement(etablissement),
                NatureDEvenementDeCle.valueOf(nature), versionDeCle, par, le, motif);
    }

    @Override
    public UUID getId() {
        return identifiant;
    }
}
