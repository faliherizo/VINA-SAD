package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.usager.GesteDuPersonnel;
import ca.vinaitsolution.telesoin.domain.usager.InaptitudeDeLUsager;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/**
 * L'inaptitude consignée à la fiche d'un usager (US-646, ADR-0263; Liquibase 394 / 395 / 405). Rien ne s'efface :
 * levée, la ligne garde qui l'a levée et quand.
 */
@Entity
@Table(name = "inaptitude_de_l_usager")
public class InaptitudeDeLUsagerJpa {

    @Id
    @Column(name = "identifiant", nullable = false)
    private UUID identifiant;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "usager_id", nullable = false)
    private UUID usagerId;

    @Column(name = "constatee_le", nullable = false)
    private LocalDate constateeLe;

    @Column(name = "precision_du_constat", length = 500, nullable = false)
    private String precisionDuConstat;

    @Column(name = "consignee_par", length = 128, nullable = false)
    private String consigneePar;

    @Column(name = "consignee_le", nullable = false)
    private Instant consigneeLe;

    @Column(name = "consignee_jour", nullable = false)
    private LocalDate consigneeJour;

    @Column(name = "levee_par", length = 128)
    private String leveePar;

    @Column(name = "levee_le")
    private Instant leveeLe;

    @Column(name = "levee_jour")
    private LocalDate leveeJour;

    protected InaptitudeDeLUsagerJpa() {
    }

    static InaptitudeDeLUsagerJpa de(InaptitudeDeLUsager inaptitude) {
        InaptitudeDeLUsagerJpa ligne = new InaptitudeDeLUsagerJpa();
        ligne.identifiant = inaptitude.identifiant();
        ligne.etablissement = inaptitude.etablissement().code();
        ligne.usagerId = inaptitude.usager().valeur();
        ligne.constateeLe = inaptitude.constateeLe();
        ligne.precisionDuConstat = inaptitude.precision();
        ligne.consigneePar = inaptitude.consignation().par();
        ligne.consigneeLe = inaptitude.consignation().le();
        ligne.consigneeJour = inaptitude.consignation().jour();
        inaptitude.levee().ifPresent(levee -> {
            ligne.leveePar = levee.par();
            ligne.leveeLe = levee.le();
            ligne.leveeJour = levee.jour();
        });
        return ligne;
    }

    InaptitudeDeLUsager versDomaine() {
        return InaptitudeDeLUsager.reconstituer(identifiant, new InaptitudeDeLUsager.Constat(
                        new IdentifiantUsager(usagerId), new IdentifiantEtablissement(etablissement), constateeLe,
                        precisionDuConstat), new GesteDuPersonnel(consigneePar, consigneeLe, consigneeJour),
                leveePar == null ? null : new GesteDuPersonnel(leveePar, leveeLe, leveeJour));
    }
}
