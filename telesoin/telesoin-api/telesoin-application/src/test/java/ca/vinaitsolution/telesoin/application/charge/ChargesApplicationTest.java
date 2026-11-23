package ca.vinaitsolution.telesoin.application.charge;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.charge.GererLesAttributionsDeCas.CommandeAttribution;
import ca.vinaitsolution.telesoin.application.charge.GererLesAttributionsDeCas.CommandeFin;
import ca.vinaitsolution.telesoin.application.charge.VuesDesCharges.VueAttributionsDeLUsager;
import ca.vinaitsolution.telesoin.application.charge.VuesDesCharges.VueChargeDIntervenant;
import ca.vinaitsolution.telesoin.application.charge.VuesDesCharges.VueChargeDeCas;
import ca.vinaitsolution.telesoin.application.charge.VuesDesCharges.VueChargeDeTerritoire;
import ca.vinaitsolution.telesoin.application.charge.VuesDesCharges.VueChargeDeTravail;
import ca.vinaitsolution.telesoin.application.charge.VuesDesCharges.VueHeures;
import ca.vinaitsolution.telesoin.application.charge.VuesDesCharges.VueValeur;
import ca.vinaitsolution.telesoin.application.doubles.ChargesEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.ParametresDEssai;
import ca.vinaitsolution.telesoin.application.doubles.ReferentielsDEssai;
import ca.vinaitsolution.telesoin.application.doubles.SocleOrganisationnelEnMemoire;
import ca.vinaitsolution.telesoin.application.organisation.ParametresDesLieux;
import ca.vinaitsolution.telesoin.application.plateforme.ParametresDEtablissement;
import ca.vinaitsolution.telesoin.application.usager.ConsulterLaChargeDesTerritoires;
import ca.vinaitsolution.telesoin.domain.charge.ActiviteDeTravail;
import ca.vinaitsolution.telesoin.domain.charge.AttributionDeCas;
import ca.vinaitsolution.telesoin.domain.charge.ReferentielsDesCharges;
import ca.vinaitsolution.telesoin.domain.charge.RoleAupresDeLUsager;
import ca.vinaitsolution.telesoin.domain.charge.Trace;
import ca.vinaitsolution.telesoin.domain.organisation.CibleDeSurcharge;
import ca.vinaitsolution.telesoin.domain.organisation.Equipe;
import ca.vinaitsolution.telesoin.domain.organisation.PointDeService;
import ca.vinaitsolution.telesoin.domain.organisation.PortDAttache;
import ca.vinaitsolution.telesoin.domain.organisation.ReferentielsDeLOrganisation;
import ca.vinaitsolution.telesoin.domain.organisation.SurchargeDeParametre;
import ca.vinaitsolution.telesoin.domain.organisation.Territoire;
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
import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.ChampDeConfiguration;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.DescripteurDeModule;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.usager.RattachementDeLUsager;
import ca.vinaitsolution.telesoin.domain.usager.SourceUsager;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Lot E4 — critères 5.9 et 5.10 du Devis (ADR-0045) : charge de travail planifiée et réalisée d'une équipe et de
 * ses intervenants; attribution des usagers aux intervenants, historique, charge de cas rapportée à la cible.
 * Aujourd'hui : lundi 15 mars 2027, 10 h à Toronto.
 */
@DisplayName("Charges de travail et de cas (critères 5.9, 5.10)")
class ChargesApplicationTest {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final IdentifiantEtablissement VOISIN = IdentifiantEtablissement.abitibiTemiscamingue();
    private static final ZoneId TORONTO = ZoneId.of("America/Toronto");
    private static final Instant MAINTENANT = Instant.parse("2027-03-15T14:00:00Z");
    private static final LocalDate AUJOURD_HUI = LocalDate.of(2027, 3, 15);
    private static final IdentifiantEquipe SAD = new IdentifiantEquipe(new UUID(8, 1));
    private static final IdentifiantEquipe NUIT = new IdentifiantEquipe(new UUID(8, 2));
    private static final String CIBLE = ConsulterLaChargeDesTerritoires.CHARGE_CIBLE;
    private static final CatalogueDesModules CATALOGUE = CatalogueDesModules.constituer(List.of(
            DescripteurDeModule.declarer("usager", "1", Set.of(), Set.of("usager"), true)
                    .avecParametres(ChampDeConfiguration.entier(CIBLE, 0, 500, 0)).localisables(CIBLE)));
    private static final Set<String> DU_PILOTAGE = Set.of(AccesAuxCharges.TRAVAIL, AccesAuxCharges.CAS,
            AccesAuxCharges.ATTRIBUER);

