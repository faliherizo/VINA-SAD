package ca.vinaitsolution.telesoin.application.planification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.FicheUsagerEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.ReferentielsDEssai;
import ca.vinaitsolution.telesoin.application.planification.ReleveDesHoraires.VueRendezVous;
import ca.vinaitsolution.telesoin.application.planification.ReleverLesHoraires.DemandeDeReleve;
import ca.vinaitsolution.telesoin.application.planification.ReleverLesHoraires.SourcesDuReleve;
import ca.vinaitsolution.telesoin.domain.organisation.ReferentielsDeLOrganisation;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.planification.AutorisationDeReleve;
import ca.vinaitsolution.telesoin.domain.planification.FenetreDeReleve;
import ca.vinaitsolution.telesoin.domain.planification.PageDeReleve;
import ca.vinaitsolution.telesoin.domain.planification.ReferentielsDeLaPlanification;
import ca.vinaitsolution.telesoin.domain.planification.RendezVousPlanifie;
import ca.vinaitsolution.telesoin.domain.planification.RendezVousPlanifie.Affectation;
import ca.vinaitsolution.telesoin.domain.planification.StatutAuReleve;
import ca.vinaitsolution.telesoin.domain.planification.TacheAssociee;
import ca.vinaitsolution.telesoin.domain.planification.TrancheDeRendezVous;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.usager.AdresseDeLUsager;
import ca.vinaitsolution.telesoin.domain.usager.ContenuDeLaFiche;
import ca.vinaitsolution.telesoin.domain.usager.FicheUsager;
import ca.vinaitsolution.telesoin.domain.usager.ReferentielsDeLaFiche;
import ca.vinaitsolution.telesoin.domain.usager.SourceUsager;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

@DisplayName("Relever les horaires (critère 17.6, addenda no 3; ADR-0230)")
class ReleverLesHorairesTest {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final ZoneId TORONTO = ZoneId.of("America/Toronto");
    /** Le 11 décembre 2026, 10 h à Québec. */
    private static final Instant MAINTENANT = Instant.parse("2026-12-11T15:00:00Z");
    private static final ContexteAutorisation CLIENT = ContexteAutorisation.systeme(ICI);
    private static final AutorisationDeReleve ACCORDEE = new AutorisationDeReleve(ICI, "releve-capitale");

    private final ReferentielsDEssai referentiels = new ReferentielsDEssai();
    private final DepotsEnMemoire.Usagers usagers = new DepotsEnMemoire.Usagers();
    private final FicheUsagerEnMemoire.Fiches fiches = new FicheUsagerEnMemoire.Fiches(usagers,
            new FicheUsagerEnMemoire.Historique());
    private final List<TacheAssociee> taches = new ArrayList<>();
    private final List<FenetreDeReleve> fenetresDemandees = new ArrayList<>();
    private final List<PageDeReleve> pagesDemandees = new ArrayList<>();
    private final IdentifiantEquipe nord = new IdentifiantEquipe(UUID.randomUUID());
    private TrancheDeRendezVous tranche = new TrancheDeRendezVous(List.of(), 0);
    private ReleverLesHoraires relever;
    private IdentifiantUsager louise;
    private IdentifiantUsager paul;

    @BeforeEach
    void preparer() {
        louise = inscrire("TREL48031212", "Tremblay", "Louise");
        paul = inscrire("GAGP48531216", "Gagnon", "Paul");
        SourcesDeLaPlanification sources = new SourcesDeLaPlanification(null, null, null,
                referentiels.consultation(), etablissement -> Clock.fixed(MAINTENANT, TORONTO), UUID::randomUUID, null,
                new SourcesDeLaPlanification.Dossiers(usagers, null, null, null, null));
        relever = new ReleverLesHoraires(sources, new SourcesDuReleve((contexte, fenetre, page) -> {
            fenetresDemandees.add(fenetre);
            pagesDemandees.add(page);
            return tranche;
        }, (contexte, lesUsagers) -> taches.stream().filter(tache -> lesUsagers.contains(tache.usager())).toList(),
                fiches, new ReglagesDuReleve(1, 14, 500)));
    }

    private IdentifiantUsager inscrire(String nam, String nom, String prenom) {
        Usager usager = Usager.inscrire(ICI, new Usager.Identite(new NumeroAssuranceMaladie(nam), nom, prenom,
                LocalDate.of(1948, 3, 12), "418-555-0100", null), SourceUsager.SAISIE_MANUELLE, MAINTENANT, "agent");
        usagers.enregistrer(usager);
        return usager.identifiant();
    }

