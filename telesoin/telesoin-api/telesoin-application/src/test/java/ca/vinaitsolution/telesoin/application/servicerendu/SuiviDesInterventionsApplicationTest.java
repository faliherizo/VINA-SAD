package ca.vinaitsolution.telesoin.application.servicerendu;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.ReferentielsDEssai;
import ca.vinaitsolution.telesoin.application.doubles.ServicesRendusEnMemoire;
import ca.vinaitsolution.telesoin.application.servicerendu.SuivreLesInterventions.Filtres;
import ca.vinaitsolution.telesoin.application.servicerendu.VuesDesServicesRendus.VueValeur;
import ca.vinaitsolution.telesoin.application.servicerendu.VuesDuSuiviDesInterventions.VueDecompte;
import ca.vinaitsolution.telesoin.application.servicerendu.VuesDuSuiviDesInterventions.VueInterventionSuivie;
import ca.vinaitsolution.telesoin.application.servicerendu.VuesDuSuiviDesInterventions.VueSuiviDesInterventions;
import ca.vinaitsolution.telesoin.domain.horaire.Intervalle;
import ca.vinaitsolution.telesoin.domain.organisation.Equipe;
import ca.vinaitsolution.telesoin.domain.organisation.ReferentielsDeLOrganisation;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.planification.ReferentielsDeLaPlanification;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.servicerendu.InterventionASuivre;
import ca.vinaitsolution.telesoin.domain.servicerendu.InterventionsASuivre;
import ca.vinaitsolution.telesoin.domain.servicerendu.ModeDeConfirmation;
import ca.vinaitsolution.telesoin.domain.servicerendu.OccurrencePrevue;
import ca.vinaitsolution.telesoin.domain.servicerendu.ReferentielsDesServicesRendus;
import ca.vinaitsolution.telesoin.domain.servicerendu.ReglesDesServicesRendus;
import ca.vinaitsolution.telesoin.domain.servicerendu.SituationALaPlanification;
import ca.vinaitsolution.telesoin.domain.usager.ConsigneSignalee;
import ca.vinaitsolution.telesoin.domain.usager.ConsignesEnVigueur;
import ca.vinaitsolution.telesoin.domain.usager.SourceUsager;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Lot E5 — critères 5.6 et 3.5 du Devis (ADR-0051) : le pilotage suit les interventions de son équipe, chacune
 * avec son état dérivé, son usager et ses consignes de sécurité en vigueur, et en lit le décompte par état.
 * Aujourd'hui : mardi 2 mars 2027, 10 h à Toronto.
 */
@DisplayName("Suivi des interventions (critères 5.6, 3.5)")
class SuiviDesInterventionsApplicationTest {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final ZoneId TORONTO = ZoneId.of("America/Toronto");
    private static final Instant MAINTENANT = Instant.parse("2027-03-02T15:00:00Z");
    private static final LocalDate HIER = LocalDate.of(2027, 3, 1);
    private static final IdentifiantEquipe SAD = new IdentifiantEquipe(new UUID(8, 1));
    private static final IdentifiantEquipe NUIT = new IdentifiantEquipe(new UUID(8, 2));
    private static final Set<String> DU_PILOTAGE = Set.of(SuivreLesInterventions.SUIVRE,
            AccesAuxServicesRendus.SAISIR, AccesAuxServicesRendus.CONSULTER);

    private final ContexteAutorisation pilote = new ContexteAutorisation("pilote", ICI, Set.of(),
            EnumSet.of(Role.ROLE_TS_PILOTAGE), DU_PILOTAGE);
    private final ContexteAutorisation piloteDeNuit = new ContexteAutorisation("pil.nuit", ICI, Set.of(),
            EnumSet.of(Role.ROLE_TS_PILOTAGE), DU_PILOTAGE).avecPortee(DU_PILOTAGE);
    private final ContexteAutorisation piloteSansEquipe = new ContexteAutorisation("pil.seul", ICI, Set.of(),
            EnumSet.of(Role.ROLE_TS_PILOTAGE), DU_PILOTAGE).avecPortee(DU_PILOTAGE);
    private final ContexteAutorisation infA = new ContexteAutorisation("inf.a", ICI, Set.of(),
            EnumSet.of(Role.ROLE_TS_INTERVENANT), Set.of(AccesAuxServicesRendus.CONSULTER));

    private final List<InterventionASuivre> planifiees = new ArrayList<>();
    private final Map<IdentifiantUsager, List<ConsigneSignalee>> consignes = new HashMap<>();
    private ReferentielsDEssai referentiels;
    private ServicesRendusEnMemoire.Occurrences occurrences;
    private ConfirmerLesServicesRendus confirmer;
    private SuivreLesInterventions suivre;
    private IdentifiantUsager louise;

