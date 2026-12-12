package ca.vinaitsolution.telesoin.application.servicerendu;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.ParametresDEssai;
import ca.vinaitsolution.telesoin.application.doubles.ReferentielsDEssai;
import ca.vinaitsolution.telesoin.application.doubles.ServicesRendusEnMemoire;
import ca.vinaitsolution.telesoin.application.plateforme.ParametresDEtablissement;
import ca.vinaitsolution.telesoin.application.servicerendu.CorrigerLesServicesRendus.CommandeCorrection;
import ca.vinaitsolution.telesoin.application.servicerendu.CorrigerLesServicesRendus.CommandeDecision;
import ca.vinaitsolution.telesoin.application.servicerendu.VuesDesServicesRendus.VueCorrection;
import ca.vinaitsolution.telesoin.application.servicerendu.VuesDesServicesRendus.VueEcarts;
import ca.vinaitsolution.telesoin.application.servicerendu.VuesDesServicesRendus.VueOccurrence;
import ca.vinaitsolution.telesoin.domain.chronologie.Prestation;
import ca.vinaitsolution.telesoin.domain.chronologie.RubriqueDuDossier;
import ca.vinaitsolution.telesoin.domain.chronologie.Signalement;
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
import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.ChampDeConfiguration;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.ConfigurationDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.DescripteurDeModule;
import ca.vinaitsolution.telesoin.domain.servicerendu.Autorisation;
import ca.vinaitsolution.telesoin.domain.servicerendu.ModeDeConfirmation;
import ca.vinaitsolution.telesoin.domain.servicerendu.NatureDeRealisation;
import ca.vinaitsolution.telesoin.domain.servicerendu.OccurrencePrevue;
import ca.vinaitsolution.telesoin.domain.servicerendu.ReferentielsDesServicesRendus;
import ca.vinaitsolution.telesoin.domain.servicerendu.RegleDeJustification;
import ca.vinaitsolution.telesoin.domain.servicerendu.ReglesDesServicesRendus;
import ca.vinaitsolution.telesoin.domain.usager.SourceUsager;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.EnumSet;
import ca.vinaitsolution.telesoin.domain.servicerendu.ServiceFacture;
import java.util.ArrayList;
import ca.vinaitsolution.telesoin.domain.servicerendu.AppelTenu;
import ca.vinaitsolution.telesoin.domain.servicerendu.DepotLiensDAppel;
import ca.vinaitsolution.telesoin.domain.servicerendu.LienDAppel;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Lot G — critères 7.1 à 7.6 et 2.3 du Devis (ADR-0043) : confirmer le service d'une occurrence planifiée,
 * par l'intervenant assigné ou saisi a posteriori; le corriger par une version qu'une autre personne
 * approuve; rapprocher autorisé, planifié et rendu. Aujourd'hui : mardi 2 mars 2027, 10 h à Toronto; la
 * visite d'hier a eu lieu de 9 h à 10 h.
 */
@DisplayName("Services rendus (critères 7.1 à 7.6, 2.3)")
class ServicesRendusApplicationTest {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final IdentifiantEtablissement VOISIN = IdentifiantEtablissement.abitibiTemiscamingue();
    private static final ZoneId TORONTO = ZoneId.of("America/Toronto");
    private static final Instant MAINTENANT = Instant.parse("2027-03-02T15:00:00Z");
    private static final LocalDate HIER = LocalDate.of(2027, 3, 1);
    private static final IdentifiantEquipe SAD = new IdentifiantEquipe(new UUID(8, 1));
    private static final IdentifiantEquipe NUIT = new IdentifiantEquipe(new UUID(8, 2));
    private static final Set<String> DE_L_INTERVENANT = Set.of(AccesAuxServicesRendus.CONSULTER,
            AccesAuxServicesRendus.CONFIRMER, AccesAuxServicesRendus.PROPOSER);
    private static final Set<String> DU_PILOTAGE = Set.of(AccesAuxServicesRendus.CONSULTER,
            AccesAuxServicesRendus.SAISIR, AccesAuxServicesRendus.PROPOSER, AccesAuxServicesRendus.APPROUVER,
            AccesAuxServicesRendus.ECARTS);

    private final ContexteAutorisation infA = new ContexteAutorisation("inf.a", ICI, Set.of(),
            EnumSet.of(Role.ROLE_TS_INTERVENANT), DE_L_INTERVENANT);
    private final ContexteAutorisation infB = new ContexteAutorisation("inf.b", ICI, Set.of(),
            EnumSet.of(Role.ROLE_TS_INTERVENANT), DE_L_INTERVENANT);
    private final ContexteAutorisation pilote = new ContexteAutorisation("pilote", ICI, Set.of(),
            EnumSet.of(Role.ROLE_TS_PILOTAGE), DU_PILOTAGE);
    private final ContexteAutorisation piloteDeNuit = new ContexteAutorisation("pil.nuit", ICI, Set.of(),
            EnumSet.of(Role.ROLE_TS_PILOTAGE), DU_PILOTAGE).avecPortee(DU_PILOTAGE);

    private ReferentielsDEssai referentiels;
    private ServicesRendusEnMemoire.Services services;
    private ServicesRendusEnMemoire.Occurrences occurrences;
    private ServicesRendusEnMemoire.Autorisations autorisations;
    private ServicesRendusEnMemoire.Premieres premieres;
    private ServicesRendusEnMemoire.Mandats mandats;
    private ReglesDesServicesRendus regles = ReglesDesServicesRendus.parDefaut();
    private ConfirmerLesServicesRendus confirmer;
    private CorrigerLesServicesRendus corriger;
    private RapprocherLesServices rapprocher;
    private ServicesRendusAuDossier dossier;
    private IdentifiantUsager louise;
    private UUID demande;
    private OccurrencePrevue visite;
    private SourcesDesServicesRendus sources;
    private final List<ServiceFacture> facturees = new ArrayList<>();

    @BeforeEach
    void preparer() {
        DepotsEnMemoire.Organisation organisation = new DepotsEnMemoire.Organisation();
        organisation.enregistrerEquipe(Equipe.constituer(SAD, ICI, "UNITE-1", "Équipe SAD",
                Set.of("inf.a", "inf.b", "pilote")));
        organisation.enregistrerEquipe(Equipe.constituer(NUIT, ICI, "UNITE-1", "Nuit", Set.of("pil.nuit")));
        DepotsEnMemoire.Usagers usagers = new DepotsEnMemoire.Usagers();
        Usager usager = Usager.inscrire(ICI, new Usager.Identite(new NumeroAssuranceMaladie("TREL48031212"),
                "Tremblay", "Louise", LocalDate.of(1948, 3, 12), "418-555-0100", null), SourceUsager.SAISIE_MANUELLE,
                MAINTENANT, "agent");
        usagers.enregistrer(usager);
        louise = usager.identifiant();
        referentiels = new ReferentielsDEssai();
        services = new ServicesRendusEnMemoire.Services();
        occurrences = new ServicesRendusEnMemoire.Occurrences();
        demande = UUID.randomUUID();
        autorisations = new ServicesRendusEnMemoire.Autorisations()
                .demande(demande, new Autorisation(true, Optional.of(valeurDe(ReferentielsDeLOrganisation.SERVICE_OFFERT,
                        "SOINS_INFIRMIERS"))));
        premieres = new ServicesRendusEnMemoire.Premieres();
        mandats = new ServicesRendusEnMemoire.Mandats();
        AtomicLong compteur = new AtomicLong();
        sources = new SourcesDesServicesRendus(services,
                new SourcesDesServicesRendus.Ailleurs(occurrences, autorisations, premieres, organisation, usagers,
                        mandats),
                referentiels.consultation(), etablissement -> Clock.fixed(MAINTENANT, TORONTO),
                () -> new UUID(0xC7, compteur.incrementAndGet()), etablissement -> regles);
        confirmer = new ConfirmerLesServicesRendus(sources);
        corriger = new CorrigerLesServicesRendus(sources);
        rapprocher = new RapprocherLesServices(sources, (contexte, du, au) -> facturees);
        dossier = new ServicesRendusAuDossier(sources);
        visite = occurrences.prevoir(prevue(SAD, Optional.of(louise), HIER.atTime(9, 0), false,
                Optional.of(demande), Optional.empty()));
    }