    private final ContexteAutorisation pilote = new ContexteAutorisation("pilote", ICI, Set.of(),
            EnumSet.of(Role.ROLE_TS_PILOTAGE), DU_PILOTAGE);
    private final ContexteAutorisation piloteDeNuit = new ContexteAutorisation("pil.nuit", ICI, Set.of(),
            EnumSet.of(Role.ROLE_TS_PILOTAGE), DU_PILOTAGE).avecPortee(DU_PILOTAGE);
    private final ContexteAutorisation intervenante = new ContexteAutorisation("inf.a", ICI, Set.of(),
            EnumSet.of(Role.ROLE_TS_INTERVENANT), Set.of());
    private final ContexteAutorisation voisin = new ContexteAutorisation("pilote", VOISIN, Set.of(),
            EnumSet.of(Role.ROLE_TS_PILOTAGE), DU_PILOTAGE);

    private ReferentielsDEssai referentiels;
    private DepotsEnMemoire.Organisation organisation;
    private DepotsEnMemoire.Usagers usagers;
    private SocleOrganisationnelEnMemoire.Rattachements rattachements;
    private SocleOrganisationnelEnMemoire.Ports ports;
    private SocleOrganisationnelEnMemoire.Surcharges surcharges;
    private ParametresDEssai parametres;
    private ChargesEnMemoire.Attributions attributions;
    private ChargesEnMemoire.Activites activites;
    private ConsulterLaChargeDeTravail travail;
    private ConsulterLaChargeDeCas cas;
    private GererLesAttributionsDeCas gerer;

    @BeforeEach
    void preparer() {
        referentiels = new ReferentielsDEssai();
        organisation = new DepotsEnMemoire.Organisation();
        usagers = new DepotsEnMemoire.Usagers();
        rattachements = new SocleOrganisationnelEnMemoire.Rattachements();
        ports = new SocleOrganisationnelEnMemoire.Ports();
        surcharges = new SocleOrganisationnelEnMemoire.Surcharges();
        Clock horloge = Clock.fixed(MAINTENANT, TORONTO);
        parametres = new ParametresDEssai(horloge);
        attributions = new ChargesEnMemoire.Attributions();
        activites = new ChargesEnMemoire.Activites();
        ParametresDEtablissement lecture = new ParametresDEtablissement(CATALOGUE, parametres, horloge);
        AtomicLong compteur = new AtomicLong();
        SourcesDesCharges sources = new SourcesDesCharges(attributions, activites,
                new SourcesDesCharges.Ailleurs(organisation, ports, usagers, rattachements), referentiels.consultation(),
                new ParametresDesLieux(lecture, CATALOGUE, surcharges), lecture,
                () -> new UUID(0xE4, compteur.incrementAndGet()));
        travail = new ConsulterLaChargeDeTravail(sources);
        cas = new ConsulterLaChargeDeCas(sources);
        gerer = new GererLesAttributionsDeCas(sources);
        organisation.enregistrerTerritoire(new Territoire("BAIE", ICI, "La Baie-des-Chaleurs"));
        organisation.enregistrerTerritoire(new Territoire("ROCHER", ICI, "Le Rocher-Percé"));
        organisation.enregistrerPointDeService(new PointDeService("UNITE-1", ICI, "BAIE", "CLSC de Paspébiac", null));
        organisation.enregistrerPointDeService(new PointDeService("UNITE-2", ICI, "BAIE", "CLSC de Caplan", null));
        organisation.enregistrerPointDeService(new PointDeService("UNITE-3", ICI, "ROCHER", "CLSC de Chandler", null));
        organisation.enregistrerEquipe(Equipe.constituer(SAD, ICI, "UNITE-1", "Équipe SAD",
                Set.of("inf.a", "inf.b", "inf.c", "pilote")));
        organisation.enregistrerEquipe(Equipe.constituer(NUIT, ICI, "UNITE-3", "Nuit", Set.of("inf.d", "pil.nuit")));
    }

