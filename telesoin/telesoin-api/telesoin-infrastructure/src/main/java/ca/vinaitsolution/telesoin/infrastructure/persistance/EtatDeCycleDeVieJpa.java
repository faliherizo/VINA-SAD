package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.cyclevie.EtatDuCycle;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/** Un état d'une version publiée de cycle de vie, à son rang (DYN-08, Liquibase 048), en ajout seul. */
@Entity
@Immutable
@Table(name = "cycle_de_vie_etat")
@IdClass(RangDansLaVersionDuCycle.class)
public class EtatDeCycleDeVieJpa extends EntiteAIdentifiantAttribue<RangDansLaVersionDuCycle> {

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

    @Column(name = "nature", length = 40, nullable = false)
    private String nature;

    protected EtatDeCycleDeVieJpa() {
    }

    /** L'état à ce rang (à partir de 0) de la version. */
    static EtatDeCycleDeVieJpa de(UUID version, int rang, EtatDuCycle etat) {
        EtatDeCycleDeVieJpa ligne = new EtatDeCycleDeVieJpa();
        ligne.version = version;
        ligne.rang = rang;
        ligne.code = etat.code();
        ligne.libelle = etat.libelle();
        ligne.nature = etat.nature();
        return ligne;
    }

    UUID version() {
        return version;
    }

    EtatDuCycle versDomaine() {
        return new EtatDuCycle(code, libelle, nature);
    }

    @Override
    public RangDansLaVersionDuCycle getId() {
        return new RangDansLaVersionDuCycle(version, rang);
    }
}