    private IdentifiantValeur valeur(String type, String code) {
        return new IdentifiantValeur(referentiels.valeur(ICI, type, code));
    }

    private AdresseDeLUsager adresse(String civique, boolean lieuDePrestation) {
        return new AdresseDeLUsager(valeur(ReferentielsDeLaFiche.TYPE_D_ADRESSE, "DOMICILE"), civique,
                Optional.of("app. 3"), "Québec", Optional.of("QC"), Optional.of("G1R2B5"), lieuDePrestation,
                Optional.of("Sonner deux fois"));
    }

    private void ficher(IdentifiantUsager usager, AdresseDeLUsager... adresses) {
        fiches.contenu.put(usager, new FicheUsager(usager, ICI, 1, new ContenuDeLaFiche(Optional.empty(),
                Optional.empty(), Optional.empty(), List.of(adresses), List.of(), List.of())));
    }

    private RendezVousPlanifie visite(Optional<IdentifiantUsager> usager, String debut, StatutAuReleve statut,
                                      IdentifiantValeur service, Affectation... affectations) {
        Instant instant = Instant.parse(debut);
        return new RendezVousPlanifie(UUID.randomUUID(), UUID.randomUUID(), instant.atZone(TORONTO).toLocalDate(),
                instant, instant.plusSeconds(45 * 60), statut, new RendezVousPlanifie.Equipe(nord, "Secteur Nord"),
                usager, new RendezVousPlanifie.Prestation(service,
                valeur(ReferentielsDeLaPlanification.MODE, "VISITE_A_DOMICILE"), "12, rue des Érables, Québec"),
                List.of(affectations));
    }

    private IdentifiantValeur soins() {
        return valeur(ReferentielsDeLOrganisation.SERVICE_OFFERT, "SOINS_INFIRMIERS");
    }

    @Nested
    @DisplayName("Contenu d'une page")
    class Contenu {

        @Test
        @DisplayName("chaque rendez-vous dit sa date, ses heures au fuseau de l'établissement, son statut et ses affectations")
        void datesHeuresEtAffectations() {
            tranche = new TrancheDeRendezVous(List.of(visite(Optional.of(louise), "2026-12-11T14:00:00Z",
                    StatutAuReleve.DEPLACE, soins(), new Affectation("inf.tremblay", Optional.of("Julie Tremblay")),
                    new Affectation("inf.inconnue", Optional.empty()))), 1);

            ReleveDesHoraires releve = relever.relever(CLIENT, ACCORDEE, DemandeDeReleve.ORDINAIRE);

            assertThat(releve.format()).isEqualTo("telesoin.releve-des-horaires");
            assertThat(releve.version()).isEqualTo("1.0");
            assertThat(releve.etablissement()).isEqualTo(ICI.code());
            assertThat(releve.client()).isEqualTo("releve-capitale");
            assertThat(releve.produitLe()).isEqualTo(MAINTENANT);
            assertThat(releve.fuseau()).isEqualTo("America/Toronto");
            VueRendezVous vue = releve.rendezVous().get(0);
            assertThat(vue.date()).isEqualTo("2026-12-11");
            assertThat(vue.debut()).isEqualTo("09:00");
            assertThat(vue.fin()).isEqualTo("09:45");
            assertThat(vue.horodatageDebut()).isEqualTo("2026-12-11T09:00:00-05:00");
            assertThat(vue.horodatageFin()).isEqualTo("2026-12-11T09:45:00-05:00");
            assertThat(vue.dureeMinutes()).isEqualTo(45);
            assertThat(vue.statut()).isEqualTo("DEPLACE");
            assertThat(vue.libelleStatut()).isEqualTo("Déplacé");
            assertThat(vue.equipe().libelle()).isEqualTo("Secteur Nord");
            assertThat(vue.affectations()).extracting(ReleveDesHoraires.VueAffectation::intervenant,
                    ReleveDesHoraires.VueAffectation::nom).containsExactly(
                    org.assertj.core.groups.Tuple.tuple("inf.tremblay", "Julie Tremblay"),
                    org.assertj.core.groups.Tuple.tuple("inf.inconnue", null));
            assertThat(vue.lieu()).isEqualTo("12, rue des Érables, Québec");
            assertThat(vue.service().code()).isEqualTo("SOINS_INFIRMIERS");
            assertThat(vue.service().libelle()).isNotBlank();
            assertThat(vue.mode().code()).isEqualTo("VISITE_A_DOMICILE");
        }

