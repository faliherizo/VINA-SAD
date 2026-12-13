package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.conservation.IssueDeLEpuration;
import ca.vinaitsolution.telesoin.domain.conservation.PaquetScelle;
import ca.vinaitsolution.telesoin.domain.conservation.RapportDEpuration.Resultat;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/** Le résultat d'un élément d'épuration, à son rang (Liquibase 082 et 132; ADR-0091, ADR-0092), en ajout seul. */
@Entity
@Immutable
@Table(name = "resultat_d_epuration")
@IdClass(RangDansLaProposition.class)
public class ResultatDEpurationJpa extends EntiteAIdentifiantAttribue<RangDansLaProposition> {

    @Id
    @Column(name = "proposition")
    private UUID proposition;

    @Id
    @Column(name = "rang")
    private int rang;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Enumerated(EnumType.STRING)
    @Column(name = "issue", length = 16, nullable = false)
    private IssueDeLEpuration issue;

    @Column(name = "detail", length = 2000, nullable = false)
    private String detail;

    @Column(name = "instruction")
    private UUID instruction;

    @Column(name = "volume")
    private Long volume;

    protected ResultatDEpurationJpa() {
    }

    static ResultatDEpurationJpa de(UUID proposition, String etablissement, Resultat resultat) {
        ResultatDEpurationJpa ligne = new ResultatDEpurationJpa();
        ligne.proposition = proposition;
        ligne.rang = resultat.rang();
        ligne.etablissement = etablissement;
        ligne.issue = resultat.issue();
        ligne.detail = resultat.detail();
        ligne.instruction = resultat.instruction().orElse(null);
        ligne.volume = resultat.volume().orElse(null);
        return ligne;
    }

    int rang() {
        return rang;
    }

    /** Un dossier archivé garde son paquet au registre des archives, sous le même rang (ADR-0092). */
    boolean estUnArchivage() {
        return issue == IssueDeLEpuration.ARCHIVE;
    }

    Resultat versDomaine(List<UUID> effaces, Optional<PaquetScelle> paquet) {
        return new Resultat(rang, issue, detail, Optional.ofNullable(instruction), Optional.ofNullable(volume), effaces,
                paquet);
    }

    @Override
    public RangDansLaProposition getId() {
        return new RangDansLaProposition(proposition, rang);
    }
}
