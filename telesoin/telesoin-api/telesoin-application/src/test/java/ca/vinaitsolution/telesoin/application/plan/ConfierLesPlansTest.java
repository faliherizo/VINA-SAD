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
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plan.EtatDeLElement;
import ca.vinaitsolution.telesoin.domain.plan.PlanDIntervention;
import ca.vinaitsolution.telesoin.domain.plan.Responsable;
import ca.vinaitsolution.telesoin.domain.plan.TypeDePlan;
import ca.vinaitsolution.telesoin.domain.usager.SourceUsager;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Les plans dans un transfert de charge (critère 5.12, ADR-0058) : lesquels l'intervenante qui part porte, ce qui
 * empêche d'en confier un, et la version qui les confie à celle qui reçoit.
 */
@DisplayName("Plans d'intervention dans un transfert de charge (critère 5.12)")
class ConfierLesPlansTest {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final Instant MAINTENANT = Instant.parse("2027-03-01T15:00:00Z");
    private static final LocalDate AUJOURDHUI = LocalDate.of(2027, 3, 1);
    private static final Clock HORLOGE = Clock.fixed(MAINTENANT, ZoneOffset.UTC);
    private static final String CONFIER = "dossier-sante.plans.confier";
    private static final ContexteAutorisation INFIRMIERE = new ContexteAutorisation("inf.tremblay", ICI, Set.of(),
            Set.of(Role.ROLE_TS_INTERVENANT));
    private static final ContexteAutorisation COORDONNATRICE = new ContexteAutorisation("coord.roy", ICI, Set.of(),
            Set.of(Role.ROLE_TS_PILOTAGE));

    private final PlansDInterventionEnMemoire plans = new PlansDInterventionEnMemoire();
    private final DepotsEnMemoire.Usagers usagers = new DepotsEnMemoire.Usagers();
    private final DepotsEnMemoire.Comptes comptes = new DepotsEnMemoire.Comptes();
    private final ReferentielsDEssai referentiels = new ReferentielsDEssai();
    private RedigerLesPlansDIntervention rediger;
    private ConfierLesPlans confier;
    private IdentifiantUsager gagnon;
    private IdentifiantUsager cote;

    @BeforeEach
    void preparer() {
        AtomicLong compteur = new AtomicLong();
        AccesAuxPlans.Dependances dependances = new AccesAuxPlans.Dependances(plans, usagers,
                new ProblemesPourLesPlans(new DepotsEnMemoire.Problemes()), referentiels.consultation());
        DepotsEnMemoire.Organisation organisation = new DepotsEnMemoire.Organisation();
        RedigerLesPlansDIntervention.Annuaires annuaires = new RedigerLesPlansDIntervention.Annuaires(organisation,
                comptes);
        rediger = new RedigerLesPlansDIntervention(dependances,
                PorteesDEssai.duDossier(new DepotsEnMemoire.Consentements(), HORLOGE), annuaires,
                new RedigerLesPlansDIntervention.Sources(HORLOGE, () -> new UUID(0xC, compteur.incrementAndGet())));
        confier = new ConfierLesPlans(dependances, PorteesDEssai.duDossier(new DepotsEnMemoire.Consentements(),
                HORLOGE), annuaires, HORLOGE);
        comptes.avec(compte("inf.tremblay", "Julie Tremblay")).avec(compte("inf.gagnon", "Marie Gagnon"))
                .avec(compte("ergo.cote", "Marc Côté"));
        gagnon = inscrire("Gagnon");
        cote = inscrire("Côté");
    }

    private IdentifiantUsager inscrire(String nom) {
        Usager inscrit = Usager.inscrire(ICI, new Usager.Identite(new NumeroAssuranceMaladie("TREL48531216"), nom,
                "Paul", LocalDate.of(1940, 1, 1), null, null), SourceUsager.SAISIE_MANUELLE, MAINTENANT, "essai");
        usagers.enregistrer(inscrit);
        return inscrit.identifiant();
    }

    private static CompteUtilisateur compte(String identifiant, String nom) {
        return CompteUtilisateur.ouvrir(new CompteUtilisateur.Ouverture(identifiant, null, ICI, nom,
                Set.of(Role.ROLE_TS_INTERVENANT), "empreinte", false), MAINTENANT);
    }

    private UUID ouvrir(IdentifiantUsager usager, String titre, String responsable) {
        SaisieDElement element = new SaisieDElement(null, new SaisieDIntention("Plaie au talon", null,
                "Cicatrisation", "Pansement aux deux jours"),
                List.of(new SaisieDeResponsable(Responsable.Nature.INTERVENANT, responsable, null)),
                new SaisieDeSuivi(AUJOURDHUI.plusMonths(1), null, null, EtatDeLElement.ACTIF, null));
        return rediger.ouvrir(INFIRMIERE, usager, new RedigerLesPlansDIntervention.Ouverture(
                referentiels.valeur(ICI, TypeDePlan.REFERENTIEL, "PTI"), titre, null,
                new Contenu(AUJOURDHUI, null, List.of(element))));
    }

