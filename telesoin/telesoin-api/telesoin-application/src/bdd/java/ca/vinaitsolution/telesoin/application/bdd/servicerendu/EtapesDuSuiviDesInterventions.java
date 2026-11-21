package ca.vinaitsolution.telesoin.application.bdd.servicerendu;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.ReferentielsDEssai;
import ca.vinaitsolution.telesoin.application.doubles.ServicesRendusEnMemoire;
import ca.vinaitsolution.telesoin.application.servicerendu.CommandeConstat;
import ca.vinaitsolution.telesoin.application.servicerendu.ConfirmerLesServicesRendus;
import ca.vinaitsolution.telesoin.application.servicerendu.SourcesDesServicesRendus;
import ca.vinaitsolution.telesoin.application.servicerendu.SuivreLesInterventions;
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
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.planification.ReferentielsDeLaPlanification;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.servicerendu.InterventionASuivre;
import ca.vinaitsolution.telesoin.domain.servicerendu.ModeDeConfirmation;
import ca.vinaitsolution.telesoin.domain.servicerendu.OccurrencePrevue;
import ca.vinaitsolution.telesoin.domain.servicerendu.ReferentielsDesServicesRendus;
import ca.vinaitsolution.telesoin.domain.servicerendu.ReglesDesServicesRendus;
import ca.vinaitsolution.telesoin.domain.servicerendu.SituationALaPlanification;
import ca.vinaitsolution.telesoin.domain.usager.ConsigneSignalee;
import ca.vinaitsolution.telesoin.domain.usager.SourceUsager;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;

/**
 * Étapes de « Suivre les interventions d'une équipe » (US-411, lot E5, CE-01 à CE-06), sur les cas
 * d'utilisation et des doublures en mémoire des ports. Aujourd'hui : mardi 2 mars 2027, 10 h à Toronto.
 */
public class EtapesDuSuiviDesInterventions {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final ZoneId TORONTO = ZoneId.of("America/Toronto");
    private static final Instant MAINTENANT = Instant.parse("2027-03-02T15:00:00Z");
    private static final LocalDate HIER = LocalDate.of(2027, 3, 1);
    private static final IdentifiantEquipe SAD = new IdentifiantEquipe(new UUID(8, 1));

    private final ContexteAutorisation pilote = new ContexteAutorisation("pilote", ICI, Set.of(),
            EnumSet.of(Role.ROLE_TS_PILOTAGE), Set.of("services-rendus.interventions.suivre",
            "services-rendus.services.saisir", "services-rendus.services.consulter"));
    private final List<InterventionASuivre> planifiees = new ArrayList<>();
    private final Map<IdentifiantUsager, List<ConsigneSignalee>> consignes = new HashMap<>();
    private final ReferentielsDEssai referentiels = new ReferentielsDEssai();
    private final ServicesRendusEnMemoire.Occurrences occurrences = new ServicesRendusEnMemoire.Occurrences();
    private ConfirmerLesServicesRendus confirmer;
    private SuivreLesInterventions suivre;
    private IdentifiantUsager louise;
    private VueSuiviDesInterventions vue;
    private RuntimeException refus;

