package ca.vinaitsolution.telesoin.application.bdd.charge;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.charge.ConsulterLaChargeDeCas;
import ca.vinaitsolution.telesoin.application.charge.ConsulterLaChargeDeTravail;
import ca.vinaitsolution.telesoin.application.charge.GererLesAttributionsDeCas;
import ca.vinaitsolution.telesoin.application.charge.SourcesDesCharges;
import ca.vinaitsolution.telesoin.application.charge.VuesDesCharges.VueAttributionsDeLUsager;
import ca.vinaitsolution.telesoin.application.charge.VuesDesCharges.VueChargeDeTravail;
import ca.vinaitsolution.telesoin.application.doubles.ChargesEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.ParametresDEssai;
import ca.vinaitsolution.telesoin.application.doubles.ReferentielsDEssai;
import ca.vinaitsolution.telesoin.application.doubles.SocleOrganisationnelEnMemoire;
import ca.vinaitsolution.telesoin.application.organisation.ParametresDesLieux;
import ca.vinaitsolution.telesoin.application.plateforme.ParametresDEtablissement;
import ca.vinaitsolution.telesoin.application.usager.ConsulterLaChargeDesTerritoires;
import ca.vinaitsolution.telesoin.domain.charge.ActiviteDeTravail;
import ca.vinaitsolution.telesoin.domain.charge.ReferentielsDesCharges;
import ca.vinaitsolution.telesoin.domain.organisation.Equipe;
import ca.vinaitsolution.telesoin.domain.organisation.Territoire;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.planification.ReferentielsDeLaPlanification;
import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.ChampDeConfiguration;
import ca.vinaitsolution.telesoin.domain.plateforme.DescripteurDeModule;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.usager.RattachementDeLUsager;
import ca.vinaitsolution.telesoin.domain.usager.SourceUsager;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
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

/**
 * Étapes de « Consulter les charges et attribuer les cas selon ses droits » (US-413, CE-01 à CE-08), sur doubles
 * en mémoire. Aujourd'hui : lundi 15 mars 2027 à Toronto; la cible de l'établissement est de 2 usagers.
 */
public class EtapesDesCharges {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final Instant MAINTENANT = Instant.parse("2027-03-15T14:00:00Z");
    private static final LocalDate AUJOURD_HUI = LocalDate.of(2027, 3, 15);
    private static final IdentifiantEquipe SAD = new IdentifiantEquipe(new UUID(8, 1));
    private static final IdentifiantEquipe NUIT = new IdentifiantEquipe(new UUID(8, 2));
    private static final String CIBLE = ConsulterLaChargeDesTerritoires.CHARGE_CIBLE;
    private static final Set<String> DU_PILOTAGE = Set.of("charges.travail.consulter", "charges.cas.consulter",
            "charges.cas.attribuer");

    private final ContexteAutorisation pilote = new ContexteAutorisation("pilote", ICI, Set.of(),
            EnumSet.of(Role.ROLE_TS_PILOTAGE), DU_PILOTAGE);
    private final ContexteAutorisation piloteDeNuit = new ContexteAutorisation("pil.nuit", ICI, Set.of(),
            EnumSet.of(Role.ROLE_TS_PILOTAGE), DU_PILOTAGE).avecPortee(DU_PILOTAGE);
    private final ContexteAutorisation intervenante = new ContexteAutorisation("inf.a", ICI, Set.of(),
            EnumSet.of(Role.ROLE_TS_INTERVENANT), Set.of());

    private final ReferentielsDEssai referentiels = new ReferentielsDEssai();
    private final ChargesEnMemoire.Activites activites = new ChargesEnMemoire.Activites();
    private final ConsulterLaChargeDeTravail travail;
    private final ConsulterLaChargeDeCas cas;
    private final GererLesAttributionsDeCas gerer;
    private final IdentifiantUsager louise;
    private VueChargeDeTravail charge;
    private VueAttributionsDeLUsager historique;
    private RuntimeException refus;