        @Test
        @DisplayName("l'usager vient avec son nom, son lieu de prestation et ses tâches ouvertes par échéance")
        void usagerAdresseEtTaches() {
            ficher(louise, adresse("1, rue Postale", false), adresse("12, rue des Érables", true));
            ficher(paul, adresse("40, avenue Cartier", false));
            Instant demain = MAINTENANT.plusSeconds(86_400);
            taches.add(new TacheAssociee(UUID.randomUUID(), louise, "Renouveler l'ordonnance", demain, "A_FAIRE",
                    Optional.of("inf.tremblay")));
            taches.add(new TacheAssociee(UUID.randomUUID(), paul, "Appeler la fille", demain, "EN_COURS",
                    Optional.empty()));
            tranche = new TrancheDeRendezVous(List.of(visite(Optional.of(louise), "2026-12-11T14:00:00Z",
                    StatutAuReleve.PREVU, soins()), visite(Optional.of(paul), "2026-12-12T14:00:00Z",
                    StatutAuReleve.ANNULE, soins())), 2);

            List<VueRendezVous> vues = relever.relever(CLIENT, ACCORDEE, null).rendezVous();

            ReleveDesHoraires.VueUsager lue = vues.get(0).usager();
            assertThat(lue.nom()).isEqualTo("Tremblay");
            assertThat(lue.prenom()).isEqualTo("Louise");
            assertThat(lue.adresse().adresseCivique()).as("le lieu de prestation l'emporte").isEqualTo("12, rue des Érables");
            assertThat(lue.adresse().enClair()).isEqualTo("12, rue des Érables, app. 3, Québec (QC), G1R 2B5");
            assertThat(lue.adresse().indications()).isEqualTo("Sonner deux fois");
            assertThat(vues.get(0).taches()).singleElement().satisfies(tache -> {
                assertThat(tache.libelle()).isEqualTo("Renouveler l'ordonnance");
                assertThat(tache.echeance()).isEqualTo("2026-12-12T10:00:00-05:00");
                assertThat(tache.etat()).isEqualTo("A_FAIRE");
                assertThat(tache.assigneeA()).isEqualTo("inf.tremblay");
            });
            assertThat(vues.get(1).usager().adresse().adresseCivique()).as("à défaut, la première adresse")
                    .isEqualTo("40, avenue Cartier");
            assertThat(vues.get(1).libelleStatut()).isEqualTo("Annulé");
            assertThat(vues.get(1).taches()).singleElement().extracting(ReleveDesHoraires.VueTache::assigneeA)
                    .isNull();
        }

        @Test
        @DisplayName("une rencontre sans usager, un usager sans fiche ni registre, un service retiré : rien n'est inventé")
        void absences() {
            IdentifiantUsager inconnu = new IdentifiantUsager(UUID.randomUUID());
            IdentifiantValeur retire = new IdentifiantValeur(UUID.randomUUID());
            tranche = new TrancheDeRendezVous(List.of(visite(Optional.empty(), "2026-12-11T14:00:00Z",
                    StatutAuReleve.SUSPENDU, soins()), visite(Optional.of(inconnu), "2026-12-11T15:00:00Z",
                    StatutAuReleve.PREVU, retire), visite(Optional.of(paul), "2026-12-11T16:00:00Z",
                    StatutAuReleve.PREVU, soins())), 3);

            List<VueRendezVous> vues = relever.relever(CLIENT, ACCORDEE, DemandeDeReleve.ORDINAIRE).rendezVous();

            assertThat(vues.get(0).usager()).isNull();
            assertThat(vues.get(0).taches()).isEmpty();
            assertThat(vues.get(0).libelleStatut()).isEqualTo("Suspendu");
            assertThat(vues.get(1).usager().nom()).isNull();
            assertThat(vues.get(1).usager().adresse()).isNull();
            assertThat(vues.get(1).service().code()).isEqualTo(retire.valeur().toString());
            assertThat(vues.get(1).service().libelle()).isNull();
            assertThat(vues.get(2).usager().adresse()).as("une fiche sans adresse").isNull();
            assertThat(vues.get(2).libelleStatut()).isEqualTo("Prévu");
        }
    }

    @Nested
    @DisplayName("Fenêtre et pages")
    class FenetreEtPages {