    private static ConfierLesPlans.Passation passation(String entrant) {
        return new ConfierLesPlans.Passation("inf.tremblay", entrant, AUJOURDHUI.plusDays(3), "Départ à la retraite");
    }

    @Test
    @DisplayName("un transfert en bloc relit les seuls plans que porte l'intervenante qui part; un suivi, ceux de l'usager")
    void plansConfies() {
        UUID ptiGagnon = ouvrir(gagnon, "PTI de M. Gagnon", "inf.tremblay");
        ouvrir(cote, "PTI de M. Côté", "ergo.cote");

        assertThat(confier.plansConfiesA(COORDONNATRICE, "inf.tremblay", Optional.empty()))
                .containsExactly(new ConfierLesPlans.PlanConfie(ptiGagnon, gagnon, "PTI de M. Gagnon",
                        Optional.empty()));
        assertThat(confier.plansConfiesA(COORDONNATRICE, "inf.tremblay", Optional.of(cote))).isEmpty();
        assertThat(confier.plansConfiesA(COORDONNATRICE, "inf.tremblay", Optional.of(gagnon))).hasSize(1);
    }

    @Test
    @DisplayName("le plan reçoit une version qui nomme l'intervenante qui reçoit, au nom de la coordonnatrice qui transfère")
    void confie() {
        UUID pti = ouvrir(gagnon, "PTI de M. Gagnon", "inf.tremblay");

        assertThat(confier.confier(COORDONNATRICE, gagnon, pti, passation("inf.gagnon"))).isEqualTo(2);

        PlanDIntervention plan = plans.parIdentifiant(ICI, pti).orElseThrow();
        assertThat(plan.derniere().auteur()).isEqualTo("coord.roy");
        assertThat(plan.derniere().enVigueurLe()).isEqualTo(AUJOURDHUI.plusDays(3));
        assertThat(plan.derniere().motif()).contains("Transfert de charge à Marie Gagnon : Départ à la retraite");
        assertThat(plan.derniere().elements().getFirst().responsables())
                .containsExactly(Responsable.intervenant("inf.gagnon", "Marie Gagnon"));
        assertThat(confier.plansConfiesA(COORDONNATRICE, "inf.tremblay", Optional.empty())).isEmpty();
        assertThat(confier.plansConfiesA(COORDONNATRICE, "inf.gagnon", Optional.empty())).hasSize(1);
    }

    @Test
    @DisplayName("l'intervenante qui reçoit doit avoir un compte actif de l'établissement")
    void entranteInconnue() {
        UUID pti = ouvrir(gagnon, "PTI de M. Gagnon", "inf.tremblay");
        assertThatThrownBy(() -> confier.confier(COORDONNATRICE, gagnon, pti, passation("inconnue")))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("compte actif");
        assertThat(plans.nombreDeVersions(pti)).isEqualTo(1);
    }

    @Test
    @DisplayName("un plan hors de la portée de la personne est nommé avec son empêchement, sans être confié")
    void horsPortee() {
        ouvrir(gagnon, "PTI de M. Gagnon", "inf.tremblay");
        ContexteAutorisation limitee = COORDONNATRICE.avecPermissions(Set.of(CONFIER)).avecPortee(Set.of(CONFIER));

        List<ConfierLesPlans.PlanConfie> confies = confier.plansConfiesA(limitee, "inf.tremblay", Optional.empty());

        assertThat(confies).singleElement().satisfies(plan -> assertThat(plan.empechement()).hasValueSatisfying(
                raison -> assertThat(raison).contains("hors de votre portée")));
    }

    @Test
    @DisplayName("refus par défaut : rédiger un plan ne suffit pas à le confier, ni à lire ceux d'une autre")
    void refusParDefaut() {
        UUID pti = ouvrir(gagnon, "PTI de M. Gagnon", "inf.tremblay");
        assertThat(confier.estPermis(COORDONNATRICE)).isTrue();
        assertThat(confier.estPermis(INFIRMIERE)).isFalse();
        assertThatThrownBy(() -> confier.plansConfiesA(INFIRMIERE, "inf.tremblay", Optional.empty()))
                .isInstanceOf(AccesRefuse.class);
        assertThatThrownBy(() -> confier.confier(INFIRMIERE, gagnon, pti, passation("inf.gagnon")))
                .isInstanceOf(AccesRefuse.class);
    }
}