    @BeforeEach
    void preparer() {
        DepotsEnMemoire.Organisation organisation = new DepotsEnMemoire.Organisation();
        organisation.enregistrerEquipe(Equipe.constituer(SAD, ICI, "UNITE-1", "Équipe SAD",
                Set.of("inf.a", "inf.b", "pilote", "inf.sans-visite")));
        organisation.enregistrerEquipe(Equipe.constituer(NUIT, ICI, "UNITE-1", "Nuit", Set.of("pil.nuit")));
        DepotsEnMemoire.Usagers usagers = new DepotsEnMemoire.Usagers();
        Usager usager = Usager.inscrire(ICI, new Usager.Identite(new NumeroAssuranceMaladie("TREL48031212"),
                "Tremblay", "Louise", LocalDate.of(1948, 3, 12), "418-555-0100", null), SourceUsager.SAISIE_MANUELLE,
                MAINTENANT, "agent");
        usagers.enregistrer(usager);
        louise = usager.identifiant();
        referentiels = new ReferentielsDEssai();
        occurrences = new ServicesRendusEnMemoire.Occurrences();
        AtomicLong compteur = new AtomicLong();
        SourcesDesServicesRendus sources = new SourcesDesServicesRendus(new ServicesRendusEnMemoire.Services(),
                new SourcesDesServicesRendus.Ailleurs(occurrences, new ServicesRendusEnMemoire.Autorisations(),
                        new ServicesRendusEnMemoire.Premieres(), organisation, usagers,
                        new ServicesRendusEnMemoire.Mandats()),
                referentiels.consultation(), etablissement -> Clock.fixed(MAINTENANT, TORONTO),
                () -> new UUID(0xE5, compteur.incrementAndGet()), etablissement -> ReglesDesServicesRendus.parDefaut());
        InterventionsASuivre planification = (contexte, equipe, membres, periode) -> planifiees.stream()
                .filter(une -> une.equipe().equals(equipe)
                        || une.intervenants().stream().anyMatch(membres::contains))
                .filter(une -> une.periode().debut().isBefore(periode.fin())
                        && une.periode().fin().isAfter(periode.debut())).toList();
        ConsignesEnVigueur enVigueur = (contexte, lesUsagers) -> consignes.entrySet().stream()
                .filter(entree -> lesUsagers.contains(entree.getKey()))
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
        confirmer = new ConfirmerLesServicesRendus(sources);
        suivre = new SuivreLesInterventions(sources, planification, enVigueur);
    }

    private IdentifiantValeur valeur(String type, String code) {
        return new IdentifiantValeur(referentiels.valeur(ICI, type, code));
    }

    /** Une occurrence planifiée, connue à la fois du suivi et de la confirmation des services rendus. */
    private UUID planifier(IdentifiantEquipe equipe, LocalDateTime debut, SituationALaPlanification situation,
                           boolean avecUsager, String... intervenants) {
        UUID occurrence = UUID.randomUUID();
        Instant depart = debut.atZone(TORONTO).toInstant();
        Intervalle periode = new Intervalle(depart, depart.plus(Duration.ofHours(1)));
        Optional<IdentifiantUsager> usager = avecUsager ? Optional.of(louise) : Optional.empty();
        IdentifiantValeur soins = valeur(ReferentielsDeLOrganisation.SERVICE_OFFERT, "SOINS_INFIRMIERS");
        planifiees.add(new InterventionASuivre(occurrence, equipe, usager,
                valeur(ReferentielsDeLaPlanification.MODE, "VISITE_A_DOMICILE"), soins, debut.toLocalDate(), periode,
                situation, false, Set.of(intervenants)));
        occurrences.prevoir(new OccurrencePrevue(occurrence, UUID.randomUUID(), ICI, equipe, usager,
                debut.toLocalDate(), periode, situation == SituationALaPlanification.ANNULEE, Set.of(intervenants),
                soins, "Domicile", Duration.ofHours(1), Optional.empty(), Optional.empty()));
        return occurrence;
    }

    private void constater(UUID occurrence, String statut) {
        boolean rendu = "REALISE".equals(statut);
        confirmer.confirmer(pilote, occurrence.toString(), new CommandeConstat(ModeDeConfirmation.SAISIE_ADMINISTRATIVE,
                "Feuille de route", referentiels.valeur(ICI, ReferentielsDesServicesRendus.STATUT, statut), null,
                rendu ? HIER.atTime(9, 0) : null, rendu ? HIER.atTime(9, 50) : null, null, null, null,
                rendu ? null : referentiels.valeur(ICI, ReferentielsDesServicesRendus.MOTIF, "USAGER_ABSENT"), null));
    }