    public EtapesDesCharges() {
        DepotsEnMemoire.Organisation organisation = new DepotsEnMemoire.Organisation();
        DepotsEnMemoire.Usagers usagers = new DepotsEnMemoire.Usagers();
        SocleOrganisationnelEnMemoire.Rattachements rattachements = new SocleOrganisationnelEnMemoire.Rattachements();
        Clock horloge = Clock.fixed(MAINTENANT, ZoneId.of("America/Toronto"));
        ParametresDEssai parametres = new ParametresDEssai(horloge).avec(ICI, "usager", CIBLE, "2");
        CatalogueDesModules catalogue = CatalogueDesModules.constituer(List.of(DescripteurDeModule
                .declarer("usager", "1", Set.of(), Set.of("usager"), true)
                .avecParametres(ChampDeConfiguration.entier(CIBLE, 0, 500, 0)).localisables(CIBLE)));
        ParametresDEtablissement lecture = new ParametresDEtablissement(catalogue, parametres, horloge);
        AtomicLong compteur = new AtomicLong();
        SourcesDesCharges sources = new SourcesDesCharges(new ChargesEnMemoire.Attributions(), activites,
                new SourcesDesCharges.Ailleurs(organisation, new SocleOrganisationnelEnMemoire.Ports(), usagers,
                        rattachements), referentiels.consultation(), new ParametresDesLieux(lecture, catalogue,
                new SocleOrganisationnelEnMemoire.Surcharges()), lecture, () -> new UUID(0xB4, compteur.incrementAndGet()));
        travail = new ConsulterLaChargeDeTravail(sources);
        cas = new ConsulterLaChargeDeCas(sources);
        gerer = new GererLesAttributionsDeCas(sources);
        organisation.enregistrerTerritoire(new Territoire("BAIE", ICI, "La Baie-des-Chaleurs"));
        organisation.enregistrerTerritoire(new Territoire("ROCHER", ICI, "Le Rocher-Percé"));
        organisation.enregistrerEquipe(Equipe.constituer(SAD, ICI, "UNITE-1", "Équipe SAD",
                Set.of("inf.a", "inf.b", "pilote")));
        organisation.enregistrerEquipe(Equipe.constituer(NUIT, ICI, "UNITE-1", "Nuit", Set.of("pil.nuit")));
        Usager usager = Usager.inscrire(ICI, new Usager.Identite(new NumeroAssuranceMaladie("TREL48031212"),
                "Tremblay", "Louise", LocalDate.of(1948, 3, 12), null, null), SourceUsager.SAISIE_MANUELLE,
                MAINTENANT, "agent");
        usagers.enregistrer(usager);
        louise = usager.identifiant();
        rattachements.enregistrer(new RattachementDeLUsager(louise, ICI, Optional.of("BAIE"), Set.of()));
    }

    private void tenter(Runnable geste) {
        try {
            geste.run();
        } catch (RuntimeException refusee) {
            refus = refusee;
        }
    }

    private void consulter(ContexteAutorisation contexte, String territoire) {
        tenter(() -> charge = travail.consulter(contexte, new ConsulterLaChargeDeTravail.Filtres(SAD.valeur(),
                AUJOURD_HUI.minusDays(7), AUJOURD_HUI, territoire, null)));
    }

    private void attribuer(ContexteAutorisation contexte, String intervenant, String role) {
        tenter(() -> historique = gerer.attribuer(contexte, new GererLesAttributionsDeCas.CommandeAttribution(
                louise.valeur().toString(), intervenant, referentiels.valeur(ICI, ReferentielsDesCharges.ROLE, role),
                null)));
    }

    @Etantdonné("une équipe SAD où la visite de Louise, de {int} minutes, assignée à {string}, a été rendue en {int} minutes")
    public void visite(int minutes, String intervenant, int rendues) {
        activites.prevoir(new ActiviteDeTravail(UUID.randomUUID(), SAD, Optional.of(louise), new IdentifiantValeur(
                referentiels.valeur(ICI, ReferentielsDeLaPlanification.MODE, "VISITE_A_DOMICILE")),
                AUJOURD_HUI.minusDays(1), Duration.ofMinutes(minutes), false, Set.of(intervenant),
                Optional.of(Duration.ofMinutes(rendues))));
    }

