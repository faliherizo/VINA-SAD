package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.usager.ConsigneDeSecurite;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;
import org.hibernate.annotations.DynamicUpdate;
import org.hibernate.annotations.OptimisticLockType;
import org.hibernate.annotations.OptimisticLocking;

/**
 * Une consigne de sécurité (critère 3.5, Liquibase 073) : elle s'insère, puis se retire une fois. Seules les colonnes
 * du retrait se réécrivent ({@link DynamicUpdate}), et sous condition qu'elles soient encore vides : le verrou
 * optimiste porte sur les colonnes modifiées ({@link OptimisticLockType#DIRTY}), si bien qu'un retrait concurrent ne
 * touche aucune ligne. La base, sur PostgreSQL, refuse toute autre réécriture.
 */
@Entity
@Table(name = "consigne_securite")
@DynamicUpdate
@OptimisticLocking(type = OptimisticLockType.DIRTY)
public class ConsigneDeSecuriteJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "usager_id", nullable = false, updatable = false)
    private UUID usagerId;

    @Column(name = "etablissement", length = 32, nullable = false, updatable = false)
    private String etablissement;

    @Column(name = "categorie_valeur_id", nullable = false, updatable = false)
    private UUID categorie;

    @Column(name = "texte", length = 1000, nullable = false, updatable = false)
    private String texte;

    @Column(name = "debut", nullable = false, updatable = false)
    private LocalDate debut;

    @Column(name = "fin", updatable = false)
    private LocalDate fin;

    @Column(name = "auteur", length = 128, nullable = false, updatable = false)
    private String auteur;

    @Column(name = "consignee_a", nullable = false, updatable = false)
    private Instant consigneeA;

    @Column(name = "retiree_par", length = 128)
    private String retireePar;

    @Column(name = "retiree_a")
    private Instant retireeA;

    @Column(name = "motif_retrait", length = 500)
    private String motifRetrait;

    protected ConsigneDeSecuriteJpa() {
    }

    static ConsigneDeSecuriteJpa de(ConsigneDeSecurite consigne) {
        ConsigneDeSecuriteJpa ligne = new ConsigneDeSecuriteJpa();
        ligne.identifiant = consigne.identifiant();
        ligne.usagerId = consigne.usager().valeur();
        ligne.etablissement = consigne.etablissement().code();
        ligne.categorie = consigne.categorie().valeur();
        ligne.texte = consigne.texte();
        ligne.debut = consigne.debut();
        ligne.fin = consigne.fin().orElse(null);
        ligne.auteur = consigne.auteur();
        ligne.consigneeA = consigne.consigneeA();
        return ligne;
    }

    boolean estRetiree() {
        return retireeA != null;
    }

    void retirer(ConsigneDeSecurite.Retrait retrait) {
        retireePar = retrait.par();
        retireeA = retrait.le();
        motifRetrait = retrait.motif();
    }

    ConsigneDeSecurite versDomaine() {
        return new ConsigneDeSecurite(identifiant, new IdentifiantUsager(usagerId),
                new IdentifiantEtablissement(etablissement), new IdentifiantValeur(categorie), texte, debut,
                Optional.ofNullable(fin), auteur, consigneeA, Optional.ofNullable(retireeA)
                .map(le -> new ConsigneDeSecurite.Retrait(retireePar, le, motifRetrait)));
    }

    @Override
    public UUID getId() {
        return identifiant;
    }
}
