package ca.vinaitsolution.telesoin.application.plan;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.PlansDInterventionEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.PorteesDEssai;
import ca.vinaitsolution.telesoin.application.doubles.ReferentielsDEssai;
import ca.vinaitsolution.telesoin.application.plan.SaisieDesPlans.Contenu;
import ca.vinaitsolution.telesoin.application.plan.SaisieDesPlans.SaisieDElement;
import ca.vinaitsolution.telesoin.application.plan.SaisieDesPlans.SaisieDIntention;
import ca.vinaitsolution.telesoin.application.plan.SaisieDesPlans.SaisieDeResponsable;
import ca.vinaitsolution.telesoin.application.plan.SaisieDesPlans.SaisieDeSuivi;
import ca.vinaitsolution.telesoin.application.sante.ProblemesPourLesPlans;
import ca.vinaitsolution.telesoin.domain.identite.CompteUtilisateur;
import ca.vinaitsolution.telesoin.domain.libelle.LangueDeLibelle;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plan.DemandesDOrigine;
import ca.vinaitsolution.telesoin.domain.plan.EtatDeLElement;
import ca.vinaitsolution.telesoin.domain.plan.Responsable;
import ca.vinaitsolution.telesoin.domain.plan.SituationDeLaVersion;
import ca.vinaitsolution.telesoin.domain.plan.TypeDePlan;
import ca.vinaitsolution.telesoin.domain.usager.SourceUsager;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Remettre un plan à l'usager (addenda 1, Q19; ADR-0179), contre des doubles en mémoire : la version remise, sa
 * situation, la langue du document, ce qui est remis à la rédaction, et qui peut remettre.
 */
@DisplayName("Plan remis à l'usager — cas d'utilisation (Q19, ADR-0179)")
class RemettreLePlanALUsagerTest {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final IdentifiantEtablissement AILLEURS = IdentifiantEtablissement.abitibiTemiscamingue();
    private static final Instant MAINTENANT = Instant.parse("2027-03-16T15:00:00Z");
    private static final LocalDate AUJOURDHUI = LocalDate.of(2027, 3, 16);
    private static final ZoneId QUEBEC = ZoneId.of("America/Toronto");
    private static final Clock HORLOGE = Clock.fixed(MAINTENANT, QUEBEC);
    private static final ContexteAutorisation INFIRMIERE = new ContexteAutorisation("inf.tremblay", ICI, Set.of(),
            Set.of(Role.ROLE_TS_INTERVENANT));
    private static final ContexteAutorisation PILOTE = new ContexteAutorisation("pil.roy", ICI, Set.of(),
            Set.of(Role.ROLE_TS_PILOTAGE));

    /** Une rédaction d'essai : elle garde ce qu'on lui remet et rend un contenu reconnaissable. */
    private static final class RedactionDEssai implements RedactionDuPlanRemis {

        private PlanARemettre recu;

        @Override
        public Set<LangueDeLibelle> langues() {
            return Set.of(LangueDeLibelle.FRANCAIS, new LangueDeLibelle("en"));
        }

        @Override
        public Document rediger(PlanARemettre plan) {
            recu = plan;
            return new Document(new byte[] {'%', 'P', 'D', 'F'}, "application/pdf");
        }
    }

    private final PlansDInterventionEnMemoire plans = new PlansDInterventionEnMemoire();
    private final DepotsEnMemoire.Usagers usagers = new DepotsEnMemoire.Usagers();
    private final ReferentielsDEssai referentiels = new ReferentielsDEssai();
    private final RedactionDEssai redaction = new RedactionDEssai();
    private RemettreLePlanALUsager remettre;
    private RedigerLesPlansDIntervention rediger;
    private IdentifiantUsager usager;
    private UUID plan;

