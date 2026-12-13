package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.planification.Caracteristiques;
import ca.vinaitsolution.telesoin.domain.planification.FenetreHoraire;
import ca.vinaitsolution.telesoin.domain.planification.FrequenceDeRecurrence;
import ca.vinaitsolution.telesoin.domain.planification.InterventionPlanifiee;
import ca.vinaitsolution.telesoin.domain.planification.RegleDeRecurrence;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Arrays;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.hibernate.annotations.Immutable;
import org.hibernate.annotations.JdbcType;
import org.hibernate.type.descriptor.jdbc.LocalTimeJdbcType;

/**
 * Une intervention planifiée (critères 5.2, 5.3, 5.8; Liquibase 086), en ajout seul : elle ne change plus une fois
 * planifiée. Sa règle de récurrence est rangée à plat; les jours de la semaine d'une récurrence hebdomadaire, en
 * numéros ISO séparés par des virgules (1 = lundi).
 */
@Entity
@Immutable
@Table(name = "intervention_planifiee")
public class InterventionPlanifieeJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "equipe_id", nullable = false)
    private UUID equipe;

    @Column(name = "usager_id")
    private UUID usager;

    @Column(name = "service_valeur_id", nullable = false)
    private UUID service;

    @Column(name = "mode_valeur_id", nullable = false)
    private UUID mode;

    @Column(name = "priorite_valeur_id", nullable = false)
    private UUID priorite;

    @Column(name = "lieu", length = 300, nullable = false)
    private String lieu;

    @Column(name = "duree_minutes", nullable = false)
    private int dureeMinutes;

    // Heure murale liée telle quelle (ADR-0252) : sans cela, hibernate.jdbc.time_zone la décale du fuseau de la JVM.
    @Column(name = "fenetre_debut", nullable = false)
    @JdbcType(LocalTimeJdbcType.class)
    private LocalTime fenetreDebut;

    @Column(name = "fenetre_fin", nullable = false)
    @JdbcType(LocalTimeJdbcType.class)
    private LocalTime fenetreFin;

    @Column(name = "premier_jour", nullable = false)
    private LocalDate premierJour;

    @Enumerated(EnumType.STRING)
    @Column(name = "frequence", length = 16)
    private FrequenceDeRecurrence frequence;

    @Column(name = "intervalle")
    private Integer intervalle;

    @Column(name = "jours_semaine", length = 32)
    private String joursSemaine;

    @Column(name = "jusqu_au")
    private LocalDate jusquAu;

    @Column(name = "nombre")
    private Integer nombre;

    @Column(name = "demande_service_id")
    private UUID demande;

    @Column(name = "plan_intervention_id")
    private UUID plan;

    @Column(name = "creee_par", length = 128, nullable = false)
    private String creeePar;

    @Column(name = "creee_a", nullable = false)
    private Instant creeeA;

    protected InterventionPlanifieeJpa() {
    }

    static InterventionPlanifieeJpa de(InterventionPlanifiee intervention) {
        Caracteristiques caracteristiques = intervention.caracteristiques();
        InterventionPlanifieeJpa ligne = new InterventionPlanifieeJpa();
        ligne.identifiant = intervention.identifiant();
        ligne.etablissement = intervention.etablissement().code();
        ligne.equipe = intervention.equipe().valeur();
        ligne.usager = intervention.usager().map(IdentifiantUsager::valeur).orElse(null);
        ligne.service = caracteristiques.service().valeur();
        ligne.mode = caracteristiques.mode().valeur();
        ligne.priorite = caracteristiques.priorite().valeur();
        ligne.lieu = caracteristiques.lieu();
        ligne.dureeMinutes = (int) caracteristiques.duree().toMinutes();
        ligne.fenetreDebut = caracteristiques.fenetre().debut();
        ligne.fenetreFin = caracteristiques.fenetre().fin();
        ligne.premierJour = intervention.premierJour();
        intervention.recurrence().ifPresent(ligne::recurrence);
        ligne.demande = intervention.rattachement().demande().orElse(null);
        ligne.plan = intervention.rattachement().plan().orElse(null);
        ligne.creeePar = intervention.creeePar();
        ligne.creeeA = intervention.creeeA();
        return ligne;
    }

    private void recurrence(RegleDeRecurrence regle) {
        frequence = regle.frequence();
        intervalle = regle.intervalle();
        joursSemaine = regle.jours().isEmpty() ? null : regle.jours().stream().sorted()
                .map(jour -> String.valueOf(jour.getValue())).collect(Collectors.joining(","));
        jusquAu = regle.jusquAu();
        nombre = regle.nombre();
    }

    UUID identifiant() {
        return identifiant;
    }

    InterventionPlanifiee versDomaine(Set<IdentifiantValeur> competencesRequises) {
        Caracteristiques caracteristiques = new Caracteristiques(new IdentifiantValeur(service),
                new IdentifiantValeur(mode), new IdentifiantValeur(priorite), lieu, Duration.ofMinutes(dureeMinutes),
                new FenetreHoraire(fenetreDebut, fenetreFin), competencesRequises);
        return new InterventionPlanifiee(identifiant, new IdentifiantEtablissement(etablissement),
                new IdentifiantEquipe(equipe), Optional.ofNullable(usager).map(IdentifiantUsager::new),
                caracteristiques, premierJour, Optional.ofNullable(frequence).map(this::regle),
                new InterventionPlanifiee.Rattachement(Optional.ofNullable(demande), Optional.ofNullable(plan)),
                creeePar, creeeA);
    }

    private RegleDeRecurrence regle(FrequenceDeRecurrence saFrequence) {
        Set<DayOfWeek> semaine = joursSemaine == null ? Set.of() : Arrays.stream(joursSemaine.split(","))
                .map(jour -> DayOfWeek.of(Integer.parseInt(jour))).collect(Collectors.toSet());
        return new RegleDeRecurrence(saFrequence, intervalle, semaine, jusquAu, nombre);
    }

    @Override
    public UUID getId() {
        return identifiant;
    }
}
