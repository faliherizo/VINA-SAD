package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.identite.AttenteDeLiaison;
import ca.vinaitsolution.telesoin.domain.identite.IssueDeLiaisonPreparee;
import ca.vinaitsolution.telesoin.domain.identite.LiaisonPreparee;
import ca.vinaitsolution.telesoin.domain.identite.LocataireEntra;
import ca.vinaitsolution.telesoin.domain.identite.ObjetEntra;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.SignatureDeVersion;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/**
 * Une liaison institutionnelle préparée par l'administration (ADR-0261, Liquibase 392 / 397).
 *
 * <p>Rien ne s'efface : close, la ligne garde son issue ({@code issue}), qui l'a close et quand. Un index unique
 * filtré sur les lignes sans issue porte la règle « une seule ouverte par compte ».
 */
@Entity
@Table(name = "liaison_preparee")
public class LiaisonPrepareeJpa {

    @Id
    @Column(name = "identifiant", nullable = false)
    private UUID identifiant;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "compte", length = 128, nullable = false)
    private String compte;

    @Column(name = "emetteur", length = 512, nullable = false)
    private String emetteur;

    @Column(name = "locataire", length = 36)
    private String locataire;

    @Column(name = "objet", length = 36)
    private String objet;

    @Column(name = "sujet", length = 255)
    private String sujet;

    @Column(name = "preparee_par", length = 128, nullable = false)
    private String prepareePar;

    @Column(name = "preparee_le", nullable = false)
    private Instant prepareeLe;

    @Column(name = "expire_le", nullable = false)
    private Instant expireLe;

    @Enumerated(EnumType.STRING)
    @Column(name = "issue", length = 16)
    private IssueDeLiaisonPreparee issue;

    @Column(name = "close_par", length = 128)
    private String closePar;

    @Column(name = "close_le")
    private Instant closeLe;

    protected LiaisonPrepareeJpa() {
    }

    static LiaisonPrepareeJpa de(LiaisonPreparee liaison) {
        LiaisonPrepareeJpa ligne = new LiaisonPrepareeJpa();
        AttenteDeLiaison attente = liaison.attente();
        ligne.identifiant = liaison.identifiant();
        ligne.etablissement = liaison.etablissement().code();
        ligne.compte = liaison.compte();
        ligne.emetteur = attente.emetteur();
        ligne.locataire = attente.locataire() == null ? null : attente.locataire().valeur();
        ligne.objet = attente.objet() == null ? null : attente.objet().valeur();
        ligne.sujet = attente.sujet();
        ligne.prepareePar = liaison.preparee().par();
        ligne.prepareeLe = liaison.preparee().le();
        ligne.expireLe = liaison.expireLe();
        liaison.close().ifPresent(cloture -> {
            ligne.issue = cloture.issue();
            ligne.closePar = cloture.signature().par();
            ligne.closeLe = cloture.signature().le();
        });
        return ligne;
    }

    LiaisonPreparee versDomaine() {
        AttenteDeLiaison attente = new AttenteDeLiaison(emetteur, LocataireEntra.ouAucun(locataire),
                ObjetEntra.ouAucun(objet), sujet);
        LiaisonPreparee.Cloture cloture = issue == null ? null
                : new LiaisonPreparee.Cloture(issue, new SignatureDeVersion(closePar, closeLe));
        return new LiaisonPreparee(identifiant, new IdentifiantEtablissement(etablissement), compte, attente,
                new SignatureDeVersion(prepareePar, prepareeLe), expireLe, cloture);
    }
}