    @BeforeEach
    void preparer() {
        AtomicLong compteur = new AtomicLong();
        AccesAuxPlans.Dependances dependances = new AccesAuxPlans.Dependances(plans, usagers,
                new ProblemesPourLesPlans(new DepotsEnMemoire.Problemes()), referentiels.consultation());
        remettre = new RemettreLePlanALUsager(dependances,
                PorteesDEssai.duDossier(new DepotsEnMemoire.Consentements(), HORLOGE), etablissement -> HORLOGE,
                redaction);
        rediger = new RedigerLesPlansDIntervention(dependances,
                PorteesDEssai.duDossier(new DepotsEnMemoire.Consentements(), HORLOGE),
                new RedigerLesPlansDIntervention.Annuaires(new DepotsEnMemoire.Organisation(),
                        new DepotsEnMemoire.Comptes().avec(CompteUtilisateur.ouvrir(new CompteUtilisateur.Ouverture(
                                "inf.tremblay", null, ICI, "Julie Tremblay", Set.of(Role.ROLE_TS_INTERVENANT),
                                "empreinte", false), MAINTENANT)), DemandesDOrigine.AUCUNE),
                new RedigerLesPlansDIntervention.Sources(HORLOGE, () -> new UUID(0x563, compteur.incrementAndGet())));
        usager = inscrire(ICI, "Gagnon", "Paul");
        plan = rediger.ouvrir(INFIRMIERE, usager, new RedigerLesPlansDIntervention.Ouverture(
                referentiels.valeur(ICI, TypeDePlan.REFERENTIEL, "PTI"), "PTI de M. Gagnon", null,
                new Contenu(AUJOURDHUI.minusDays(15), null, List.of(element(null, "Cicatrisation")))));
        UUID cle = plans.parIdentifiant(ICI, plan).orElseThrow().derniere().elements().getFirst().cle();
        rediger.reviser(INFIRMIERE, usager, plan, new RedigerLesPlansDIntervention.Revision(1,
                new Contenu(AUJOURDHUI.minusDays(5), "Bilan", List.of(element(cle, "Cicatrisation complète")))));
        rediger.reviser(INFIRMIERE, usager, plan, new RedigerLesPlansDIntervention.Revision(2,
                new Contenu(AUJOURDHUI.plusDays(15), "Bilan du mois", List.of(element(cle, "Prévenir la récidive")))));
    }

    private IdentifiantUsager inscrire(IdentifiantEtablissement etablissement, String nom, String prenom) {
        Usager inscrit = Usager.inscrire(etablissement, new Usager.Identite(new NumeroAssuranceMaladie("TREL48531216"),
                nom, prenom, LocalDate.of(1940, 1, 1), null, null), SourceUsager.SAISIE_MANUELLE, MAINTENANT, "essai");
        usagers.enregistrer(inscrit);
        return inscrit.identifiant();
    }

    private static SaisieDElement element(UUID cle, String objectif) {
        return new SaisieDElement(cle, new SaisieDIntention("Plaie au talon", null, objectif,
                "Pansement aux deux jours"), List.of(new SaisieDeResponsable(Responsable.Nature.INTERVENANT,
                "inf.tremblay", null)), new SaisieDeSuivi(AUJOURDHUI.plusMonths(1), "Plaie refermée", null,
                EtatDeLElement.ACTIF, null));
    }