        @Test
        @DisplayName("par défaut : de la veille à quatorze jours, première page de la taille réglée")
        void parDefaut() {
            ReleveDesHoraires releve = relever.relever(CLIENT, ACCORDEE, DemandeDeReleve.ORDINAIRE);

            assertThat(fenetresDemandees).containsExactly(new FenetreDeReleve(LocalDate.parse("2026-12-10"),
                    LocalDate.parse("2026-12-25")));
            assertThat(pagesDemandees).containsExactly(new PageDeReleve(0, 500));
            assertThat(releve.fenetre().du()).isEqualTo("2026-12-10");
            assertThat(releve.fenetre().au()).isEqualTo("2026-12-25");
            assertThat(releve.page()).isEqualTo(new ReleveDesHoraires.Pagination(0, 500, 0, 0, 1, false));
            assertThat(releve.rendezVous()).isEmpty();
        }

        @Test
        @DisplayName("les bornes et la page demandées passent telles quelles; la pagination dit s'il reste une page")
        void demandees() {
            tranche = new TrancheDeRendezVous(List.of(visite(Optional.empty(), "2026-12-20T14:00:00Z",
                    StatutAuReleve.PREVU, soins())), 2501);

            ReleveDesHoraires premiere = relever.relever(CLIENT, ACCORDEE, new DemandeDeReleve(
                    LocalDate.parse("2026-12-15"), LocalDate.parse("2027-01-15"), 1, 1000));
            ReleveDesHoraires derniere = relever.relever(CLIENT, ACCORDEE, new DemandeDeReleve(null,
                    LocalDate.parse("2026-12-31"), 2, 1000));

            assertThat(fenetresDemandees).containsExactly(new FenetreDeReleve(LocalDate.parse("2026-12-15"),
                    LocalDate.parse("2027-01-15")), new FenetreDeReleve(LocalDate.parse("2026-12-10"),
                    LocalDate.parse("2026-12-31")));
            assertThat(premiere.page()).isEqualTo(new ReleveDesHoraires.Pagination(1, 1000, 1, 2501, 3, true));
            assertThat(derniere.page().suivante()).isFalse();
            assertThat(premiere.precisionAuJournal()).isEqualTo("client releve-capitale · du 2026-12-15 au "
                    + "2027-01-15 · page 2 sur 3 · 1 rendez-vous sur 2501");
        }

        @Test
        @DisplayName("une fenêtre de plus de 93 jours ou une page hors bornes est refusée, sans lecture")
        void horsBornes() {
            assertThatThrownBy(() -> relever.relever(CLIENT, ACCORDEE, new DemandeDeReleve(
                    LocalDate.parse("2026-01-01"), LocalDate.parse("2026-12-31"), null, null)))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> relever.relever(CLIENT, ACCORDEE, new DemandeDeReleve(null, null, 0, 6000)))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThat(pagesDemandees).isEmpty();
        }
    }

    @Test
    @DisplayName("une autorisation accordée par un autre établissement est refusée, sans rien lire")
    void autreEtablissement() {
        AutorisationDeReleve dAilleurs = new AutorisationDeReleve(new IdentifiantEtablissement("SQ-ES"), "releve-es");

        assertThatThrownBy(() -> relever.relever(CLIENT, dAilleurs, DemandeDeReleve.ORDINAIRE))
                .isInstanceOf(AccesRefuse.class);
        assertThat(pagesDemandees).isEmpty();
    }

    @Nested
    @DisplayName("Réglages du relevé")
    class Reglages {

        @Test
        @DisplayName("par défaut : la veille, quatorze jours, mille par page; des sources sans réglage les prennent")
        void parDefaut() {
            assertThat(ReglagesDuReleve.PAR_DEFAUT).isEqualTo(new ReglagesDuReleve(1, 14, 1000));
            assertThat(new SourcesDuReleve((c, f, p) -> null, (c, u) -> List.of(), fiches, null).reglages())
                    .isEqualTo(ReglagesDuReleve.PAR_DEFAUT);
            assertThat(new ReglagesDuReleve(0, 92, PageDeReleve.TAILLE_MAXIMALE).joursApres()).isEqualTo(92);
        }

        @Test
        @DisplayName("refusent des jours négatifs, une fenêtre de plus de 93 jours ou une page hors bornes")
        void bornes() {
            assertThatThrownBy(() -> new ReglagesDuReleve(-1, 14, 10)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ReglagesDuReleve(1, -1, 10)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ReglagesDuReleve(1, 92, 10)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ReglagesDuReleve(1, 14, 0)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ReglagesDuReleve(1, 14, 5001)).isInstanceOf(RegleMetierViolee.class);
        }
    }
}