    private static long nombre(VueSuiviDesInterventions vue, String etat) {
        return vue.decompte().stream().filter(ligne -> ligne.etat().equals(etat)).mapToLong(VueDecompte::nombre)
                .findFirst().orElseThrow();
    }

    private void planifierLaSemaine() {
        constater(planifier(SAD, HIER.atTime(9, 0), SituationALaPlanification.PREVUE, true, "inf.a"), "REALISE");
        constater(planifier(SAD, HIER.atTime(11, 0), SituationALaPlanification.PREVUE, true, "inf.b"), "REFUSE");
        planifier(SAD, HIER.atTime(13, 0), SituationALaPlanification.PREVUE, true, "inf.a");
        planifier(SAD, HIER.atTime(15, 0), SituationALaPlanification.PREVUE, false);
        planifier(SAD, HIER.atTime(16, 0), SituationALaPlanification.ANNULEE, true, "inf.b");
        planifier(SAD, HIER.plusDays(3).atTime(9, 0), SituationALaPlanification.SUSPENDUE, true, "inf.a");
        planifier(NUIT, HIER.atTime(22, 0), SituationALaPlanification.PREVUE, false, "inf.a");
        planifier(NUIT, HIER.atTime(23, 0), SituationALaPlanification.PREVUE, false, "pil.nuit");
    }

    @Test
    @DisplayName("chaque intervention de l'équipe avec son état en toutes lettres, son usager, ses consignes")
    void suivi() {
        consignes.put(louise, List.of(new ConsigneSignalee("Risque au domicile", "Chien à attacher")));
        planifierLaSemaine();

        VueSuiviDesInterventions vue = suivre.consulter(pilote, new Filtres(SAD.valeur(), HIER, HIER.plusDays(6),
                null, null));

        assertThat(vue.equipe()).isEqualTo(SAD.valeur().toString());
        assertThat(vue.equipes()).extracting(VueValeur::libelle).containsExactly("Nuit", "Équipe SAD");
        assertThat(vue.etats()).hasSize(10).first().isEqualTo(new VueValeur("PLANIFIEE", "Planifiée"));
        assertThat(vue.total()).as("l'équipe, et la nuit où un membre est assigné").isEqualTo(7);
        assertThat(vue.interventions()).extracting(VueInterventionSuivie::libelleEtat).containsExactly("Réalisée",
                "Refusée", "Planifiée", "Non assignée", "Annulée", "Planifiée", "Suspendue avec les services de l'usager");
        VueInterventionSuivie realisee = vue.interventions().getFirst();
        assertThat(realisee.debut()).isEqualTo("09:00");
        assertThat(realisee.fin()).isEqualTo("10:00");
        assertThat(realisee.mode().libelle()).isEqualTo("Visite à domicile");
        assertThat(realisee.service().libelle()).isNotBlank();
        assertThat(realisee.usager().nom()).isEqualTo("Tremblay, Louise");
        assertThat(realisee.participants()).containsExactly("inf.a");
        assertThat(realisee.statut()).isEqualTo("Realise");
        assertThat(realisee.deplacee()).isFalse();
        assertThat(realisee.consignes()).singleElement().satisfies(consigne -> {
            assertThat(consigne.categorie()).isEqualTo("Risque au domicile");
            assertThat(consigne.texte()).isEqualTo("Chien à attacher");
        });
        VueInterventionSuivie nonAssignee = vue.interventions().get(3);
        assertThat(nonAssignee.usager()).isNull();
        assertThat(nonAssignee.consignes()).isEmpty();
        assertThat(nonAssignee.statut()).isNull();
        assertThat(nombre(vue, "PLANIFIEE")).isEqualTo(2);
        assertThat(nombre(vue, "NON_ASSIGNEE")).isEqualTo(1);
        assertThat(nombre(vue, "REALISEE")).isEqualTo(1);
        assertThat(nombre(vue, "REFUSEE")).isEqualTo(1);
        assertThat(nombre(vue, "ANNULEE")).isEqualTo(1);
        assertThat(nombre(vue, "SUSPENDUE")).isEqualTo(1);
        assertThat(nombre(vue, "REPORTEE")).isZero();
        assertThat(vue.intervenants()).containsExactly("inf.a", "inf.b", "inf.sans-visite", "pilote");
    }