    @Test
    @DisplayName("par défaut, la version en vigueur, en français : le destinataire, le plan et la remise sont remis")
    void versionEnVigueur() {
        RemettreLePlanALUsager.PlanRemis remis = remettre.remettre(INFIRMIERE, usager, plan,
                new RemettreLePlanALUsager.Demande(null, null));

        assertThat(remis.nomDuFichier()).isEqualTo("plan-d-intervention-v2.pdf").doesNotContain("Gagnon");
        assertThat(remis.document().typeDeContenu()).isEqualTo("application/pdf");
        assertThat(redaction.recu.version().resume().numero()).isEqualTo(2);
        assertThat(redaction.recu.situation()).isEqualTo(SituationDeLaVersion.EN_VIGUEUR);
        assertThat(redaction.recu.version().elements()).singleElement()
                .satisfies(element -> assertThat(element.intention().objectif()).isEqualTo("Cicatrisation complète"));
        assertThat(redaction.recu.destinataire()).isEqualTo(new PlanARemettre.Destinataire("Gagnon", "Paul",
                LocalDate.of(1940, 1, 1)));
        assertThat(redaction.recu.designation()).isEqualTo(new PlanARemettre.Designation(ICI.code(),
                "Plan thérapeutique infirmier (PTI)", "PTI de M. Gagnon"));
        assertThat(redaction.recu.remise().langue()).isEqualTo(LangueDeLibelle.FRANCAIS);
        assertThat(redaction.recu.remise().le().toInstant()).isEqualTo(MAINTENANT);
        assertThat(redaction.recu.remise().le().getZone()).isEqualTo(QUEBEC);
        assertThat(redaction.recu.remise().par()).isEqualTo("inf.tremblay");
    }

    @Test
    @DisplayName("une version désignée se remet, sa situation dite; le pilotage, qui lit le plan, peut la remettre")
    void versionDesignee() {
        remettre.remettre(PILOTE, usager, plan, new RemettreLePlanALUsager.Demande(1, "fr-CA"));
        assertThat(redaction.recu.version().resume().numero()).isEqualTo(1);
        assertThat(redaction.recu.situation()).isEqualTo(SituationDeLaVersion.REMPLACEE);

        remettre.remettre(PILOTE, usager, plan, new RemettreLePlanALUsager.Demande(3, null));
        assertThat(redaction.recu.situation()).isEqualTo(SituationDeLaVersion.A_VENIR);
    }

    @Test
    @DisplayName("en anglais, le type du plan est dit en anglais; une langue où le document n'est pas rédigé est refusée")
    void langue() {
        remettre.remettre(INFIRMIERE, usager, plan, new RemettreLePlanALUsager.Demande(null, "en"));
        assertThat(redaction.recu.remise().langue()).isEqualTo(new LangueDeLibelle("en"));
        assertThat(redaction.recu.designation().type()).isEqualTo(referentiels.consultation()
                .referentiel(ICI, TypeDePlan.REFERENTIEL).parCode("PTI").orElseThrow().libelles().dans("en"));

        assertThatThrownBy(() -> remettre.remettre(INFIRMIERE, usager, plan,
                new RemettreLePlanALUsager.Demande(null, "de")))
                .isInstanceOf(RegleMetierViolee.class)
                .hasMessage("Le plan ne se remet pas en « de » : choisissez l'une des langues offertes.");
    }

    @Test
    @DisplayName("refus par défaut : sans permission, une version absente, le plan d'un autre usager ou établissement")
    void refus() {
        ContexteAutorisation parc = new ContexteAutorisation("parc", ICI, Set.of(), Set.of(Role.ROLE_TS_PARC));
        RemettreLePlanALUsager.Demande parDefaut = new RemettreLePlanALUsager.Demande(null, null);
        assertThatThrownBy(() -> remettre.remettre(parc, usager, plan, parDefaut)).isInstanceOf(AccesRefuse.class);
        assertThatThrownBy(() -> remettre.remettre(INFIRMIERE, usager, plan,
                new RemettreLePlanALUsager.Demande(9, null))).isInstanceOf(RessourceIntrouvable.class);
        IdentifiantUsager autre = inscrire(ICI, "Morin", "Rita");
        assertThatThrownBy(() -> remettre.remettre(INFIRMIERE, autre, plan, parDefaut))
                .isInstanceOf(RessourceIntrouvable.class);
        ContexteAutorisation ailleurs = new ContexteAutorisation("inf.abitibi", AILLEURS, Set.of(),
                Set.of(Role.ROLE_TS_INTERVENANT));
        assertThatThrownBy(() -> remettre.remettre(ailleurs, usager, plan, parDefaut))
                .isInstanceOf(RessourceIntrouvable.class);
        assertThat(redaction.recu).isNull();
    }
}
