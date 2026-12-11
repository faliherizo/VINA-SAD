package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.cyclevie.PositionDansLeCycle;
import ca.vinaitsolution.telesoin.domain.demande.DemandeDeService;
import ca.vinaitsolution.telesoin.domain.demande.NatureDeDemande;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * Une demande de services (critères 2.1 à 2.3, Liquibase 076; ADR-0229) : ce que fixe la réception ne change plus;
 * la priorité, l'échéance, l'équipe, l'intervenant, la complétude, l'état et la première intervention se mettent à
 * jour sur place. L'historique est dans {@link EvenementDeDemandeJpa}.
 */
@Entity
@Table(name = "demande_service")
public class DemandeDeServiceJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "etablissement", length = 32, nullable = false, updatable = false)
    private String etablissement;

    @Column(name = "usager_id", nullable = false, updatable = false)
    private UUID usagerId;

    @Column(name = "service_valeur_id", nullable = false, updatable = false)
    private UUID serviceValeurId;

    @Column(name = "programme_valeur_id", updatable = false)
    private UUID programmeValeurId;

    @Column(name = "code_territoire", length = 64, updatable = false)
    private String codeTerritoire;

    @Column(name = "provenance_valeur_id", nullable = false, updatable = false)
    private UUID provenanceValeurId;

    @Column(name = "priorite_valeur_id", nullable = false)
    private UUID prioriteValeurId;

    @Column(name = "objet", length = 2000, nullable = false, updatable = false)
    private String objet;

    @Column(name = "elements_manquants", length = 1000)
    private String elementsManquants;

    @Column(name = "recue_a", nullable = false, updatable = false)
    private Instant recueA;

    @Column(name = "echeance")
    private Instant echeance;

    @Column(name = "equipe_id", nullable = false)
    private UUID equipeId;

    @Column(name = "intervenant", length = 128)
    private String intervenant;

    @Column(name = "etat", length = 40, nullable = false)
    private String etat;

    @Column(name = "nature", length = 16, nullable = false)
    private String nature;

    /** La version du cycle de vie retenue à la réception : elle ne change plus. */
    @Column(name = "version_du_cycle", nullable = false, updatable = false)
    private int versionDuCycle;

    @Column(name = "premiere_intervention_a")
    private Instant premiereInterventionA;

    protected DemandeDeServiceJpa() {
    }

    /** La ligne d'une demande tout juste reçue. */
    static DemandeDeServiceJpa de(DemandeDeService demande) {
        DemandeDeService.Rattachements rattachements = demande.rattachements();
        DemandeDeServiceJpa ligne = new DemandeDeServiceJpa();
        ligne.identifiant = demande.identifiant();
        ligne.etablissement = demande.etablissement().code();
        ligne.usagerId = demande.usager().valeur();
        ligne.serviceValeurId = rattachements.service().valeur();
        ligne.programmeValeurId = rattachements.programme().map(IdentifiantValeur::valeur).orElse(null);
        ligne.codeTerritoire = rattachements.territoire().orElse(null);
        ligne.provenanceValeurId = rattachements.provenance().valeur();
        ligne.objet = demande.objet();
        ligne.recueA = demande.recueA();
        ligne.versionDuCycle = demande.position().version();
        ligne.actualiser(demande);
        return ligne;
    }

    /** Reporte ce qui change au fil du traitement; ce que fixe la réception reste tel qu'inscrit. */
    void actualiser(DemandeDeService demande) {
        prioriteValeurId = demande.priorite().valeur();
        elementsManquants = demande.elementsManquants().orElse(null);
        echeance = demande.echeance().orElse(null);
        equipeId = demande.equipe().valeur();
        intervenant = demande.intervenant().orElse(null);
        etat = demande.position().etat();
        nature = demande.nature().name();
        premiereInterventionA = demande.premiereInterventionA().orElse(null);
    }

    DemandeDeService versDomaine() {
        DemandeDeService.Priorisation priorisation = new DemandeDeService.Priorisation(
                new IdentifiantValeur(prioriteValeurId), echeance);
        IdentifiantEquipe equipe = new IdentifiantEquipe(equipeId);
        DemandeDeService.Reception reception = new DemandeDeService.Reception(identifiant,
                new IdentifiantUsager(usagerId), new IdentifiantEtablissement(etablissement),
                new DemandeDeService.Rattachements(new IdentifiantValeur(serviceValeurId),
                        Optional.ofNullable(programmeValeurId).map(IdentifiantValeur::new),
                        Optional.ofNullable(codeTerritoire), new IdentifiantValeur(provenanceValeurId)),
                priorisation, objet, elementsManquants, equipe, recueA);
        return DemandeDeService.reconstituer(reception, new DemandeDeService.EtatPersiste(priorisation, equipe,
                intervenant, elementsManquants, NatureDeDemande.valueOf(nature),
                new PositionDansLeCycle(etat, versionDuCycle), premiereInterventionA));
    }

    @Override
    public UUID getId() {
        return identifiant;
    }
}
