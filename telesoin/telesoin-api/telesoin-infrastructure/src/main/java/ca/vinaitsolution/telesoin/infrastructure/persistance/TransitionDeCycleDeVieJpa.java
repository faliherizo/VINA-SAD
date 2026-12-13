package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.cyclevie.TransitionDuCycle;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/** Une transition d'une version publiée de cycle de vie, à son rang (DYN-08, Liquibase 048), en ajout seul. */
@Entity
@Immutable
@Table(name = "cycle_de_vie_transition")
@IdClass(RangDansLaVersionDuCycle.class)
public class TransitionDeCycleDeVieJpa extends EntiteAIdentifiantAttribue<RangDansLaVersionDuCycle> {

    @Id
    @Column(name = "version_id")
    private UUID version;

    @Id
    @Column(name = "rang")
    private int rang;

    @Column(name = "code", length = 40, nullable = false)
    private String code;

    @Column(name = "libelle", length = 120, nullable = false)
    private String libelle;

    /** État de départ (colonne {@code de}). */
    @Column(name = "de", length = 40, nullable = false)
    private String depuis;

    @Column(name = "vers", length = 40, nullable = false)
    private String vers;

    @Column(name = "permission", length = 120, nullable = false)
    private String permission;

    @Column(name = "motif_exige", nullable = false)
    private boolean motifExige;

    protected TransitionDeCycleDeVieJpa() {
    }

    /** La transition à ce rang (à partir de 0) de la version. */
    static TransitionDeCycleDeVieJpa de(UUID version, int rang, TransitionDuCycle transition) {
        TransitionDeCycleDeVieJpa ligne = new TransitionDeCycleDeVieJpa();
        ligne.version = version;
        ligne.rang = rang;
        ligne.code = transition.code();
        ligne.libelle = transition.libelle();
        ligne.depuis = transition.de();
        ligne.vers = transition.vers();
        ligne.permission = transition.permission();
        ligne.motifExige = transition.motifExige();
        return ligne;
    }

    UUID version() {
        return version;
    }

    TransitionDuCycle versDomaine() {
        return new TransitionDuCycle(code, libelle, depuis, vers, permission, motifExige);
    }

    @Override
    public RangDansLaVersionDuCycle getId() {
        return new RangDansLaVersionDuCycle(version, rang);
    }
}
