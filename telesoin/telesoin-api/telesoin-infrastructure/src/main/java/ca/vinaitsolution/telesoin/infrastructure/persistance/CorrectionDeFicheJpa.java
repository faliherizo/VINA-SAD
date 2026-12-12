package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.questionnaire.CorrectionDeFiche;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * La correction d'une fiche de formulaire par une fiche corrective (critères 4.6 et 4.7, Liquibase 085), en ajout
 * seul. La base n'admet qu'une correction par fiche corrective.
 */
@Entity
@Immutable
@Table(name = "fiche_correction")
public class CorrectionDeFicheJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "usager_id", nullable = false)
    private UUID usagerId;

    @Column(name = "fiche_corrigee", nullable = false)
    private UUID ficheCorrigee;

    @Column(name = "fiche_corrective", nullable = false)
    private UUID ficheCorrective;

    @Column(name = "motif", length = 512)
    private String motif;

    @Column(name = "auteur", length = 128, nullable = false)
    private String auteur;

    @Column(name = "consignee_a", nullable = false)
    private Instant consigneeA;

    protected CorrectionDeFicheJpa() {
    }

    static CorrectionDeFicheJpa de(CorrectionDeFiche correction) {
        CorrectionDeFicheJpa ligne = new CorrectionDeFicheJpa();
        ligne.identifiant = correction.identifiant();
        ligne.etablissement = correction.etablissement().code();
        ligne.usagerId = correction.usager().valeur();
        ligne.ficheCorrigee = correction.ficheCorrigee();
        ligne.ficheCorrective = correction.ficheCorrective();
        ligne.motif = correction.motif();
        ligne.auteur = correction.auteur();
        ligne.consigneeA = correction.consigneeA();
        return ligne;
    }

    CorrectionDeFiche versDomaine() {
        return new CorrectionDeFiche(identifiant, new IdentifiantEtablissement(etablissement),
                new IdentifiantUsager(usagerId), ficheCorrigee, ficheCorrective, motif, auteur, consigneeA);
    }

    @Override
    public UUID getId() {
        return identifiant;
    }
}