    private UUID valeur(String type, String code) {
        return referentiels.valeur(ICI, type, code);
    }

    private IdentifiantUsager inscrire(IdentifiantEtablissement ou, int rang, String nom) {
        String debut = "GAGP4001%02d1".formatted(rang + 1);
        String nam = IntStream.rangeClosed(0, 9).mapToObj(chiffre -> debut + chiffre)
                .filter(NumeroAssuranceMaladie::estValide).findFirst().orElseThrow();
        Usager usager = Usager.inscrire(ou, new Usager.Identite(new NumeroAssuranceMaladie(nam), nom, "Prénom",
                LocalDate.of(1940, 1, 1), null, null), SourceUsager.SAISIE_MANUELLE, MAINTENANT, "essai");
        usagers.enregistrer(usager);
        return usager.identifiant();
    }

    private void rattacher(IdentifiantUsager usager, String territoire, String... programmes) {
        rattachements.enregistrer(new RattachementDeLUsager(usager, ICI, Optional.ofNullable(territoire),
                java.util.Arrays.stream(programmes).map(code -> new IdentifiantValeur(valeur(
                        ReferentielsDeLOrganisation.PROGRAMME, code))).collect(java.util.stream.Collectors.toSet())));
    }

    private ActiviteDeTravail activite(IdentifiantEquipe equipe, String mode, LocalDate jour, int minutes,
                                       Optional<IdentifiantUsager> usager, Set<String> intervenants, Integer rendues) {
        return new ActiviteDeTravail(UUID.randomUUID(), equipe, usager,
                new IdentifiantValeur(valeur(ReferentielsDeLaPlanification.MODE, mode)), jour,
                Duration.ofMinutes(minutes), false, intervenants, Optional.ofNullable(rendues).map(Duration::ofMinutes));
    }

    private VueAttributionsDeLUsager attribuer(IdentifiantUsager usager, String intervenant, String role,
                                               LocalDate debut) {
        return gerer.attribuer(pilote, new CommandeAttribution(usager.valeur().toString(), intervenant,
                valeur(ReferentielsDesCharges.ROLE, role), debut));
    }

    @Nested
    @DisplayName("Charge de travail (5.9)")
    class ChargeDeTravail {

        private IdentifiantUsager louise;
        private IdentifiantUsager marcel;

        @BeforeEach
        void prevoir() {
            louise = inscrire(ICI, 1, "Tremblay");
            marcel = inscrire(ICI, 2, "Bujold");
            rattacher(louise, "BAIE", "SAPA");
            rattacher(marcel, "ROCHER", "SAPA");
            activites.prevoir(activite(SAD, "VISITE_A_DOMICILE", AUJOURD_HUI.minusDays(3), 60, Optional.of(louise),
                            Set.of("inf.a"), 45))
                    .prevoir(activite(SAD, "APPEL", AUJOURD_HUI.minusDays(2), 30, Optional.of(marcel), Set.of("inf.b"),
                            30))
                    .prevoir(activite(SAD, "COORDINATION", AUJOURD_HUI.plusDays(1), 60, Optional.empty(), Set.of(),
                            null))
                    .prevoir(activite(NUIT, "VISITE_A_DOMICILE", AUJOURD_HUI.minusDays(1), 90, Optional.of(louise),
                            Set.of("inf.a", "inf.d"), 90))
                    .prevoir(activite(SAD, "APPEL", LocalDate.of(2027, 2, 28), 30, Optional.of(louise),
                            Set.of("inf.a"), 30));
        }

