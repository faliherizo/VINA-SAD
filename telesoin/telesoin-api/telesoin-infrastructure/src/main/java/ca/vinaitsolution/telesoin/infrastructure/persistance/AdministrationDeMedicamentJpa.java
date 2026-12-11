package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.sante.AddendumDeCorrection;
import ca.vinaitsolution.telesoin.domain.sante.AdministrationDeMedicament;
import ca.vinaitsolution.telesoin.domain.sante.IssueDAdministration;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * Une administration de médicament consignée (addenda 1, Q40; Liquibase 218; ADR-0176), en ajout seul. Ses index
 * uniques garantissent qu'une prise prévue ne se documente qu'une fois et qu'une administration ne se corrige qu'une
 * fois.
 */
@Entity
@Immutable
@Table(name = "administration_de_medicament")
public class AdministrationDeMedicamentJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "usager_id", nullable = false)
    private UUID usagerId;

    @Column(name = "medicament_id", nullable = false)
    private UUID medicamentId;

    @Enumerated(EnumType.STRING)
    @Column(name = "issue", length = 16, nullable = false)
    private IssueDAdministration issue;

    @Column(name = "prevue_a")
    private Instant prevueA;

    @Column(name = "administree_a")
    private Instant administreeA;

    @Column(name = "dose", length = 120)
    private String dose;

    @Column(name = "voie_valeur_id", nullable = false)
    private UUID voieValeurId;

    @Column(name = "motif", length = 500)
    private String motif;

    @Column(name = "realise_id")
    private UUID realiseId;

    @Column(name = "corrige_id")
    private UUID corrigeId;

    @Column(name = "motif_correction", length = 500)
    private String motifCorrection;

    @Column(name = "consignee_par", length = 128, nullable = false)
    private String consigneePar;

    @Column(name = "consignee_le", nullable = false)
    private Instant consigneeLe;

    protected AdministrationDeMedicamentJpa() {
    }

    static AdministrationDeMedicamentJpa de(AdministrationDeMedicament administration) {
        AdministrationDeMedicament.Geste geste = administration.geste();
        AdministrationDeMedicamentJpa ligne = new AdministrationDeMedicamentJpa();
        ligne.identifiant = administration.identifiant();
        ligne.etablissement = administration.visee().etablissement().code();
        ligne.usagerId = administration.visee().usager().valeur();
        ligne.medicamentId = administration.visee().medicament();
        ligne.issue = geste.issue();
        ligne.prevueA = geste.prevueA().orElse(null);
        ligne.administreeA = geste.administreeA().orElse(null);
        ligne.dose = geste.dose().orElse(null);
        ligne.voieValeurId = geste.voie().valeur();
        ligne.motif = geste.motif().orElse(null);
        ligne.realiseId = administration.realise().orElse(null);
        ligne.corrigeId = administration.addendum().map(AddendumDeCorrection::corrige).orElse(null);
        ligne.motifCorrection = administration.addendum().map(AddendumDeCorrection::motif).orElse(null);
        ligne.consigneePar = administration.consignation().par();
        ligne.consigneeLe = administration.consignation().le();
        return ligne;
    }

    AdministrationDeMedicament versDomaine() {
        return new AdministrationDeMedicament(identifiant,
                new AdministrationDeMedicament.Visee(new IdentifiantUsager(usagerId),
                        new IdentifiantEtablissement(etablissement), medicamentId),
                new AdministrationDeMedicament.Geste(issue, Optional.ofNullable(prevueA),
                        Optional.ofNullable(administreeA), Optional.ofNullable(dose),
                        new IdentifiantValeur(voieValeurId), Optional.ofNullable(motif)),
                new AdministrationDeMedicament.Consignation(consigneePar, consigneeLe),
                Optional.ofNullable(realiseId),
                Optional.ofNullable(corrigeId).map(corrige -> new AddendumDeCorrection(corrige, motifCorrection)));
    }

    @Override
    public UUID getId() {
        return identifiant;
    }
}