    private UUID valeur(String type, String code) {
        return referentiels.valeur(ICI, type, code);
    }

    private ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur valeurDe(String type, String code) {
        return new ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur(valeur(type, code));
    }

    private OccurrencePrevue prevue(IdentifiantEquipe equipe, Optional<IdentifiantUsager> usager, LocalDateTime debut,
                                    boolean annulee, Optional<UUID> deLaDemande, Optional<UUID> duPlan) {
        Instant depart = debut.atZone(TORONTO).toInstant();
        return new OccurrencePrevue(UUID.randomUUID(), UUID.randomUUID(), ICI, equipe, usager, debut.toLocalDate(),
                new Intervalle(depart, depart.plus(Duration.ofHours(1))), annulee, Set.of("inf.a"),
                valeurDe(ReferentielsDeLOrganisation.SERVICE_OFFERT, "SOINS_INFIRMIERS"), "Domicile",
                Duration.ofHours(1), deLaDemande, duPlan);
    }

    private CommandeConstat realise(ModeDeConfirmation mode, String provenance) {
        return new CommandeConstat(mode, provenance, valeur(ReferentielsDesServicesRendus.STATUT, "REALISE"), null,
                HIER.atTime(9, 5), HIER.atTime(9, 55), null, "  ",
                List.of(valeur(ReferentielsDesServicesRendus.TACHE, "PANSEMENT")), null, null);
    }

    private CommandeConstat nonRealise(String motif, String precision) {
        return new CommandeConstat(ModeDeConfirmation.PAR_L_INTERVENANT, null,
                valeur(ReferentielsDesServicesRendus.STATUT, "NON_REALISE"), null, null, null, null, null, null,
                motif == null ? null : valeur(ReferentielsDesServicesRendus.MOTIF, motif), precision);
    }

    private String confirmerLaVisite() {
        return confirmer.confirmer(infA, visite.identifiant().toString(),
                realise(ModeDeConfirmation.PAR_L_INTERVENANT, null)).serviceRendu().identifiant();
    }

    @Nested
    @DisplayName("Confirmer un service (7.1, 7.2, 7.6, 2.3)")
    class Confirmation {

        @Test
        @DisplayName("l'intervenant assigné voit l'occurrence, son mécanisme et l'écart « non confirmé »")
        void consulter() {
            VueOccurrence vue = confirmer.consulter(infA, visite.identifiant().toString());

            assertThat(vue.mecanismes()).containsExactly("PAR_L_INTERVENANT");
            assertThat(vue.usager()).isEqualTo("Tremblay, Louise");
            assertThat(vue.equipe()).isEqualTo("Équipe SAD");
            assertThat(vue.debut()).isEqualTo(HIER.atTime(9, 0));
            assertThat(vue.serviceRendu()).isNull();
            assertThat(vue.peutProposer()).isFalse();
            assertThat(vue.ecarts()).extracting(VuesDesServicesRendus.VueEcart::nature).containsExactly("NON_CONFIRME");
            assertThat(vue.choix().statuts()).hasSize(7);
            assertThat(vue.choix().motifs()).extracting(VuesDesServicesRendus.VueMotif::precisionExigee)
                    .containsExactly(false, true);
            assertThat(vue.choix().naturesAJustifier()).doesNotContain("REALISE").hasSize(6);
            assertThat(vue.choix().taches()).hasSize(2);
            assertThat(vue.choix().services()).hasSize(2);
        }

        @Test
        @DisplayName("il confirme ce qu'il a rendu : la période, la durée, le lieu du planifié, la tâche")
        void confirmerParLIntervenant() {
            VueOccurrence vue = confirmer.confirmer(infA, visite.identifiant().toString(),
                    realise(ModeDeConfirmation.PAR_L_INTERVENANT, null));

            var version = vue.serviceRendu().versions().getFirst();
            assertThat(version.situation()).isEqualTo("EN_VIGUEUR");
            assertThat(version.nature()).isEqualTo("REALISE");
            assertThat(version.dureeMinutes()).isEqualTo(50);
            assertThat(version.lieu()).isEqualTo("Domicile");
            assertThat(version.taches()).extracting(VuesDesServicesRendus.VueValeur::libelle).containsExactly("Pansement");
            assertThat(version.mecanisme()).isEqualTo("PAR_L_INTERVENANT");
            assertThat(version.auteur()).isEqualTo("inf.a");
            assertThat(vue.ecarts()).isEmpty();
            assertThat(vue.peutProposer()).isTrue();
            assertThat(premieres.signalees()).extracting(ServicesRendusEnMemoire.Premieres.Signalee::demande)
                    .containsExactly(demande);

            assertThatThrownBy(() -> confirmer.confirmer(infA, visite.identifiant().toString(),
                    realise(ModeDeConfirmation.PAR_L_INTERVENANT, null))).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("déjà confirmé");
        }

        @Test
        @DisplayName("US-623 (Q19) : le mode de réalisation se choisit parmi les actifs et se relit à la version")
        void modeDeRealisation() {
            String id = visite.identifiant().toString();
            VueOccurrence avant = confirmer.consulter(infA, id);
            assertThat(avant.choix().modesDeRealisation()).extracting(VuesDesServicesRendus.VueValeur::libelle)
                    .containsExactly("En présence, au domicile de l'usager", "En présence, hors du domicile",
                            "Par téléphone", "En visioconférence");
            CommandeConstat base = realise(ModeDeConfirmation.PAR_L_INTERVENANT, null);
            UUID visio = valeur(ReferentielsDesServicesRendus.MODE_DE_REALISATION, "VISIOCONFERENCE");

            assertThatThrownBy(() -> confirmer.confirmer(infA, id, avecMode(base,
                    valeur(ReferentielsDesServicesRendus.TACHE, "PANSEMENT")))).hasMessageContaining("Aucune valeur");
            CommandeConstat refusAvecMode = avecMode(new CommandeConstat(ModeDeConfirmation.PAR_L_INTERVENANT, null,
                    valeur(ReferentielsDesServicesRendus.STATUT, "REFUSE"), null, null, null, null, null, null,
                    valeur(ReferentielsDesServicesRendus.MOTIF, "USAGER_ABSENT"), null), visio);
            assertThatThrownBy(() -> confirmer.confirmer(infA, id, refusAvecMode))
                    .hasMessageContaining("n'a pas eu lieu");

            var version = confirmer.confirmer(infA, id, avecMode(base, visio)).serviceRendu().versions().getFirst();
            assertThat(version.modeDeRealisation().libelle()).isEqualTo("En visioconférence");
            assertThat(version.modeDeRealisation().id()).isEqualTo(visio.toString());
        }

