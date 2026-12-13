package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.conservation.ActeDeGel;
import ca.vinaitsolution.telesoin.domain.conservation.GelDeConservation;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/** La levée d'un gel de conservation (Liquibase 082; ADR-0036), en ajout seul : une seule par gel (clé primaire). */
@Entity
@Immutable
@Table(name = "levee_de_gel")
public class LeveeDeGelJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "gel")
    private UUID gel;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "motif", length = 1000, nullable = false)
    private String motif;

    @Column(name = "autorite", length = 300, nullable = false)
    private String autorite;

    @Column(name = "levee_par", length = 128, nullable = false)
    private String leveePar;

    @Column(name = "levee_a", nullable = false)
    private Instant leveeA;

    protected LeveeDeGelJpa() {
    }

    static LeveeDeGelJpa de(GelDeConservation leve, ActeDeGel levee) {
        LeveeDeGelJpa ligne = new LeveeDeGelJpa();
        ligne.gel = leve.identifiant();
        ligne.etablissement = leve.etablissement().code();
        ligne.motif = levee.motif();
        ligne.autorite = levee.autorite();
        ligne.leveePar = levee.par();
        ligne.leveeA = levee.a();
        return ligne;
    }

    ActeDeGel versDomaine() {
        return new ActeDeGel(motif, autorite, leveePar, leveeA);
    }

    @Override
    public UUID getId() {
        return gel;
    }
}