        @Test
        @DisplayName("par défaut : le mois en cours, la première équipe de sa portée, planifié contre réalisé")
        void parDefaut() {
            VueChargeDeTravail vue = travail.consulter(pilote, new ConsulterLaChargeDeTravail.Filtres(null, null, null,
                    null, null));

            assertThat(vue.du()).isEqualTo(LocalDate.of(2027, 3, 1));
            assertThat(vue.au()).isEqualTo(LocalDate.of(2027, 3, 31));
            assertThat(vue.equipes()).extracting(VueValeur::libelle).containsExactly("Nuit", "Équipe SAD");
            assertThat(vue.equipe()).isEqualTo(NUIT.valeur().toString());
            assertThat(activites.dernierePeriode().debut()).isEqualTo(Instant.parse("2027-03-01T05:00:00Z"));
            assertThat(vue.territoires()).extracting(VueValeur::id).containsExactly("BAIE", "ROCHER");
            assertThat(vue.modes()).hasSize(6);
        }

        @Test
        @DisplayName("l'équipe SAD : ses activités une fois, chacun la sienne, celles d'ailleurs comprises")
        void equipe() {
            VueChargeDeTravail vue = travail.consulter(pilote, new ConsulterLaChargeDeTravail.Filtres(SAD.valeur(),
                    AUJOURD_HUI.minusDays(7), AUJOURD_HUI.plusDays(7), " ", null));

            assertThat(vue.deLEquipe()).isEqualTo(new VueHeures(150, 75, -75, 50, 3, 90, 75));
            assertThat(vue.nonAssignees().minutesPlanifiees()).isEqualTo(60);
            assertThat(vue.intervenants()).extracting(ligne -> ligne.intervenant() + ":" + ligne.membre() + ":"
                    + ligne.heures().minutesPlanifiees() + "/" + ligne.heures().minutesRealisees())
                    .containsExactly("inf.a:true:150/135", "inf.b:true:30/30", "inf.c:true:0/0", "pilote:true:0/0");
            assertThat(vue.parMode()).extracting(mode -> mode.mode().libelle())
                    .containsExactly("Activité de coordination", "Appel", "Visite à domicile");
        }

        @Test
        @DisplayName("filtrée par mode, puis par territoire de résidence : sans usager, une activité n'y réside pas")
        void filtres() {
            UUID appel = valeur(ReferentielsDeLaPlanification.MODE, "APPEL");
            VueChargeDeTravail parMode = travail.consulter(pilote, new ConsulterLaChargeDeTravail.Filtres(SAD.valeur(),
                    AUJOURD_HUI.minusDays(7), AUJOURD_HUI.plusDays(7), null, appel));
            VueChargeDeTravail parTerritoire = travail.consulter(pilote, new ConsulterLaChargeDeTravail.Filtres(
                    SAD.valeur(), AUJOURD_HUI.minusDays(7), AUJOURD_HUI.plusDays(7), "rocher", null));

            assertThat(parMode.mode()).isEqualTo(appel.toString());
            assertThat(parMode.deLEquipe().minutesPlanifiees()).isEqualTo(30);
            assertThat(parTerritoire.territoire()).isEqualTo("rocher");
            assertThat(parTerritoire.deLEquipe().minutesPlanifiees()).isEqualTo(30);
            assertThat(parTerritoire.intervenants()).filteredOn(ligne -> ligne.intervenant().equals("inf.a"))
                    .extracting(ligne -> ligne.heures().minutesPlanifiees()).containsExactly(0L);
        }

        @Test
        @DisplayName("un usager sans rattachement ne réside dans aucun territoire")
        void sansRattachement() {
            IdentifiantUsager rita = inscrire(ICI, 3, "Arsenault");
            activites.prevoir(activite(SAD, "APPEL", AUJOURD_HUI, 30, Optional.of(rita), Set.of("inf.c"), null));

            VueChargeDeTravail vue = travail.consulter(pilote, new ConsulterLaChargeDeTravail.Filtres(SAD.valeur(),
                    AUJOURD_HUI, AUJOURD_HUI, "BAIE", null));

            assertThat(vue.deLEquipe().activites()).isZero();
        }

        @Test
        @DisplayName("une période inversée ou de plus de 92 jours est refusée")
        void periode() {
            assertThatThrownBy(() -> travail.consulter(pilote, new ConsulterLaChargeDeTravail.Filtres(null,
                    AUJOURD_HUI, AUJOURD_HUI.minusDays(1), null, null))).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> travail.consulter(pilote, new ConsulterLaChargeDeTravail.Filtres(null,
                    AUJOURD_HUI, AUJOURD_HUI.plusDays(92), null, null))).hasMessageContaining("92 jours");
            assertThat(travail.consulter(pilote, new ConsulterLaChargeDeTravail.Filtres(null, AUJOURD_HUI,
                    AUJOURD_HUI.plusDays(91), null, null)).au()).isEqualTo(AUJOURD_HUI.plusDays(91));
        }