        @Test
        @DisplayName("US-623 (Q19) : sans mode dit, la version le laisse non précisé")
        void modeNonPrecise() {
            var version = confirmer.confirmer(infA, visite.identifiant().toString(),
                    realise(ModeDeConfirmation.PAR_L_INTERVENANT, null)).serviceRendu().versions().getFirst();
            assertThat(version.modeDeRealisation()).isNull();
        }

        private CommandeConstat avecMode(CommandeConstat commande, UUID mode) {
            return new CommandeConstat(commande.mode(), commande.provenance(), commande.statut(), commande.service(),
                    commande.debut(), commande.fin(), commande.dureeMinutes(), commande.lieu(), commande.taches(),
                    commande.motif(), commande.precision(), commande.preuve(), mode);
        }

        @Test
        @DisplayName("l'administration saisit a posteriori, d'après une pièce qu'elle cite, un autre service")
        void saisieAdministrative() {
            CommandeConstat aide = new CommandeConstat(ModeDeConfirmation.SAISIE_ADMINISTRATIVE, "Feuille de route",
                    valeur(ReferentielsDesServicesRendus.STATUT, "PARTIELLEMENT_REALISE"),
                    valeur(ReferentielsDeLOrganisation.SERVICE_OFFERT, "AIDE_A_DOMICILE"), HIER.atTime(9, 0),
                    HIER.atTime(9, 30), 20, "Chez sa fille", null,
                    valeur(ReferentielsDesServicesRendus.MOTIF, "USAGER_ABSENT"), null);

            VueOccurrence vue = confirmer.confirmer(pilote, visite.identifiant().toString(), aide);

            var version = vue.serviceRendu().versions().getFirst();
            assertThat(version.provenance()).isEqualTo("Feuille de route");
            assertThat(version.lieu()).isEqualTo("Chez sa fille");
            assertThat(version.dureeMinutes()).isEqualTo(20);
            assertThat(version.motif().libelle()).isEqualTo("Usager absent");
            assertThat(vue.ecarts()).extracting(VuesDesServicesRendus.VueEcart::nature).containsExactly(
                    "HORS_AUTORISATION", "NON_ENTIEREMENT_REALISE", "SERVICE_DIFFERENT_DU_PLANIFIE",
                    "DUREE_DIFFERENTE_DU_PLANIFIE");
            assertThatThrownBy(() -> confirmer.confirmer(pilote, occurrences.prevoir(prevue(SAD, Optional.of(louise),
                    HIER.atTime(11, 0), false, Optional.empty(), Optional.empty())).identifiant().toString(),
                    realise(ModeDeConfirmation.SAISIE_ADMINISTRATIVE, "  "))).hasMessageContaining("provenance");
        }

        @Test
        @DisplayName("un service qui n'a pas eu lieu se justifie, sans période; « Autre motif » exige sa précision")
        void nonRealiseJustifie() {
            String id = visite.identifiant().toString();
            assertThatThrownBy(() -> confirmer.confirmer(infA, id, nonRealise(null, null)))
                    .hasMessageContaining("motif");
            assertThatThrownBy(() -> confirmer.confirmer(infA, id, nonRealise("AUTRE", " ")))
                    .hasMessageContaining("précision");
            CommandeConstat avecPeriode = new CommandeConstat(ModeDeConfirmation.PAR_L_INTERVENANT, null,
                    valeur(ReferentielsDesServicesRendus.STATUT, "REFUSE"), null, null, null, 10, null, null,
                    valeur(ReferentielsDesServicesRendus.MOTIF, "USAGER_ABSENT"), null);
            assertThatThrownBy(() -> confirmer.confirmer(infA, id, avecPeriode)).hasMessageContaining("n'a pas eu lieu");

            VueOccurrence vue = confirmer.confirmer(infA, id, nonRealise("AUTRE", "Porte close, voisin avisé"));
            assertThat(vue.serviceRendu().versions().getFirst().precision()).isEqualTo("Porte close, voisin avisé");
            assertThat(premieres.signalees()).as("rien n'a été rendu : la première intervention attend").isEmpty();
        }

        @Test
        @DisplayName("le mécanisme doit être choisi, offert par l'établissement et permis à la personne")
        void mecanismes() {
            String id = visite.identifiant().toString();
            assertThatThrownBy(() -> confirmer.confirmer(infA, id, null)).hasMessageContaining("mécanisme");
            assertThatThrownBy(() -> confirmer.confirmer(infA, id, realise(null, null)))
                    .hasMessageContaining("mécanisme");
            assertThatThrownBy(() -> confirmer.confirmer(infA, id,
                    realise(ModeDeConfirmation.SAISIE_ADMINISTRATIVE, "Appel"))).isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> confirmer.confirmer(infB, id, realise(ModeDeConfirmation.PAR_L_INTERVENANT, null)))
                    .as("inf.b n'est pas assignée : elle ne confirme pas la visite d'une autre")
                    .isInstanceOf(AccesRefuse.class);

            regles = new ReglesDesServicesRendus(Set.of(ModeDeConfirmation.SAISIE_ADMINISTRATIVE), null, null);
            assertThatThrownBy(() -> confirmer.confirmer(infA, id, realise(ModeDeConfirmation.PAR_L_INTERVENANT, null)))
                    .hasMessageContaining("n'est pas offert");
            assertThat(confirmer.consulter(infA, id).mecanismes()).isEmpty();
        }

