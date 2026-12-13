package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partenaire.Partenaire;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * Un partenaire inscrit au répertoire (critère 8.1; ADR-0047, Liquibase 092), en ajout seul : sa fiche se tient en
 * versions ({@link VersionDePartenaireJpa}). Sa ligne sert aussi de verrou à l'ajout d'une version.
 */
@Entity
@Immutable
@Table(name = "partenaire")
public class PartenaireJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "inscrit_par", length = 128, nullable = false)
    private String inscritPar;

    @Column(name = "inscrit_le", nullable = false)
    private Instant inscritLe;

    protected PartenaireJpa() {
    }

    /** Le partenaire, inscrit par l'auteur de sa première version, quand elle l'a été. */
    static PartenaireJpa de(Partenaire partenaire) {
        Partenaire.Version premiere = partenaire.versions().getFirst();
        PartenaireJpa ligne = new PartenaireJpa();
        ligne.identifiant = partenaire.identifiant();
        ligne.etablissement = partenaire.etablissement().code();
        ligne.inscritPar = premiere.auteur();
        ligne.inscritLe = premiere.inscriteLe();
        return ligne;
    }

    IdentifiantEtablissement etablissement() {
        return new IdentifiantEtablissement(etablissement);
    }

    @Override
    public UUID getId() {
        return identifiant;
    }
}
