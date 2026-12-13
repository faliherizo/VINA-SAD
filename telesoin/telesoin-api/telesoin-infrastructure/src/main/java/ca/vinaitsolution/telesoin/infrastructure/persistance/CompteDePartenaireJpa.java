package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partenaire.CompteDePartenaire;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * Le rattachement d'un compte à un partenaire (critère 8.3; ADR-0047, Liquibase 092). Il reçoit son retrait une fois,
 * par une mise à jour conditionnelle ({@link ComptesDePartenairesRepository#retirer}); sur PostgreSQL, la base refuse
 * toute autre réécriture.
 */
@Entity
@Table(name = "partenaire_compte")
public class CompteDePartenaireJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "partenaire_id", nullable = false, updatable = false)
    private UUID partenaire;

    @Column(name = "etablissement", length = 32, nullable = false, updatable = false)
    private String etablissement;

    @Column(name = "compte", length = 128, nullable = false, updatable = false)
    private String compte;

    @Column(name = "rattache_par", length = 128, nullable = false, updatable = false)
    private String rattachePar;

    @Column(name = "rattache_le", nullable = false, updatable = false)
    private Instant rattacheLe;

    @Column(name = "retire_par", length = 128)
    private String retirePar;

    @Column(name = "retire_le")
    private Instant retireLe;

    @Column(name = "motif_retrait", length = 500)
    private String motifRetrait;

    protected CompteDePartenaireJpa() {
    }

    /** Le rattachement tel qu'il s'inscrit : sans retrait. */
    static CompteDePartenaireJpa de(CompteDePartenaire compte) {
        CompteDePartenaireJpa ligne = new CompteDePartenaireJpa();
        ligne.identifiant = compte.identifiant();
        ligne.partenaire = compte.partenaire();
        ligne.etablissement = compte.etablissement().code();
        ligne.compte = compte.compte();
        ligne.rattachePar = compte.rattachePar();
        ligne.rattacheLe = compte.rattacheLe();
        return ligne;
    }

    CompteDePartenaire versDomaine() {
        return new CompteDePartenaire(identifiant, partenaire, new IdentifiantEtablissement(etablissement), compte,
                rattachePar, rattacheLe, retirePar == null ? Optional.empty()
                : Optional.of(new CompteDePartenaire.Retrait(retirePar, retireLe, motifRetrait)));
    }

    @Override
    public UUID getId() {
        return identifiant;
    }
}
