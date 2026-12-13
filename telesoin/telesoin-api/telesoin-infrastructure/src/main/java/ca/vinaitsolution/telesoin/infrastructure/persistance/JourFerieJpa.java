package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.plateforme.JourFerie;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import org.hibernate.annotations.Immutable;

/**
 * Un jour férié du contrat (Liquibase 244; ADR-0192), commun à la plateforme : ni établissement, ni cloisonnement. Un
 * jour s'inscrit ou se retire, il ne se modifie pas.
 */
@Entity
@Immutable
@Table(name = "jour_ferie")
public class JourFerieJpa extends EntiteAIdentifiantAttribue<LocalDate> {

    @Id
    @Column(name = "jour")
    private LocalDate jour;

    @Column(name = "libelle", length = 120, nullable = false)
    private String libelle;

    @Column(name = "libelle_en", length = 120)
    private String libelleEn;

    @Column(name = "inscrit_par", length = 128, nullable = false)
    private String inscritPar;

    @Column(name = "inscrit_a", nullable = false)
    private Instant inscritA;

    protected JourFerieJpa() {
    }

    static JourFerieJpa de(JourFerie jourFerie) {
        JourFerieJpa ligne = new JourFerieJpa();
        ligne.jour = jourFerie.jour();
        ligne.libelle = jourFerie.libelle();
        ligne.libelleEn = jourFerie.libelleEnAnglais();
        ligne.inscritPar = jourFerie.inscription().par();
        ligne.inscritA = jourFerie.inscription().a();
        return ligne;
    }

    JourFerie versDomaine() {
        return new JourFerie(jour, libelle, libelleEn, new JourFerie.Inscription(inscritPar, inscritA));
    }

    @Override
    public LocalDate getId() {
        return jour;
    }
}