        @Test
        @DisplayName("ni occurrence annulée, ni à venir, ni d'un autre établissement, ni identifiant mal formé")
        void refus() {
            OccurrencePrevue annulee = occurrences.prevoir(prevue(SAD, Optional.of(louise), HIER.atTime(13, 0), true,
                    Optional.empty(), Optional.empty()));
            assertThatThrownBy(() -> confirmer.confirmer(infA, annulee.identifiant().toString(),
                    realise(ModeDeConfirmation.PAR_L_INTERVENANT, null))).hasMessageContaining("annulée");
            assertThat(confirmer.consulter(infA, annulee.identifiant().toString()).mecanismes()).isEmpty();

            OccurrencePrevue demain = occurrences.prevoir(prevue(SAD, Optional.of(louise), HIER.plusDays(2).atTime(9, 0),
                    false, Optional.empty(), Optional.empty()));
            CommandeConstat avance = new CommandeConstat(ModeDeConfirmation.PAR_L_INTERVENANT, null,
                    valeur(ReferentielsDesServicesRendus.STATUT, "REALISE"), null, HIER.plusDays(2).atTime(9, 0),
                    HIER.plusDays(2).atTime(10, 0), null, null, null, null, null);
            assertThatThrownBy(() -> confirmer.confirmer(infA, demain.identifiant().toString(), avance))
                    .hasMessageContaining("encore à venir");

            ContexteAutorisation ailleurs = new ContexteAutorisation("inf.a", VOISIN, Set.of(),
                    EnumSet.of(Role.ROLE_TS_INTERVENANT), DE_L_INTERVENANT);
            assertThatThrownBy(() -> confirmer.consulter(ailleurs, visite.identifiant().toString()))
                    .isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> confirmer.consulter(infA, "pas-un-identifiant"))
                    .isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> confirmer.consulter(infA, null)).isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> confirmer.consulter(new ContexteAutorisation("x", ICI, Set.of(),
                    EnumSet.of(Role.ROLE_TS_INTERVENANT), Set.of()), visite.identifiant().toString()))
                    .isInstanceOf(AccesRefuse.class);
        }

        @Test
        @DisplayName("hors de sa portée d'équipe, une occurrence est introuvable; sans usager, elle n'a pas de nom")
        void portee() {
            assertThatThrownBy(() -> confirmer.consulter(piloteDeNuit, visite.identifiant().toString()))
                    .isInstanceOf(RessourceIntrouvable.class);
            OccurrencePrevue coordination = occurrences.prevoir(prevue(NUIT, Optional.empty(), HIER.atTime(14, 0),
                    false, Optional.empty(), Optional.empty()));
            VueOccurrence vue = confirmer.consulter(piloteDeNuit, coordination.identifiant().toString());
            assertThat(vue.usager()).isNull();
            assertThat(vue.mecanismes()).containsExactly("SAISIE_ADMINISTRATIVE");
            assertThat(vue.ecarts()).extracting(VuesDesServicesRendus.VueEcart::nature).containsExactly("NON_CONFIRME");
        }
    }

    @Nested
    @DisplayName("Dans la chronologie du dossier (3.6)")
    class DansLaChronologie {

        @Test
        @DisplayName("la rubrique « service rendu » du module des services rendus")
        void rubrique() {
            assertThat(dossier.module()).isEqualTo(new CleDeModule(ReglesDesServicesRendusDeLEtablissement.MODULE));
            assertThat(dossier.rubriques()).containsExactly(RubriqueDuDossier.SERVICE_RENDU);
        }

        @Test
        @DisplayName("un service réalisé : rangé à son début réel, avec son service et ses tâches réalisées")
        void realise() {
            String service = confirmerLaVisite();
            assertThat(dossier.estLisible(infA, louise)).isTrue();
            assertThat(dossier.elements(infA, louise)).singleElement().satisfies(element -> {
                assertThat(element.reference().identifiant()).isEqualTo(service);
                assertThat(element.contenu().titre()).isEqualTo(libelle(ReferentielsDeLOrganisation.SERVICE_OFFERT,
                        "SOINS_INFIRMIERS") + " — " + libelle(ReferentielsDesServicesRendus.STATUT, "REALISE"));
                assertThat(element.contenu().detail()).contains("Lieu : Domicile").contains("Tâches réalisées : "
                        + libelle(ReferentielsDesServicesRendus.TACHE, "PANSEMENT"));
                assertThat(element.effetA()).isEqualTo(HIER.atTime(9, 5).atZone(TORONTO).toInstant());
                assertThat(element.imputation().auteur()).isEqualTo("inf.a");
                assertThat(element.imputation().equipe()).contains(SAD);
                assertThat(element.prestation().service()).hasValueSatisfying(valeur -> assertThat(valeur.identifiant())
                        .isEqualTo(valeur(ReferentielsDeLOrganisation.SERVICE_OFFERT, "SOINS_INFIRMIERS").toString()));
                assertThat(element.prestation().actes()).extracting(Prestation.Valeur::identifiant).containsExactly(
                        valeur(ReferentielsDesServicesRendus.TACHE, "PANSEMENT").toString());
                assertThat(element.annotations().signalements()).isEmpty();
            });
        }

        @Test
        @DisplayName("un service qui n'a pas eu lieu : rangé au début prévu, avec sa justification, sans tâche")
        void sansRealisation() {
            confirmer.confirmer(infA, visite.identifiant().toString(), nonRealise("AUTRE", "Porte close"));
            OccurrencePrevue sansUsager = occurrences.prevoir(prevue(SAD, Optional.empty(), HIER.atTime(13, 0),
                    false, Optional.empty(), Optional.empty()));
            confirmer.confirmer(infA, sansUsager.identifiant().toString(), nonRealise("USAGER_ABSENT", null));
            assertThat(dossier.elements(infA, louise)).singleElement().satisfies(element -> {
                assertThat(element.effetA()).isEqualTo(visite.periode().debut());
                assertThat(element.contenu().detail()).isEqualTo("Justification : "
                        + libelle(ReferentielsDesServicesRendus.MOTIF, "AUTRE") + " — Porte close");
                assertThat(element.prestation().actes()).isEmpty();
            });
        }

        @Test
        @DisplayName("une correction approuvée : la version en vigueur se lit, signalée « corrigée », avec son motif")
        void corrige() {
            String service = confirmerLaVisite();
            corriger.proposer(infA, service, new CommandeCorrection(nonRealise("USAGER_ABSENT", null),
                    "Erreur : l'usager était absent"));
            assertThat(dossier.elements(infA, louise)).singleElement().satisfies(element -> assertThat(
                    element.annotations().signalements()).as("une correction en attente ne vaut pas encore").isEmpty());
            corriger.decider(pilote, service, 2, new CommandeDecision(true, null));
            assertThat(dossier.elements(infA, louise)).singleElement().satisfies(element -> {
                assertThat(element.annotations().signalements()).containsExactly(Signalement.CORRIGEE);
                assertThat(element.annotations().complements()).singleElement().satisfies(complement -> {
                    assertThat(complement.texte()).isEqualTo("Erreur : l'usager était absent");
                    assertThat(complement.auteur()).isEqualTo("inf.a");
                });
                assertThat(element.prestation().actes()).isEmpty();
            });
        }

        @Test
        @DisplayName("hors de la portée d'équipe, sans droit, ou d'un autre usager : rien")
        void horsDePortee() {
            confirmerLaVisite();
            assertThat(dossier.elements(piloteDeNuit, louise)).isEmpty();
            assertThat(dossier.elements(infA, new IdentifiantUsager(UUID.randomUUID()))).isEmpty();
            ContexteAutorisation sansDroit = new ContexteAutorisation("part", ICI, Set.of(),
                    EnumSet.of(Role.ROLE_TS_PARTENAIRE), Set.of());
            assertThat(dossier.estLisible(sansDroit, louise)).isFalse();
            assertThat(dossier.elements(sansDroit, louise)).isEmpty();
        }
    }

    private String libelle(String type, String code) {
        return referentiels.lue(ICI, type, code).libelles().francais();
    }

    @Nested
    @DisplayName("Corriger un service rendu (7.5)")
    class Corrections {

        @Test
        @DisplayName("une correction motivée attend l'approbation d'une autre personne, qui la fait valoir")
        void approuver() {
            String service = confirmerLaVisite();
            VueOccurrence proposee = corriger.proposer(infA, service,
                    new CommandeCorrection(nonRealise("USAGER_ABSENT", null), "Erreur : l'usager était absent"));
            assertThat(proposee.serviceRendu().correctionEnAttente()).isEqualTo(2);
            assertThat(proposee.peutApprouver()).as("l'auteur n'approuve pas sa propre correction").isFalse();
            assertThat(confirmer.consulter(pilote, visite.identifiant().toString()).peutApprouver()).isTrue();

            List<VueCorrection> file = corriger.aApprouver(pilote);
            assertThat(file).singleElement().satisfies(correction -> {
                assertThat(correction.peutDecider()).isTrue();
                assertThat(correction.usager()).isEqualTo("Tremblay, Louise");
                assertThat(correction.enVigueur().nature()).isEqualTo("REALISE");
                assertThat(correction.proposee().motifDeCorrection()).isEqualTo("Erreur : l'usager était absent");
            });
            assertThat(corriger.aApprouver(piloteDeNuit)).as("hors de sa portée d'équipe").isEmpty();

            VueOccurrence decidee = corriger.decider(pilote, service, 2, new CommandeDecision(true, null));
            assertThat(decidee.serviceRendu().versions()).extracting(VuesDesServicesRendus.VueVersion::situation)
                    .containsExactly("REMPLACEE", "EN_VIGUEUR");
            assertThat(decidee.serviceRendu().versions().get(1).decision().par()).isEqualTo("pilote");
            assertThat(corriger.aApprouver(pilote)).isEmpty();
            assertThat(premieres.signalees()).as("la version approuvée n'a pas été rendue : aucun nouveau signal")
                    .hasSize(1);
        }

        @Test
        @DisplayName("une correction approuvée qui rend le service constate la première intervention")
        void approbationRendue() {
            String service = confirmer.confirmer(infA, visite.identifiant().toString(),
                    nonRealise("USAGER_ABSENT", null)).serviceRendu().identifiant();
            corriger.proposer(infA, service, new CommandeCorrection(realise(ModeDeConfirmation.PAR_L_INTERVENANT, null),
                    "Visite faite, saisie trop vite"));
            corriger.decider(pilote, service, 2, new CommandeDecision(true, null));
            assertThat(premieres.signalees()).extracting(ServicesRendusEnMemoire.Premieres.Signalee::demande)
                    .containsExactly(demande);
        }

        @Test
        @DisplayName("un refus dit pourquoi; on ne décide pas de sa propre correction, ni sans dire oui ou non")
        void refuser() {
            String service = confirmerLaVisite();
            corriger.proposer(pilote, service, new CommandeCorrection(new CommandeConstat(
                    ModeDeConfirmation.SAISIE_ADMINISTRATIVE, "Appel de l'intervenante",
                    valeur(ReferentielsDesServicesRendus.STATUT, "REALISE"), null, HIER.atTime(9, 0), HIER.atTime(10, 0),
                    null, null, null, null, null), "Durée réelle d'une heure"));

            assertThatThrownBy(() -> corriger.decider(pilote, service, 2, new CommandeDecision(true, null)))
                    .hasMessageContaining("propre correction");
            ContexteAutorisation autrePilote = new ContexteAutorisation("pil.roy", ICI, Set.of(),
                    EnumSet.of(Role.ROLE_TS_PILOTAGE), DU_PILOTAGE);
            assertThatThrownBy(() -> corriger.decider(autrePilote, service, 2, null)).hasMessageContaining("approuvez");
            assertThatThrownBy(() -> corriger.decider(autrePilote, service, 2, new CommandeDecision(null, null)))
                    .hasMessageContaining("approuvez");
            assertThatThrownBy(() -> corriger.decider(autrePilote, service, 2, new CommandeDecision(false, " ")))
                    .hasMessageContaining("pourquoi");

            VueOccurrence refusee = corriger.decider(autrePilote, service, 2,
                    new CommandeDecision(false, "La feuille de route dit 50 minutes"));
            assertThat(refusee.serviceRendu().versions()).extracting(VuesDesServicesRendus.VueVersion::situation)
                    .containsExactly("EN_VIGUEUR", "REFUSEE");
        }

        @Test
        @DisplayName("proposer exige la permission, un mécanisme, un service rendu existant de sa portée")
        void proposerRefus() {
            String service = confirmerLaVisite();
            assertThatThrownBy(() -> corriger.proposer(infA, service, null)).hasMessageContaining("mécanisme");
            assertThatThrownBy(() -> corriger.proposer(infA, service, new CommandeCorrection(null, "x")))
                    .hasMessageContaining("mécanisme");
            assertThatThrownBy(() -> corriger.proposer(infA, service, new CommandeCorrection(realise(null, null), "x")))
                    .hasMessageContaining("mécanisme");
            assertThatThrownBy(() -> corriger.proposer(infA, UUID.randomUUID().toString(),
                    new CommandeCorrection(nonRealise("USAGER_ABSENT", null), "x")))
                    .isInstanceOf(RessourceIntrouvable.class);
            ContexteAutorisation ailleurs = new ContexteAutorisation("inf.a", VOISIN, Set.of(),
                    EnumSet.of(Role.ROLE_TS_INTERVENANT), DE_L_INTERVENANT);
            assertThatThrownBy(() -> corriger.proposer(ailleurs, service,
                    new CommandeCorrection(nonRealise("USAGER_ABSENT", null), "x")))
                    .isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> corriger.proposer(new ContexteAutorisation("x", ICI, Set.of(),
                    EnumSet.of(Role.ROLE_TS_INTERVENANT), Set.of()), service, null)).isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> corriger.aApprouver(infA)).isInstanceOf(AccesRefuse.class);
        }
    }

    @Nested
    @DisplayName("Rapprocher autorisé, planifié et rendu (7.4)")
    class Rapprochement {

        @Test
        @DisplayName("la file des écarts liste les occurrences de la période qui font écart, sur ses équipes")
        void ecarts() {
            UUID plan = UUID.randomUUID();
            autorisations.plan(plan, new Autorisation(true, Optional.empty()));
            OccurrencePrevue duPlan = occurrences.prevoir(prevue(SAD, Optional.of(louise), HIER.atTime(13, 0), false,
                    Optional.of(demande), Optional.of(plan)));
            occurrences.prevoir(prevue(SAD, Optional.of(louise), HIER.atTime(15, 0), false, Optional.of(demande),
                    Optional.of(plan)));
            confirmerLaVisite();
            confirmer.confirmer(infA, duPlan.identifiant().toString(), new CommandeConstat(
                    ModeDeConfirmation.PAR_L_INTERVENANT, null, valeur(ReferentielsDesServicesRendus.STATUT, "REALISE"),
                    null, HIER.atTime(13, 0), HIER.atTime(14, 0), null, null, null, null, null));

            int lecturesAvant = autorisations.lectures();
            VueEcarts file = rapprocher.ecarts(pilote, null, null, null);

            assertThat(file.au()).isEqualTo(HIER.plusDays(1));
            assertThat(file.du()).isEqualTo(HIER.minusDays(5));
            assertThat(file.equipes()).hasSize(2);
            assertThat(file.occurrencesRapprochees()).isEqualTo(3);
            assertThat(file.lignes()).singleElement().satisfies(ligne -> {
                assertThat(ligne.debut()).isEqualTo(HIER.atTime(15, 0));
                assertThat(ligne.statut()).isNull();
                assertThat(ligne.ecarts()).extracting(VuesDesServicesRendus.VueEcart::nature)
                        .containsExactly("NON_CONFIRME");
            });
            assertThat(autorisations.lectures() - lecturesAvant).as("demande et plan lus une fois, puis gardés")
                    .isEqualTo(2);
        }

        @Test
        @DisplayName("le facturé (ADR-0071) : une ligne discordante fait écart sur l'occurrence qu'elle facture; le "
                + "facturé sans occurrence d'un usager de la file est listé à part, celui des autres non")
        void facture() {
            confirmerLaVisite();
            assertThat(rapprocher.ecarts(pilote, HIER, HIER, SAD.valeur()).lignes()).as("rendu, autorisé, non facturé")
                    .isEmpty();
            facturees.add(new ServiceFacture("F-100", "Soins Plus", 1, Optional.of(louise), HIER,
                    Optional.of(visite.service()), "SOINS", List.of()));
            assertThat(rapprocher.ecarts(pilote, HIER, HIER, SAD.valeur()).lignes()).as("facture concordante")
                    .isEmpty();
            facturees.add(new ServiceFacture("F-101", "Soins Plus", 1, Optional.of(louise), HIER,
                    Optional.of(visite.service()), "SOINS", List.of("Service déjà facturé pour cet usager et ce jour")));
            facturees.add(new ServiceFacture("F-101", "Soins Plus", 2, Optional.of(louise), HIER.minusDays(1),
                    Optional.empty(), "XYZ", List.of("Code de service inconnu")));
            facturees.add(new ServiceFacture("F-101", "Soins Plus", 3, Optional.of(louise), HIER.minusDays(1),
                    Optional.of(visite.service()), "SOINS", List.of("Aucun service réalisé pour cet usager")));
            facturees.add(new ServiceFacture("F-101", "Soins Plus", 4, Optional.empty(), HIER, Optional.empty(),
                    "SOINS", List.of("Aucun usager de l'établissement ne porte ce NAM")));

            VueEcarts file = rapprocher.ecarts(pilote, HIER.minusDays(1), HIER, SAD.valeur());

            assertThat(file.lignes()).singleElement().satisfies(ligne -> {
                assertThat(ligne.occurrence()).isEqualTo(visite.identifiant().toString());
                assertThat(ligne.ecarts()).extracting(VuesDesServicesRendus.VueEcart::nature)
                        .containsExactly("FACTURE_EN_ECART");
                assertThat(ligne.ecarts().getFirst().libelle()).startsWith("Facturé par un prestataire");
                assertThat(ligne.facturees()).extracting(VuesDesServicesRendus.VueFacturee::facture,
                        VuesDesServicesRendus.VueFacturee::rang).containsExactly(
                        org.assertj.core.groups.Tuple.tuple("F-100", 1), org.assertj.core.groups.Tuple.tuple("F-101", 1));
            });
            assertThat(file.factureesSansOccurrence()).extracting(VuesDesServicesRendus.VueFactureeSansOccurrence::rang,
                    VuesDesServicesRendus.VueFactureeSansOccurrence::service).containsExactly(
                    org.assertj.core.groups.Tuple.tuple(2, "XYZ"),
                    org.assertj.core.groups.Tuple.tuple(3, file.lignes().getFirst().service().libelle()));
            assertThat(file.factureesSansOccurrence().getFirst().usager()).isEqualTo(file.lignes().getFirst().usager());
            assertThat(file.factureesSansOccurrence().getFirst().ecarts()).containsExactly("Code de service inconnu");
            assertThat(file.factureesSansOccurrence().getFirst().prestataire()).isEqualTo("Soins Plus");
            assertThat(file.factureesSansOccurrence().getFirst().facture()).isEqualTo("F-101");
            assertThat(file.factureesSansOccurrence().getFirst().jour()).isEqualTo(HIER.minusDays(1));
        }

        @Test
        @DisplayName("une ligne dit le statut rendu; une équipe nommée est la seule rapprochée")
        void equipeNommee() {
            confirmer.confirmer(infA, visite.identifiant().toString(), nonRealise("USAGER_ABSENT", null));
            VueEcarts file = rapprocher.ecarts(pilote, HIER, HIER, SAD.valeur());
            assertThat(file.equipe()).isEqualTo(SAD.valeur().toString());
            assertThat(file.lignes()).singleElement().satisfies(ligne -> assertThat(ligne.statut()).isEqualTo("Non realise"));
            assertThat(rapprocher.ecarts(pilote, HIER, HIER, NUIT.valeur()).lignes()).isEmpty();
            assertThat(rapprocher.ecarts(piloteDeNuit, HIER, HIER, null).equipes())
                    .extracting(VuesDesServicesRendus.VueValeur::libelle).containsExactly("Nuit");
        }

        @Test
        @DisplayName("la période va du premier au dernier jour, 31 jours au plus; l'équipe doit être de sa portée")
        void refus() {
            assertThatThrownBy(() -> rapprocher.ecarts(pilote, HIER, HIER.minusDays(1), null))
                    .hasMessageContaining("31 jours");
            assertThatThrownBy(() -> rapprocher.ecarts(pilote, HIER.minusDays(31), HIER, null))
                    .hasMessageContaining("31 jours");
            assertThatThrownBy(() -> rapprocher.ecarts(piloteDeNuit, HIER, HIER, SAD.valeur()))
                    .isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> rapprocher.ecarts(infA, HIER, HIER, null)).isInstanceOf(AccesRefuse.class);
            assertThat(rapprocher.ecarts(pilote, HIER.plusDays(10), HIER.plusDays(10), null).lignes()).isEmpty();
        }
    }

    @Nested
    @DisplayName("Règles de l'établissement et registre des mécanismes (7.3, 7.6)")
    class Regles {

        @Test
        @DisplayName("les paramètres du module disent les mécanismes offerts, les natures à justifier, la tolérance")
        void lire() {
            TreeMap<String, String> valeurs = new TreeMap<>();
            valeurs.put(ModeDeConfirmation.SAISIE_ADMINISTRATIVE.parametre(), "false");
            valeurs.put(NatureDeRealisation.REPORTE.parametre(), "false");
            valeurs.put(ReglesDesServicesRendusDeLEtablissement.TOLERANCE, "30");
            ReglesDesServicesRendus lues = ReglesDesServicesRendusDeLEtablissement.lire(
                    new ConfigurationDeModule(new CleDeModule(ReglesDesServicesRendusDeLEtablissement.MODULE), valeurs));

            assertThat(lues.modesOfferts()).containsExactlyInAnyOrder(ModeDeConfirmation.PAR_L_INTERVENANT,
                    ModeDeConfirmation.PAR_LE_PARTENAIRE);
            assertThat(lues.justification().exige(NatureDeRealisation.REPORTE)).isFalse();
            assertThat(lues.justification().exige(NatureDeRealisation.REFUSE)).isTrue();
            assertThat(lues.tolerance()).isEqualTo(Duration.ofMinutes(30));

            ReglesDesServicesRendus parDefaut = ReglesDesServicesRendusDeLEtablissement.lire(
                    new ConfigurationDeModule(new CleDeModule(ReglesDesServicesRendusDeLEtablissement.MODULE),
                            new TreeMap<>()));
            assertThat(parDefaut.modesOfferts()).hasSize(3);
            assertThat(parDefaut.justification()).isEqualTo(RegleDeJustification.parDefaut());
            assertThat(parDefaut.tolerance()).isEqualTo(Duration.ofMinutes(15));
        }

        @Test
        @DisplayName("les règles se lisent aux paramètres en vigueur de l'établissement")
        void selon() {
            ChampDeConfiguration[] champs = Stream.concat(Stream.concat(
                    Arrays.stream(ModeDeConfirmation.values()).map(mode -> ChampDeConfiguration.booleen(mode.parametre(),
                            true)),
                    Arrays.stream(NatureDeRealisation.values()).map(nature -> ChampDeConfiguration.booleen(
                            nature.parametre(), nature.exigeUneJustificationParDefaut()))),
                    Stream.of(ChampDeConfiguration.entier(ReglesDesServicesRendusDeLEtablissement.TOLERANCE, 0, 240, 15)))
                    .toArray(ChampDeConfiguration[]::new);
            CatalogueDesModules catalogue = CatalogueDesModules.constituer(List.of(DescripteurDeModule.declarer(
                    ReglesDesServicesRendusDeLEtablissement.MODULE, "1", Set.of(), Set.of("servicerendu"), false)
                    .avecParametres(champs)));
            ParametresDEssai depot = new ParametresDEssai().avec(ICI, ReglesDesServicesRendusDeLEtablissement.MODULE,
                    ReglesDesServicesRendusDeLEtablissement.TOLERANCE, "45");
            ParametresDEtablissement parametres = new ParametresDEtablissement(catalogue, depot,
                    Clock.fixed(MAINTENANT, TORONTO));

            assertThat(ReglesDesServicesRendusDeLEtablissement.selon(parametres).apply(ICI).tolerance())
                    .isEqualTo(Duration.ofMinutes(45));
        }

        @Test
        @DisplayName("un mécanisme offert mais non livré est refusé comme non offert")
        void nonLivre() {
            MecanismesDeConfirmation intervenantSeul = new MecanismesDeConfirmation(
                    List.of(new ConfirmationParLIntervenant()), new ca.vinaitsolution.telesoin.domain.servicerendu.AucuneSignatureSurPlace());
            assertThatThrownBy(() -> intervenantSeul.exiger(ModeDeConfirmation.SAISIE_ADMINISTRATIVE, pilote, visite,
                    null, ReglesDesServicesRendus.parDefaut())).hasMessageContaining("n'est pas offert");
            assertThat(new ConfirmationParLIntervenant().refus().getMessage()).contains("assigné");
            assertThat(new SaisieAdministrative().refus().getMessage()).contains("saisir");
        }
    }

    @Nested
    @DisplayName("Confirmation par le partenaire sous mandat (critère 8.5, ADR-0047)")
    class ParLePartenaire {

        private final ContexteAutorisation julie = new ContexteAutorisation("eesad.julie", ICI, Set.of(),
                EnumSet.of(Role.ROLE_TS_PARTENAIRE), Set.of(AccesAuxServicesRendus.CONFIRMER_POUR_UN_PARTENAIRE));

        private void mandater(Instant depuis, Optional<Instant> jusqua) {
            mandats.confier(new ca.vinaitsolution.telesoin.domain.servicerendu.MandatsDesPartenaires.MandatConfie(
                    demande, SAD, depuis, jusqua));
        }

        @Test
        @DisplayName("le partenaire voit les occurrences de son mandat, au minimum nécessaire, et les confirme")
        void confirmer() {
            mandater(HIER.atStartOfDay(TORONTO).toInstant(), Optional.empty());
            OccurrencePrevue horsMandat = occurrences.prevoir(prevue(SAD, Optional.of(louise), HIER.atTime(13, 0),
                    false, Optional.empty(), Optional.empty()));
            occurrences.prevoir(prevue(SAD, Optional.of(louise), HIER.atTime(15, 0), true, Optional.of(demande),
                    Optional.empty()));
            occurrences.prevoir(prevue(SAD, Optional.of(louise), MAINTENANT.atZone(TORONTO).toLocalDateTime()
                    .plusHours(2), false, Optional.of(demande), Optional.empty()));

            List<VuesDesServicesRendus.VueOccurrenceDuMandat> aConfirmer = confirmer.occurrencesDuPartenaire(julie);
            VueOccurrence vue = confirmer.consulter(julie, visite.identifiant().toString());

            assertThat(aConfirmer).singleElement().satisfies(ligne -> {
                assertThat(ligne.occurrence()).isEqualTo(visite.identifiant().toString());
                assertThat(ligne.confirmee()).isFalse();
                assertThat(ligne.usager()).isEqualTo("Tremblay, Louise");
            });
            assertThat(vue.mecanismes()).containsExactly("PAR_LE_PARTENAIRE");
            assertThat(vue.intervenants()).isEmpty();
            assertThat(vue.ecarts()).isEmpty();
            assertThat(vue.peutProposer()).isFalse();
            assertThatThrownBy(() -> confirmer.consulter(julie, horsMandat.identifiant().toString()))
                    .isInstanceOf(RessourceIntrouvable.class);

            VueOccurrence confirmee = confirmer.confirmer(julie, visite.identifiant().toString(),
                    realise(ModeDeConfirmation.PAR_LE_PARTENAIRE, null));

            assertThat(confirmee.serviceRendu().versions().getFirst().mecanisme()).isEqualTo("PAR_LE_PARTENAIRE");
            assertThat(confirmee.serviceRendu().versions().getFirst().auteur()).isEqualTo("eesad.julie");
            assertThat(confirmer.occurrencesDuPartenaire(julie)).singleElement()
                    .satisfies(ligne -> assertThat(ligne.confirmee()).isTrue());
            assertThat(premieres.signalees()).extracting(ServicesRendusEnMemoire.Premieres.Signalee::demande)
                    .containsExactly(demande);
        }

        @Test
        @DisplayName("hors mandat, ou mandat confié après l'occurrence, l'occurrence est introuvable")
        void horsMandat() {
            assertThatThrownBy(() -> confirmer.confirmer(julie, visite.identifiant().toString(),
                    realise(ModeDeConfirmation.PAR_LE_PARTENAIRE, null))).isInstanceOf(RessourceIntrouvable.class);
            mandater(MAINTENANT, Optional.empty());
            assertThat(confirmer.occurrencesDuPartenaire(julie)).isEmpty();
            assertThatThrownBy(() -> confirmer.consulter(julie, visite.identifiant().toString()))
                    .isInstanceOf(RessourceIntrouvable.class);
        }

        @Test
        @DisplayName("l'intervenant n'emploie pas le mécanisme du partenaire, ni le partenaire celui de l'administration")
        void mecanismesCroises() {
            mandater(HIER.atStartOfDay(TORONTO).toInstant(), Optional.empty());

            assertThatThrownBy(() -> confirmer.confirmer(infA, visite.identifiant().toString(),
                    realise(ModeDeConfirmation.PAR_LE_PARTENAIRE, null))).isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> confirmer.confirmer(julie, visite.identifiant().toString(),
                    realise(ModeDeConfirmation.SAISIE_ADMINISTRATIVE, "Feuille"))).isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> confirmer.occurrencesDuPartenaire(infA)).isInstanceOf(AccesRefuse.class);
            String service = confirmerLaVisite();
            assertThatThrownBy(() -> corriger.proposer(infA, service, new CommandeCorrection(
                    realise(ModeDeConfirmation.PAR_LE_PARTENAIRE, null), "Erreur de saisie")))
                    .isInstanceOf(AccesRefuse.class).hasMessageContaining("Seul un partenaire");
            regles = new ReglesDesServicesRendus(Set.of(ModeDeConfirmation.PAR_L_INTERVENANT), null, null);
            assertThatThrownBy(() -> confirmer.confirmer(julie, visite.identifiant().toString(),
                    realise(ModeDeConfirmation.PAR_LE_PARTENAIRE, null))).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("n'est pas offert");
        }
    }

    @Nested
    @DisplayName("Appels reliés aux occurrences planifiées (5.8, ADR-0074)")
    class Appels {

        private final List<AppelTenu> tenus = new ArrayList<>();
        private final List<LienDAppel> lies = new ArrayList<>();
        private RelierLesAppels relier;

        @BeforeEach
        void preparer() {
            relier = new RelierLesAppels(sources, (contexte, usager, periode) -> tenus.stream()
                    .filter(appel -> appel.usager().equals(usager))
                    .filter(appel -> !appel.ouvertA().isBefore(periode.debut()) && appel.ouvertA().isBefore(periode.fin()))
                    .toList(), new DepotLiensDAppel() {
                        @Override
                        public void lier(LienDAppel lien) {
                            lies.add(lien);
                        }

                        @Override
                        public List<LienDAppel> deLOccurrence(ContexteAutorisation contexte, UUID occurrence) {
                            return lies.stream().filter(lien -> lien.occurrence().equals(occurrence)).toList();
                        }
                    });
        }

        private AppelTenu appel(IdentifiantUsager usager, LocalDateTime ouvert, int minutes) {
            Instant debut = ouvert.atZone(TORONTO).toInstant();
            AppelTenu appel = new AppelTenu(UUID.randomUUID(), usager, debut, Optional.of(debut.plusSeconds(30)),
                    Optional.of(debut.plusSeconds(30 + 60L * minutes)), true);
            tenus.add(appel);
            return appel;
        }

        @Test
        @DisplayName("les appels du jour avec l'usager sont proposés; relié, un appel donne les heures de la conversation")
        void relier() {
            AppelTenu duJour = appel(louise, HIER.atTime(9, 2), 25);
            appel(louise, HIER.minusDays(1).atTime(9, 0), 10);
            appel(new IdentifiantUsager(UUID.randomUUID()), HIER.atTime(9, 0), 10);

            RelierLesAppels.VueAppelsDeLOccurrence avant = relier.appels(infA, visite.identifiant().toString());
            assertThat(avant.relies()).isEmpty();
            assertThat(avant.candidats()).singleElement().satisfies(candidat -> {
                assertThat(candidat.appel()).isEqualTo(duJour.appel().toString());
                assertThat(candidat.debut()).isEqualTo("2027-03-01T09:02:30");
                assertThat(candidat.minutes()).isEqualTo(25);
                assertThat(candidat.avecVideo()).isTrue();
            });

            RelierLesAppels.VueAppelsDeLOccurrence apres = relier.relier(infA, visite.identifiant().toString(),
                    duJour.appel());
            relier.relier(infA, visite.identifiant().toString(), duJour.appel());
            assertThat(apres.relies()).extracting(RelierLesAppels.VueAppelTenu::appel)
                    .containsExactly(duJour.appel().toString());
            assertThat(apres.candidats()).isEmpty();
            assertThat(lies).as("relier deux fois ne relie qu'une fois").hasSize(1);
            assertThat(lies.getFirst().par()).isEqualTo("inf.a");
        }

        @Test
        @DisplayName("un appel d'un autre jour ou d'un autre usager ne se relie pas; un appel sans réponse n'a pas d'heures")
        void refus() {
            AppelTenu veille = appel(louise, HIER.minusDays(1).atTime(9, 0), 10);
            assertThatThrownBy(() -> relier.relier(infA, visite.identifiant().toString(), veille.appel()))
                    .hasMessageContaining("le jour de l'occurrence");
            Instant ouvert = HIER.atTime(11, 0).atZone(TORONTO).toInstant();
            tenus.add(new AppelTenu(UUID.randomUUID(), louise, ouvert, Optional.empty(), Optional.empty(), false));
            assertThat(relier.appels(infA, visite.identifiant().toString()).candidats()).singleElement()
                    .satisfies(manque -> {
                        assertThat(manque.debut()).isNull();
                        assertThat(manque.minutes()).isNull();
                    });
            assertThat(lies).isEmpty();
        }
    }

    @Nested
    @DisplayName("Consultations reliées aux occurrences planifiées (5.8, ADR-0076)")
    class Consultations {

        private final List<ca.vinaitsolution.telesoin.domain.servicerendu.ConsultationTenue> tenues = new ArrayList<>();
        private final List<ca.vinaitsolution.telesoin.domain.servicerendu.LienDeConsultation> reliees = new ArrayList<>();
        private RelierLesConsultations relier;

        @BeforeEach
        void preparer() {
            relier = new RelierLesConsultations(sources, (contexte, usager, periode) -> tenues.stream()
                    .filter(une -> une.usager().equals(usager))
                    .filter(une -> !une.realiseeA().isBefore(periode.debut()) && une.realiseeA().isBefore(periode.fin()))
                    .toList(),
                    new ca.vinaitsolution.telesoin.domain.servicerendu.DepotLiensDeConsultation() {
                        @Override
                        public void lier(ca.vinaitsolution.telesoin.domain.servicerendu.LienDeConsultation lien) {
                            reliees.add(lien);
                        }

                        @Override
                        public List<ca.vinaitsolution.telesoin.domain.servicerendu.LienDeConsultation> deLOccurrence(
                                ContexteAutorisation contexte, UUID occurrence) {
                            return reliees.stream().filter(lien -> lien.occurrence().equals(occurrence)).toList();
                        }
                    });
        }

        private ca.vinaitsolution.telesoin.domain.servicerendu.ConsultationTenue consulter(IdentifiantUsager qui,
                                                                                           LocalDateTime realisee) {
            var tenue = new ca.vinaitsolution.telesoin.domain.servicerendu.ConsultationTenue(UUID.randomUUID(), qui,
                    realisee.atZone(TORONTO).toInstant(), "Suivi de plaie", "inf.a");
            tenues.add(tenue);
            return tenue;
        }

        @Test
        @DisplayName("les consultations du jour avec l'usager sont proposées; reliée une fois, elle ne l'est plus")
        void relier() {
            var duJour = consulter(louise, HIER.atTime(9, 10));
            consulter(louise, HIER.minusDays(1).atTime(9, 0));
            consulter(new IdentifiantUsager(UUID.randomUUID()), HIER.atTime(9, 0));

            RelierLesConsultations.VueConsultationsDeLOccurrence avant = relier.consultations(infA,
                    visite.identifiant().toString());
            assertThat(avant.reliees()).isEmpty();
            assertThat(avant.candidates()).singleElement().satisfies(candidate -> {
                assertThat(candidate.consultation()).isEqualTo(duJour.consultation().toString());
                assertThat(candidate.realiseeA()).isEqualTo("2027-03-01T09:10");
                assertThat(candidate.motif()).isEqualTo("Suivi de plaie");
                assertThat(candidate.auteur()).isEqualTo("inf.a");
            });

            RelierLesConsultations.VueConsultationsDeLOccurrence apres = relier.relier(infA,
                    visite.identifiant().toString(), duJour.consultation());
            relier.relier(infA, visite.identifiant().toString(), duJour.consultation());
            assertThat(apres.reliees()).extracting(RelierLesConsultations.VueConsultationTenue::consultation)
                    .containsExactly(duJour.consultation().toString());
            assertThat(apres.candidates()).isEmpty();
            assertThat(reliees).as("relier deux fois ne relie qu'une fois").hasSize(1);
        }

        @Test
        @DisplayName("une consultation d'un autre jour ne se relie pas")
        void refus() {
            var veille = consulter(louise, HIER.minusDays(1).atTime(9, 0));
            assertThatThrownBy(() -> relier.relier(infA, visite.identifiant().toString(), veille.consultation()))
                    .hasMessageContaining("le jour de l'occurrence");
            assertThat(reliees).isEmpty();
        }
    }
}