        @Test
        @DisplayName("une équipe hors de sa portée est introuvable; l'intervenante ne lit pas la charge")
        void portee() {
            assertThatThrownBy(() -> travail.consulter(piloteDeNuit, new ConsulterLaChargeDeTravail.Filtres(
                    SAD.valeur(), null, null, null, null))).isInstanceOf(RessourceIntrouvable.class);
            assertThat(travail.consulter(piloteDeNuit, new ConsulterLaChargeDeTravail.Filtres(null, null, null, null,
                    null)).equipes()).extracting(VueValeur::libelle).containsExactly("Nuit");
            assertThatThrownBy(() -> travail.consulter(intervenante, new ConsulterLaChargeDeTravail.Filtres(null, null,
                    null, null, null))).isInstanceOf(AccesRefuse.class);
        }

        @Test
        @DisplayName("sans équipe dans sa portée, la charge est vide")
        void sansEquipe() {
            VueChargeDeTravail vue = travail.consulter(new ContexteAutorisation("seul", ICI, Set.of(),
                    EnumSet.of(Role.ROLE_TS_PILOTAGE), DU_PILOTAGE).avecPortee(DU_PILOTAGE),
                    new ConsulterLaChargeDeTravail.Filtres(null, null, null, null, null));

            assertThat(vue.equipe()).isNull();
            assertThat(vue.intervenants()).isEmpty();
            assertThat(vue.deLEquipe().tauxDeRealisation()).isEqualTo(-1);
        }
    }

    @Nested
    @DisplayName("Attributions de cas (5.10)")
    class Attributions {

        private IdentifiantUsager louise;

        @BeforeEach
        void inscrireLouise() {
            louise = inscrire(ICI, 1, "Tremblay");
        }

        @Test
        @DisplayName("attribuer aujourd'hui par défaut, puis lire l'historique de l'usager")
        void attribuerEtLire() {
            attribuer(louise, "inf.b", "PROFESSIONNEL", AUJOURD_HUI.minusDays(10));
            VueAttributionsDeLUsager vue = attribuer(louise, " inf.a ", "INTERVENANT_PIVOT", null);

            assertThat(vue.nom()).contains("Tremblay");
            assertThat(vue.le()).isEqualTo(AUJOURD_HUI);
            assertThat(vue.roles()).extracting(VueValeur::libelle)
                    .containsExactly("Intervenant pivot", "Professionnel au dossier");
            assertThat(vue.attributions()).extracting(attribution -> attribution.intervenant() + ":"
                    + attribution.role().libelle() + ":" + attribution.exclusif() + ":" + attribution.debut() + ":"
                    + attribution.active()).containsExactly("inf.a:Intervenant pivot:true:2027-03-15:true",
                    "inf.b:Professionnel au dossier:false:2027-03-05:true");
            assertThat(vue.attributions().get(0).attribueePar()).isEqualTo("pilote");
            assertThat(vue.attributions().get(0).attribueeA()).isEqualTo(MAINTENANT.toString());
            assertThat(gerer.deLUsager(pilote, louise.valeur().toString()).attributions()).hasSize(2);
        }

        @Test
        @DisplayName("un pivot n'a qu'un titulaire; on ne l'attribue ni à venir, ni hors de sa portée")
        void refus() {
            attribuer(louise, "inf.a", "INTERVENANT_PIVOT", null);

            assertThatThrownBy(() -> attribuer(louise, "inf.b", "INTERVENANT_PIVOT", null))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("un titulaire");
            assertThatThrownBy(() -> attribuer(louise, "inf.b", "PROFESSIONNEL", AUJOURD_HUI.plusDays(1)))
                    .hasMessageContaining("au plus tard aujourd'hui");
            assertThatThrownBy(() -> attribuer(louise, "inconnu", "PROFESSIONNEL", null))
                    .hasMessageContaining("membre d'une équipe");
            assertThatThrownBy(() -> gerer.attribuer(pilote, new CommandeAttribution(louise.valeur().toString(), null,
                    valeur(ReferentielsDesCharges.ROLE, "PROFESSIONNEL"), null))).hasMessageContaining("membre");
            assertThatThrownBy(() -> gerer.attribuer(pilote, new CommandeAttribution(louise.valeur().toString(),
                    "inf.b", null, null))).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> gerer.attribuer(piloteDeNuit, new CommandeAttribution(louise.valeur().toString(),
                    "inf.b", valeur(ReferentielsDesCharges.ROLE, "PROFESSIONNEL"), null)))
                    .hasMessageContaining("membre");
        }

        @Test
        @DisplayName("un usager inconnu, mal nommé ou d'un autre établissement est introuvable")
        void usagerIntrouvable() {
            IdentifiantUsager ailleurs = inscrire(VOISIN, 4, "Cyr");

            for (String identifiant : List.of(UUID.randomUUID().toString(), "pas-un-usager",
                    ailleurs.valeur().toString())) {
                assertThatThrownBy(() -> gerer.attribuer(pilote, new CommandeAttribution(identifiant, "inf.a",
                        valeur(ReferentielsDesCharges.ROLE, "PROFESSIONNEL"), null)))
                        .isInstanceOf(RessourceIntrouvable.class);
            }
            assertThatThrownBy(() -> gerer.deLUsager(voisin, louise.valeur().toString()))
                    .isInstanceOf(RessourceIntrouvable.class);
        }

        @Test
        @DisplayName("terminer une attribution : aujourd'hui par défaut, motivée, une seule fois")
        void terminer() {
            String identifiant = attribuer(louise, "inf.a", "INTERVENANT_PIVOT", AUJOURD_HUI.minusDays(5))
                    .attributions().get(0).identifiant();

            VueAttributionsDeLUsager vue = gerer.terminer(pilote, identifiant, new CommandeFin(null, "Réorientation"));

            assertThat(vue.attributions().get(0).fin()).isEqualTo(AUJOURD_HUI);
            assertThat(vue.attributions().get(0).motifDeFin()).isEqualTo("Réorientation");
            assertThat(vue.attributions().get(0).termineePar()).isEqualTo("pilote");
            assertThat(vue.attributions().get(0).active()).isFalse();
            assertThatThrownBy(() -> gerer.terminer(pilote, identifiant, new CommandeFin(AUJOURD_HUI, "Encore")))
                    .hasMessageContaining("déjà pris fin");
            assertThat(attribuer(louise, "inf.b", "INTERVENANT_PIVOT", null).attributions()).hasSize(2);
        }

        @Test
        @DisplayName("une fin sans motif est refusée; une attribution inconnue ou hors portée est introuvable")
        void terminerRefus() {
            String identifiant = attribuer(louise, "inf.a", "INTERVENANT_PIVOT", null).attributions().get(0)
                    .identifiant();
            AttributionDeCas dAilleurs = AttributionDeCas.attribuer(UUID.randomUUID(), VOISIN,
                    new AttributionDeCas.Attribution(louise, "inf.a", new RoleAupresDeLUsager(new IdentifiantValeur(
                            UUID.randomUUID()), false), AUJOURD_HUI, new Trace("x", MAINTENANT)), AUJOURD_HUI);
            attributions.ailleurs(dAilleurs);

            assertThatThrownBy(() -> gerer.terminer(pilote, identifiant, new CommandeFin(AUJOURD_HUI, " ")))
                    .hasMessageContaining("pourquoi");
            for (String inconnue : List.of(UUID.randomUUID().toString(), "pas-une-attribution",
                    dAilleurs.identifiant().toString())) {
                assertThatThrownBy(() -> gerer.terminer(pilote, inconnue, new CommandeFin(null, "Motif")))
                        .isInstanceOf(RessourceIntrouvable.class);
            }
            assertThatThrownBy(() -> gerer.terminer(piloteDeNuit, identifiant, new CommandeFin(null, "Motif")))
                    .isInstanceOf(RessourceIntrouvable.class);
        }

        @Test
        @DisplayName("l'intervenante n'attribue pas, ne termine pas et ne lit pas l'historique")
        void permissions() {
            assertThatThrownBy(() -> gerer.attribuer(intervenante, new CommandeAttribution(louise.valeur().toString(),
                    "inf.a", null, null))).isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> gerer.terminer(intervenante, UUID.randomUUID().toString(),
                    new CommandeFin(null, "Motif"))).isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> gerer.deLUsager(intervenante, louise.valeur().toString()))
                    .isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> cas.consulter(intervenante, null, null)).isInstanceOf(AccesRefuse.class);
        }
    }

    @Nested
    @DisplayName("Charge de cas (5.10)")
    class ChargeDeCas {

        private IdentifiantUsager louise;

        @BeforeEach
        void repartir() {
            parametres.avec(ICI, "usager", CIBLE, "3");
            surcharges.ajouter(ICI, new SurchargeDeParametre(CibleDeSurcharge.unite("UNITE-1"), new CleDeModule("usager"),
                    CIBLE, Optional.of("1"), LocalDate.EPOCH, "admin", Instant.EPOCH));
            surcharges.ajouter(ICI, new SurchargeDeParametre(CibleDeSurcharge.unite("UNITE-2"), new CleDeModule("usager"),
                    CIBLE, Optional.of("0"), LocalDate.EPOCH, "admin", Instant.EPOCH));
            ports.enregistrer(new PortDAttache(ICI, "inf.a", "UNITE-1"));
            ports.enregistrer(new PortDAttache(ICI, "inf.b", "UNITE-3"));
            ports.enregistrer(new PortDAttache(ICI, "inf.c", "UNITE-2"));
            louise = inscrire(ICI, 1, "Tremblay");
            IdentifiantUsager marcel = inscrire(ICI, 2, "Bujold");
            IdentifiantUsager paul = inscrire(ICI, 3, "Cyr");
            IdentifiantUsager rita = inscrire(ICI, 4, "Arsenault");
            rattacher(louise, "BAIE", "SAPA");
            rattacher(marcel, "BAIE", "SANTE_PHYSIQUE");
            rattacher(paul, "ROCHER", "SAPA");
            attribuer(louise, "inf.a", "INTERVENANT_PIVOT", AUJOURD_HUI.minusDays(30));
            attribuer(marcel, "inf.a", "PROFESSIONNEL", AUJOURD_HUI.minusDays(30));
            attribuer(paul, "inf.b", "INTERVENANT_PIVOT", AUJOURD_HUI.minusDays(30));
            attribuer(rita, "inf.d", "PROFESSIONNEL", AUJOURD_HUI.minusDays(30));
            String terminee = attribuer(louise, "inf.c", "PROFESSIONNEL", AUJOURD_HUI.minusDays(30)).attributions()
                    .stream().filter(vue -> vue.intervenant().equals("inf.c")).findFirst().orElseThrow().identifiant();
            gerer.terminer(pilote, terminee, new CommandeFin(AUJOURD_HUI.minusDays(1), "Réorientation"));
        }

        private VueChargeDIntervenant de(VueChargeDeCas vue, String intervenant) {
            return vue.intervenants().stream().filter(ligne -> ligne.intervenant().equals(intervenant)).findFirst()
                    .orElseThrow();
        }

        private VueChargeDeTerritoire territoire(VueChargeDeCas vue, String code) {
            return vue.parTerritoire().stream().filter(ligne -> ligne.code().equals(code)).findFirst().orElseThrow();
        }

        @Test
        @DisplayName("par intervenant : ses usagers contre la cible de son port d'attache, et sa provenance")
        void parIntervenant() {
            VueChargeDeCas vue = cas.consulter(pilote, null, null);

            assertThat(vue.le()).isEqualTo(AUJOURD_HUI);
            assertThat(vue.intervenants()).extracting(VueChargeDIntervenant::intervenant)
                    .containsExactly("inf.a", "inf.b", "inf.c", "inf.d", "pil.nuit", "pilote");
            assertThat(de(vue, "inf.a")).isEqualTo(new VueChargeDIntervenant("inf.a", "CLSC de Paspébiac", 2, 2, 1,
                    "UNITE", 1, 0, 200));
            assertThat(de(vue, "inf.b").placesLibres()).isEqualTo(2);
            assertThat(de(vue, "inf.c").usagers()).as("l'attribution terminée hier ne compte plus").isZero();
            assertThat(de(vue, "inf.c").pourcentage()).isEqualTo(-1);
            assertThat(de(vue, "inf.d").provenance()).isEqualTo("ETABLISSEMENT");
            assertThat(de(vue, "inf.d").unite()).isNull();
            assertThat(vue.roles()).hasSize(2);
            assertThat(vue.programmes()).hasSize(3);
        }

        @Test
        @DisplayName("par territoire puis par programme : rattachés, attribués, capacité des intervenants attachés")
        void parTerritoire() {
            VueChargeDeCas vue = cas.consulter(pilote, null, null);

            VueChargeDeTerritoire baie = territoire(vue, "BAIE");
            assertThat(baie.rattaches()).isEqualTo(2);
            assertThat(baie.attribues()).isEqualTo(2);
            assertThat(baie.capacite()).isEqualTo(1);
            assertThat(baie.capacitePartielle()).as("inf.c, à Caplan, n'a pas de cible").isTrue();
            assertThat(baie.depassement()).isEqualTo(1);
            assertThat(baie.programmes()).extracting(programme -> programme.programme().libelle() + ":"
                    + programme.rattaches() + "/" + programme.attribues())
                    .containsExactly("Santé physique:1/1", "Soutien à l'autonomie des personnes âgées (SAPA):1/1");
            VueChargeDeTerritoire rocher = territoire(vue, "ROCHER");
            assertThat(rocher.capacite()).isEqualTo(3);
            assertThat(rocher.capacitePartielle()).isFalse();
            assertThat(rocher.sansIntervenant()).isZero();
        }

        @Test
        @DisplayName("filtrée par territoire : seuls ceux qui y ont des usagers ou leur port d'attache")
        void filtreTerritoire() {
            VueChargeDeCas vue = cas.consulter(pilote, " baie ", null);

            assertThat(vue.territoire()).isEqualTo("BAIE");
            assertThat(vue.intervenants()).extracting(VueChargeDIntervenant::intervenant)
                    .containsExactly("inf.a", "inf.c");
            assertThat(vue.parTerritoire()).extracting(VueChargeDeTerritoire::code).containsExactly("BAIE");
        }

        @Test
        @DisplayName("filtrée par programme : les usagers qui en relèvent, et le programme seul")
        void filtreProgramme() {
            UUID sapa = valeur(ReferentielsDeLOrganisation.PROGRAMME, "SAPA");
            VueChargeDeCas vue = cas.consulter(pilote, "", sapa);

            assertThat(vue.programme()).isEqualTo(sapa.toString());
            assertThat(vue.intervenants()).extracting(ligne -> ligne.intervenant() + ":" + ligne.usagersRetenus() + "/"
                    + ligne.usagers()).containsExactly("inf.a:1/2", "inf.b:1/1");
            assertThat(territoire(vue, "BAIE").rattaches()).isEqualTo(1);
            assertThat(territoire(vue, "BAIE").attribues()).isEqualTo(1);
            assertThat(territoire(vue, "BAIE").programmes()).hasSize(1);
        }

        @Test
        @DisplayName("limitée à son équipe : les membres de ses équipes et leurs usagers seulement")
        void portee() {
            VueChargeDeCas vue = cas.consulter(piloteDeNuit, null, null);

            assertThat(vue.intervenants()).extracting(VueChargeDIntervenant::intervenant)
                    .containsExactly("inf.d", "pil.nuit");
            assertThat(territoire(vue, "BAIE").attribues()).isZero();
        }

        @Test
        @DisplayName("la fin de l'attribution d'un usager de sa portée reste possible, l'historique reste complet")
        void historique() {
            assertThat(gerer.deLUsager(pilote, louise.valeur().toString()).attributions())
                    .extracting(vue -> vue.intervenant() + ":" + vue.active())
                    .containsExactlyInAnyOrder("inf.a:true", "inf.c:false");
        }
    }
}