    private void preparer() {
        DepotsEnMemoire.Organisation organisation = new DepotsEnMemoire.Organisation();
        organisation.enregistrerEquipe(Equipe.constituer(SAD, ICI, "UNITE-1", "Équipe SAD",
                Set.of("inf.a", "inf.b", "pilote")));
        DepotsEnMemoire.Usagers usagers = new DepotsEnMemoire.Usagers();
        Usager usager = Usager.inscrire(ICI, new Usager.Identite(new NumeroAssuranceMaladie("TREL48031212"),
                "Tremblay", "Louise", LocalDate.of(1948, 3, 12), "418-555-0100", null), SourceUsager.SAISIE_MANUELLE,
                MAINTENANT, "agent");
        usagers.enregistrer(usager);
        louise = usager.identifiant();
        AtomicLong compteur = new AtomicLong();
        SourcesDesServicesRendus sources = new SourcesDesServicesRendus(new ServicesRendusEnMemoire.Services(),
                new SourcesDesServicesRendus.Ailleurs(occurrences, new ServicesRendusEnMemoire.Autorisations(),
                        new ServicesRendusEnMemoire.Premieres(), organisation, usagers,
                        new ServicesRendusEnMemoire.Mandats()),
                referentiels.consultation(), etablissement -> Clock.fixed(MAINTENANT, TORONTO),
                () -> new UUID(0xE5, compteur.incrementAndGet()), etablissement -> ReglesDesServicesRendus.parDefaut());
        confirmer = new ConfirmerLesServicesRendus(sources);
        suivre = new SuivreLesInterventions(sources, (contexte, equipe, membres, periode) -> List.copyOf(planifiees),
                (contexte, lesUsagers) -> consignes.entrySet().stream()
                        .filter(entree -> lesUsagers.contains(entree.getKey()))
                        .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue)));
    }

    private UUID planifier(int heure, SituationALaPlanification situation, boolean avecUsager, String intervenant) {
        UUID occurrence = UUID.randomUUID();
        Instant depart = HIER.atTime(heure, 0).atZone(TORONTO).toInstant();
        Intervalle periode = new Intervalle(depart, depart.plus(Duration.ofHours(1)));
        Optional<IdentifiantUsager> usager = avecUsager ? Optional.of(louise) : Optional.empty();
        Set<String> participants = intervenant == null ? Set.of() : Set.of(intervenant);
        IdentifiantValeur soins = new IdentifiantValeur(referentiels.valeur(ICI,
                ReferentielsDeLOrganisation.SERVICE_OFFERT, "SOINS_INFIRMIERS"));
        planifiees.add(new InterventionASuivre(occurrence, SAD, usager, new IdentifiantValeur(referentiels.valeur(ICI,
                ReferentielsDeLaPlanification.MODE, "VISITE_A_DOMICILE")), soins, HIER, periode, situation, false,
                participants));
        occurrences.prevoir(new OccurrencePrevue(occurrence, UUID.randomUUID(), ICI, SAD, usager, HIER, periode,
                situation == SituationALaPlanification.ANNULEE, participants, soins, "Domicile", Duration.ofHours(1),
                Optional.empty(), Optional.empty()));
        return occurrence;
    }

    private void constater(UUID occurrence, String statut) {
        boolean rendu = "REALISE".equals(statut);
        confirmer.confirmer(pilote, occurrence.toString(), new CommandeConstat(ModeDeConfirmation.SAISIE_ADMINISTRATIVE,
                "Feuille de route", referentiels.valeur(ICI, ReferentielsDesServicesRendus.STATUT, statut), null,
                rendu ? HIER.atTime(9, 0) : null, rendu ? HIER.atTime(9, 50) : null, null, null, null,
                rendu ? null : referentiels.valeur(ICI, ReferentielsDesServicesRendus.MOTIF, "USAGER_ABSENT"), null));
    }

    @Etantdonné("l'équipe SAD dont hier une visite de Louise réalisée par {string}, une visite refusée par {string}, "
            + "une coordination sans participant et une visite annulée de {string}")
    public void equipe(String realisee, String refusee, String annulee) {
        preparer();
        constater(planifier(9, SituationALaPlanification.PREVUE, true, realisee), "REALISE");
        constater(planifier(11, SituationALaPlanification.PREVUE, true, refusee), "REFUSE");
        planifier(13, SituationALaPlanification.PREVUE, false, null);
        planifier(15, SituationALaPlanification.ANNULEE, true, annulee);
    }

    @Etantdonné("Louise a la consigne {string} : {string}")
    public void consigne(String categorie, String texte) {
        consignes.put(louise, List.of(new ConsigneSignalee(categorie, texte)));
    }

    @Quand("le pilotage suit l'équipe SAD")
    public void suivre() {
        vue = suivre.consulter(pilote, new SuivreLesInterventions.Filtres(SAD.valeur(), HIER, HIER, null, null));
    }

    @Quand("le pilotage suit l'équipe SAD dans l'état {string}")
    public void dansLEtat(String etat) {
        vue = suivre.consulter(pilote, new SuivreLesInterventions.Filtres(SAD.valeur(), HIER, HIER, etat, null));
    }

    @Quand("le pilotage suit l'équipe SAD pour {string}")
    public void pour(String intervenant) {
        vue = suivre.consulter(pilote, new SuivreLesInterventions.Filtres(SAD.valeur(), HIER, HIER, null,
                intervenant));
    }

    @Quand("le pilotage suit l'équipe SAD sur {int} jours")
    public void surJours(int jours) {
        try {
            suivre.consulter(pilote, new SuivreLesInterventions.Filtres(SAD.valeur(), HIER, HIER.plusDays(jours - 1L),
                    null, null));
        } catch (RuntimeException refusee) {
            refus = refusee;
        }
    }

    @Quand("{string} ouvre le suivi des interventions")
    public void ouvre(String intervenant) {
        try {
            suivre.consulter(new ContexteAutorisation(intervenant, ICI, Set.of(), EnumSet.of(Role.ROLE_TS_INTERVENANT),
                    Set.of("services-rendus.services.consulter")), new SuivreLesInterventions.Filtres(null, null, null,
                    null, null));
        } catch (RuntimeException refusee) {
            refus = refusee;
        }
    }

    @Alors("le suivi montre les états {string}")
    public void etats(String libelles) {
        assertThat(vue.interventions()).extracting(VueInterventionSuivie::libelleEtat)
                .containsExactlyElementsOf(Arrays.stream(libelles.split(",")).map(String::strip).toList());
    }

    @Alors("le décompte du suivi compte {int} {string}, {int} {string}, {int} {string}, {int} {string} et {int} {string}")
    @SuppressWarnings("java:S107") // Une étape Gherkin reçoit chaque valeur de sa phrase.
    public void decompte(int a, String etatA, int b, String etatB, int c, String etatC, int d, String etatD, int e,
                         String etatE) {
        Map<String, Long> parEtat = vue.decompte().stream()
                .collect(Collectors.toMap(VueDecompte::etat, VueDecompte::nombre));
        assertThat(parEtat).containsEntry(etatA, (long) a).containsEntry(etatB, (long) b)
                .containsEntry(etatC, (long) c).containsEntry(etatD, (long) d).containsEntry(etatE, (long) e);
    }

    @Alors("l'intervention {string} signale la consigne {string} : {string}")
    public void signale(String etat, String categorie, String texte) {
        assertThat(vue.interventions()).filteredOn(une -> une.libelleEtat().equals(etat)).singleElement()
                .satisfies(une -> assertThat(une.consignes()).singleElement().satisfies(consigne -> {
                    assertThat(consigne.categorie()).isEqualTo(categorie);
                    assertThat(consigne.texte()).isEqualTo(texte);
                }));
    }

    @Alors("le suivi lui est refusé")
    public void refuse() {
        assertThat(refus).isInstanceOf(AccesRefuse.class);
    }

    @Alors("le suivi est refusé avec le message {string}")
    public void refuseAvec(String message) {
        assertThat(refus).isNotNull().hasMessageContaining(message);
    }
}