    @Test
    @DisplayName("se filtre par état et par intervenant; le décompte suit l'intervenant, non l'état")
    void filtres() {
        planifierLaSemaine();

        VueSuiviDesInterventions realisees = suivre.consulter(pilote, new Filtres(SAD.valeur(), HIER,
                HIER.plusDays(6), " REALISEE ", null));
        VueSuiviDesInterventions deB = suivre.consulter(pilote, new Filtres(SAD.valeur(), HIER, HIER.plusDays(6),
                "", " inf.b "));

        assertThat(realisees.etat()).isEqualTo("REALISEE");
        assertThat(realisees.interventions()).singleElement()
                .satisfies(une -> assertThat(une.etat()).isEqualTo("REALISEE"));
        assertThat(realisees.total()).isEqualTo(7);
        assertThat(deB.intervenant()).isEqualTo("inf.b");
        assertThat(deB.etat()).isNull();
        assertThat(deB.interventions()).extracting(VueInterventionSuivie::etat).containsExactly("REFUSEE", "ANNULEE");
        assertThat(deB.total()).isEqualTo(2);
        assertThat(nombre(deB, "PLANIFIEE")).isZero();
        assertThat(suivre.consulter(pilote, new Filtres(SAD.valeur(), HIER, HIER, null, "  ")).intervenant())
                .isNull();
        assertThatThrownBy(() -> suivre.consulter(pilote, new Filtres(null, null, null, "INCONNU", null)))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("INCONNU");
    }

    @Test
    @DisplayName("la période est bornée : un mois par défaut, 92 jours au plus, le premier jour avant le dernier")
    void periode() {
        planifier(SAD, HIER.minusDays(1).atTime(23, 30), SituationALaPlanification.PREVUE, true, "inf.a");

        VueSuiviDesInterventions parDefaut = suivre.consulter(pilote, new Filtres(null, null, null, null, null));

        assertThat(parDefaut.du()).isEqualTo(LocalDate.of(2027, 3, 1));
        assertThat(parDefaut.au()).isEqualTo(LocalDate.of(2027, 3, 31));
        assertThat(parDefaut.equipe()).as("la première équipe de sa portée").isEqualTo(NUIT.valeur().toString());
        assertThat(suivre.consulter(pilote, new Filtres(SAD.valeur(), null, null, null, null)).interventions())
                .as("la visite de la veille qui déborde après minuit n'est pas du mois").isEmpty();
        assertThatThrownBy(() -> suivre.consulter(pilote, new Filtres(null, HIER, HIER.plusDays(92), null, null)))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("92 jours");
        assertThatThrownBy(() -> suivre.consulter(pilote, new Filtres(null, HIER, HIER.minusDays(1), null, null)))
                .isInstanceOf(RegleMetierViolee.class);
        assertThat(suivre.consulter(pilote, new Filtres(null, HIER, HIER.plusDays(91), null, null)).au())
                .isEqualTo(HIER.plusDays(91));
    }

    @Test
    @DisplayName("refus par défaut et portée d'équipe : l'intervenant n'y a pas accès, l'autre équipe est introuvable")
    void acces() {
        planifierLaSemaine();

        assertThatThrownBy(() -> suivre.consulter(infA, new Filtres(null, null, null, null, null)))
                .isInstanceOf(AccesRefuse.class);
        assertThatThrownBy(() -> suivre.consulter(piloteDeNuit, new Filtres(SAD.valeur(), null, null, null, null)))
                .isInstanceOf(RessourceIntrouvable.class);
        assertThatThrownBy(() -> suivre.consulter(pilote, new Filtres(UUID.randomUUID(), null, null, null, null)))
                .isInstanceOf(RessourceIntrouvable.class);
        VueSuiviDesInterventions deNuit = suivre.consulter(piloteDeNuit, new Filtres(null, HIER, HIER, null, null));
        assertThat(deNuit.equipes()).extracting(VueValeur::libelle).containsExactly("Nuit");
        assertThat(deNuit.interventions()).hasSize(2);
        VueSuiviDesInterventions aucune = suivre.consulter(piloteSansEquipe, new Filtres(null, HIER, HIER, null,
                null));
        assertThat(aucune.equipe()).isNull();
        assertThat(aucune.equipes()).isEmpty();
        assertThat(aucune.interventions()).isEmpty();
        assertThat(aucune.intervenants()).isEqualTo(Collections.emptyList());
        assertThat(aucune.decompte()).hasSize(10).allSatisfy(ligne -> assertThat(ligne.nombre()).isZero());
    }
}