    @Quand("le pilotage consulte la charge de travail de l'équipe SAD")
    public void pilotageConsulte() {
        consulter(pilote, null);
    }

    @Quand("le pilotage consulte la charge de travail de l'équipe SAD pour le territoire {string}")
    public void pilotageFiltre(String territoire) {
        consulter(pilote, territoire);
    }

    @Quand("le pilotage de nuit consulte la charge de travail de l'équipe SAD")
    public void nuitConsulte() {
        consulter(piloteDeNuit, null);
    }

    @Quand("l'intervenante consulte la charge de travail de l'équipe SAD")
    public void intervenanteConsulte() {
        consulter(intervenante, null);
    }

    @Alors("la charge de travail de {string} est de {int} minutes planifiées et {int} réalisées")
    public void chargeDe(String intervenant, int planifiees, int realisees) {
        assertThat(charge.intervenants()).filteredOn(ligne -> ligne.intervenant().equals(intervenant))
                .singleElement().satisfies(ligne -> {
                    assertThat(ligne.heures().minutesPlanifiees()).isEqualTo(planifiees);
                    assertThat(ligne.heures().minutesRealisees()).isEqualTo(realisees);
                });
    }

    @Alors("la charge consultée est introuvable")
    public void introuvable() {
        assertThat(refus).isInstanceOf(RessourceIntrouvable.class);
    }

    @Alors("la charge est refusée faute de droit")
    public void refuseeFauteDeDroit() {
        assertThat(refus).isInstanceOf(AccesRefuse.class);
    }

    @Quand("le pilotage attribue Louise à {string} comme {string}")
    public void pilotageAttribue(String intervenant, String role) {
        attribuer(pilote, intervenant, role);
    }

    @Etantdonné("le pilotage a attribué Louise à {string} comme {string}")
    public void pilotageAAttribue(String intervenant, String role) {
        attribuer(pilote, intervenant, role);
        assertThat(refus).isNull();
    }

    @Quand("le pilotage de nuit attribue Louise à {string} comme {string}")
    public void nuitAttribue(String intervenant, String role) {
        attribuer(piloteDeNuit, intervenant, role);
    }

    @Quand("le pilotage termine cette attribution pour « Réorientation »")
    public void terminer() {
        tenter(() -> historique = gerer.terminer(pilote, historique.attributions().get(0).identifiant(),
                new GererLesAttributionsDeCas.CommandeFin(null, "Réorientation")));
    }

    @Alors("l'historique de Louise montre {string} actif")
    public void actif(String intervenant) {
        assertThat(historique.attributions()).anySatisfy(vue -> {
            assertThat(vue.intervenant()).isEqualTo(intervenant);
            assertThat(vue.active()).isTrue();
        });
    }

    @Alors("l'historique de Louise montre {string} terminé")
    public void termine(String intervenant) {
        assertThat(gerer.deLUsager(pilote, louise.valeur().toString()).attributions()).anySatisfy(vue -> {
            assertThat(vue.intervenant()).isEqualTo(intervenant);
            assertThat(vue.active()).isFalse();
            assertThat(vue.motifDeFin()).isEqualTo("Réorientation");
        });
    }

    @Alors("la charge de cas de {string} est de {int} usager pour une cible de {int}")
    public void chargeDeCas(String intervenant, int usagers, int cible) {
        assertThat(cas.consulter(pilote, null, null).intervenants())
                .filteredOn(ligne -> ligne.intervenant().equals(intervenant)).singleElement().satisfies(ligne -> {
                    assertThat(ligne.usagers()).isEqualTo(usagers);
                    assertThat(ligne.cible()).isEqualTo(cible);
                });
    }

    @Alors("le geste sur la charge est refusé avec le message {string}")
    public void refuse(String message) {
        assertThat(refus).isNotNull().hasMessageContaining(message);
    }
}
