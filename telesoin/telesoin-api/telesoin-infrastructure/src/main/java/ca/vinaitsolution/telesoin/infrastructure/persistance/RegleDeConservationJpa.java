package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.conservation.ActionALEcheance;
import ca.vinaitsolution.telesoin.domain.conservation.DureeDeConservation;
import ca.vinaitsolution.telesoin.domain.conservation.PointDeDepart;
import ca.vinaitsolution.telesoin.domain.conservation.RegleDeConservation;
import ca.vinaitsolution.telesoin.domain.conservation.TermesDeLaRegle;
import ca.vinaitsolution.telesoin.domain.donnees.Consignation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * Une version d'une règle du calendrier de conservation (Liquibase 082 et 132; ADR-0036, ADR-0092), en ajout seul.
 * L'unicité (établissement, catégorie, version) départage deux consignations simultanées de la même version.
 */
@Entity
@Immutable
@Table(name = "regle_de_conservation")
public class RegleDeConservationJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "categorie_valeur_id", nullable = false)
    private UUID categorieValeurId;

    @Column(name = "version", nullable = false)
    private int version;

    @Column(name = "duree_mois")
    private Integer dureeMois;

    @Column(name = "permanente", nullable = false)
    private boolean permanente;

    @Enumerated(EnumType.STRING)
    @Column(name = "point_de_depart", length = 32, nullable = false)
    private PointDeDepart pointDeDepart;

    @Column(name = "en_vigueur_le", nullable = false)
    private LocalDate enVigueurLe;

    @Column(name = "reference_d_approbation", length = 300, nullable = false)
    private String referenceDApprobation;

    @Column(name = "consignee_par", length = 128, nullable = false)
    private String consigneePar;

    @Column(name = "consignee_a", nullable = false)
    private Instant consigneeA;

    @Enumerated(EnumType.STRING)
    @Column(name = "a_l_echeance", length = 16, nullable = false)
    private ActionALEcheance aLEcheance;

    protected RegleDeConservationJpa() {
    }

    static RegleDeConservationJpa de(RegleDeConservation regle) {
        TermesDeLaRegle termes = regle.termes();
        Consignation consignation = regle.consignation();
        RegleDeConservationJpa ligne = new RegleDeConservationJpa();
        ligne.identifiant = consignation.identifiant();
        ligne.etablissement = consignation.etablissement().code();
        ligne.categorieValeurId = regle.categorie().valeur();
        ligne.version = regle.version();
        ligne.dureeMois = termes.duree().mois();
        ligne.permanente = termes.duree().permanente();
        ligne.pointDeDepart = termes.pointDeDepart();
        ligne.enVigueurLe = termes.enVigueurLe();
        ligne.referenceDApprobation = termes.referenceDApprobation();
        ligne.consigneePar = consignation.par();
        ligne.consigneeA = consignation.a();
        ligne.aLEcheance = termes.aLEcheance();
        return ligne;
    }

    RegleDeConservation versDomaine() {
        return new RegleDeConservation(
                new Consignation(identifiant, new IdentifiantEtablissement(etablissement), consigneePar, consigneeA),
                new IdentifiantValeur(categorieValeurId), version,
                new TermesDeLaRegle(new DureeDeConservation(dureeMois, permanente), pointDeDepart, enVigueurLe,
                        referenceDApprobation, aLEcheance));
    }

    @Override
    public UUID getId() {
        return identifiant;
    }
}
