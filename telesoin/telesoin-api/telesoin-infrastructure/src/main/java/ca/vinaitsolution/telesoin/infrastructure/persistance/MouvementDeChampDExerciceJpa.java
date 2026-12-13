package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.exercice.MouvementDExercice;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.SignatureDeVersion;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * Un mouvement du registre des champs d'exercice d'un compte (critère 4.1, Liquibase 085), en ajout seul. Son rang
 * ordonne les mouvements du compte; la contrainte {@code uq_champ_d_exercice_mouvement_rang} refuse un rang disputé.
 */
@Entity
@Immutable
@Table(name = "champ_d_exercice_mouvement")
public class MouvementDeChampDExerciceJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "compte", length = 128, nullable = false)
    private String compte;

    @Column(name = "champ_valeur_id", nullable = false)
    private UUID champ;

    @Column(name = "attribution", nullable = false)
    private boolean attribution;

    @Column(name = "inscrit_par", length = 128, nullable = false)
    private String inscritPar;

    @Column(name = "inscrit_a", nullable = false)
    private Instant inscritA;

    @Column(name = "rang", nullable = false)
    private long rang;

    protected MouvementDeChampDExerciceJpa() {
    }

    /** Le mouvement inscrit à ce rang parmi ceux du compte. */
    static MouvementDeChampDExerciceJpa de(UUID identifiant, MouvementDExercice mouvement, long rang) {
        MouvementDeChampDExerciceJpa ligne = new MouvementDeChampDExerciceJpa();
        ligne.identifiant = identifiant;
        ligne.etablissement = mouvement.etablissement().code();
        ligne.compte = mouvement.compte();
        ligne.champ = mouvement.champ().valeur();
        ligne.attribution = mouvement.attribution();
        ligne.inscritPar = mouvement.signature().par();
        ligne.inscritA = mouvement.signature().le();
        ligne.rang = rang;
        return ligne;
    }

    MouvementDExercice versDomaine() {
        return new MouvementDExercice(new IdentifiantEtablissement(etablissement), compte, new IdentifiantValeur(champ),
                attribution, new SignatureDeVersion(inscritPar, inscritA));
    }

    @Override
    public UUID getId() {
        return identifiant;
    }
}
