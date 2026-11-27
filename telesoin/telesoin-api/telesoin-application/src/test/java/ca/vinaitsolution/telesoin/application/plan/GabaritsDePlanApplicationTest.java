package ca.vinaitsolution.telesoin.application.plan;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.GabaritsDePlanEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.PlansDInterventionEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.PorteesDEssai;
import ca.vinaitsolution.telesoin.application.doubles.ReferentielsDEssai;
import ca.vinaitsolution.telesoin.application.plan.SaisieDesPlans.Contenu;
import ca.vinaitsolution.telesoin.application.plan.SaisieDesPlans.SaisieDElement;
import ca.vinaitsolution.telesoin.application.plan.SaisieDesPlans.SaisieDIntention;
import ca.vinaitsolution.telesoin.application.plan.SaisieDesPlans.SaisieDInscription;
import ca.vinaitsolution.telesoin.application.plan.SaisieDesPlans.SaisieDeResponsable;
import ca.vinaitsolution.telesoin.application.plan.SaisieDesPlans.SaisieDeSuivi;
import ca.vinaitsolution.telesoin.application.plan.VuesDesGabarits.VueActivation;
import ca.vinaitsolution.telesoin.application.plan.VuesDesGabarits.VueApercuDuGabarit;
import ca.vinaitsolution.telesoin.application.plan.VuesDesGabarits.VueGabarit;
import ca.vinaitsolution.telesoin.application.plan.VuesDesGabarits.VueInscription;
import ca.vinaitsolution.telesoin.application.plan.VuesDesPlans.VuePlan;
import ca.vinaitsolution.telesoin.application.sante.ProblemesPourLesPlans;
import ca.vinaitsolution.telesoin.domain.identite.CompteUtilisateur;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plan.ChampDuGabarit;
import ca.vinaitsolution.telesoin.domain.plan.EtatDeLElement;
import ca.vinaitsolution.telesoin.domain.plan.GabaritDePlan;
import ca.vinaitsolution.telesoin.domain.plan.LectureDesGabaritsDePlan;
import ca.vinaitsolution.telesoin.domain.plan.NatureDeChamp;
import ca.vinaitsolution.telesoin.domain.plan.NatureDeSection;
import ca.vinaitsolution.telesoin.domain.plan.ReferenceDeGabarit;
import ca.vinaitsolution.telesoin.domain.plan.Responsable;
import ca.vinaitsolution.telesoin.domain.plan.SectionDuGabarit;
import ca.vinaitsolution.telesoin.domain.plan.TypeDePlan;
import ca.vinaitsolution.telesoin.domain.referentiel.Libelles;
import ca.vinaitsolution.telesoin.domain.usager.SourceUsager;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Gabarits de plan administrables par type (critère 4.2, point ambigu 4.2, ADR-0142), cas d'utilisation contre des
 * doubles en mémoire : import après aperçu, activation par type, et plans qui s'ouvrent, se révisent, se lisent et se
 * confient selon leur gabarit.
 */
@DisplayName("Gabarits de plan — cas d'utilisation (critère 4.2, ADR-0142)")
class GabaritsDePlanApplicationTest {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final Instant MAINTENANT = Instant.parse("2027-03-01T15:00:00Z");
    private static final LocalDate AUJOURDHUI = LocalDate.of(2027, 3, 1);
    private static final Clock HORLOGE = Clock.fixed(MAINTENANT, ZoneOffset.UTC);
    private static final ContexteAutorisation INFIRMIERE = new ContexteAutorisation("inf.tremblay", ICI, Set.of(),
            Set.of(Role.ROLE_TS_INTERVENANT));
    private static final ContexteAutorisation PILOTE = new ContexteAutorisation("pil.roy", ICI, Set.of(),
            Set.of(Role.ROLE_TS_PILOTAGE));

    private final GabaritsDePlanEnMemoire gabarits = new GabaritsDePlanEnMemoire();
    private final PlansDInterventionEnMemoire plans = new PlansDInterventionEnMemoire();
    private final DepotsEnMemoire.Usagers usagers = new DepotsEnMemoire.Usagers();
    private final DepotsEnMemoire.Comptes comptes = new DepotsEnMemoire.Comptes();
    private final ReferentielsDEssai referentiels = new ReferentielsDEssai();
    private AdministrerLesGabaritsDePlan administrer;
    private RedigerLesPlansDIntervention rediger;
    private ConsulterLesPlansDIntervention consulter;
    private ConfierLesPlans confier;
    private IdentifiantUsager usager;

    @BeforeEach
    void preparer() {
        AtomicLong compteur = new AtomicLong();
        AccesAuxPlans.Dependances dependances = new AccesAuxPlans.Dependances(plans, usagers,
                new ProblemesPourLesPlans(new DepotsEnMemoire.Problemes()), referentiels.consultation());
        var portee = PorteesDEssai.duDossier(new DepotsEnMemoire.Consentements(), HORLOGE);
        RedigerLesPlansDIntervention.Annuaires annuaires = new RedigerLesPlansDIntervention.Annuaires(
                new DepotsEnMemoire.Organisation(), comptes);
        RedigerLesPlansDIntervention.Encadrement encadrement = new RedigerLesPlansDIntervention.Encadrement(portee,
                TypesDePlanProposes.SANS_REGLE, gabarits);
        administrer = new AdministrerLesGabaritsDePlan(gabarits, referentiels.consultation(),
                () -> new UUID(0xA, compteur.incrementAndGet()), HORLOGE);
        rediger = new RedigerLesPlansDIntervention(dependances, annuaires,
                new RedigerLesPlansDIntervention.Sources(HORLOGE, () -> new UUID(0xB, compteur.incrementAndGet())),
                encadrement);
        consulter = new ConsulterLesPlansDIntervention(dependances, portee, etablissement -> HORLOGE,
                new ConsulterLesPlansDIntervention.Sources(ca.vinaitsolution.telesoin.domain.plan.DemandesDOrigine.AUCUNE,
                        gabarits));
        confier = new ConfierLesPlans(dependances, encadrement, annuaires, HORLOGE);
        Usager inscrit = Usager.inscrire(ICI, new Usager.Identite(new NumeroAssuranceMaladie("TREL48531216"), "Gagnon",
                "Paul", LocalDate.of(1940, 1, 1), null, null), SourceUsager.SAISIE_MANUELLE, MAINTENANT, "essai");
        usagers.enregistrer(inscrit);
        usager = inscrit.identifiant();
        comptes.avec(CompteUtilisateur.ouvrir(new CompteUtilisateur.Ouverture("inf.roy", null, ICI, "Marie Roy",
                Set.of(Role.ROLE_TS_INTERVENANT), "empreinte", false), MAINTENANT))
                .avec(CompteUtilisateur.ouvrir(new CompteUtilisateur.Ouverture("inf.tremblay", null, ICI,
                        "Julie Tremblay", Set.of(Role.ROLE_TS_INTERVENANT), "empreinte", false), MAINTENANT));
    }

    private UUID type(String code) {
        return referentiels.valeur(ICI, TypeDePlan.REFERENTIEL, code);
    }

    private static GabaritDePlan.Definition pti() {
        return new GabaritDePlan.Definition(new GabaritDePlan.Presentation(new Libelles("PTI selon l'OIIQ", "TNP"),
                Optional.of("OIIQ, norme de documentation (structure publique)"), true), List.of(
                new SectionDuGabarit("constats", new Libelles("Constats d'évaluation", "Assessment findings"),
                        NatureDeSection.REGISTRE, true, List.of(new ChampDuGabarit("probleme",
                        Libelles.francais("Problème ou besoin prioritaire"), NatureDeChamp.TEXTE, true)),
                        Optional.of(Libelles.francais("Résolu / satisfait"))),
                new SectionDuGabarit("directives", Libelles.francais("Directives infirmières"),
                        NatureDeSection.REGISTRE, false, List.of(new ChampDuGabarit("directive",
                        Libelles.francais("Directive"), NatureDeChamp.TEXTE, true)), Optional.empty())));
    }

    private static GabaritDePlan.Definition pii() {
        return new GabaritDePlan.Definition(new GabaritDePlan.Presentation(Libelles.francais("PII"), Optional.empty(),
                true), List.of(new SectionDuGabarit("besoins", Libelles.francais("Besoins"), NatureDeSection.ELEMENTS,
                true, List.of(new ChampDuGabarit("responsables", Libelles.francais("Responsables"),
                NatureDeChamp.TEXTE, true)), Optional.empty())));
    }

    private static SaisieDInscription constat(UUID cle, String probleme) {
        return new SaisieDInscription(cle, "constats", AUJOURDHUI, "JT", Map.of("probleme", probleme), null, null);
    }

    private UUID ouvrirUnPti() {
        administrer.importer(PILOTE, "pti", pti());
        administrer.activer(PILOTE, type("PTI"), Optional.of(new ReferenceDeGabarit("pti", 1)));
        return rediger.ouvrir(INFIRMIERE, usager, new RedigerLesPlansDIntervention.Ouverture(type("PTI"),
                "PTI de M. Gagnon", null, new Contenu(AUJOURDHUI, null, null, List.of(constat(null, "Plaie au talon"),
                        constat(null, "Risque de chute")))));
    }

    @Nested
    @DisplayName("Administration")
    class Administration {

        @Test
        @DisplayName("l'aperçu vérifie sans rien écrire et dit la version qu'il remplacerait")
        void apercu() {
            VueApercuDuGabarit apercu = administrer.apercu(PILOTE, "pti", pti());
            assertThat(apercu.remplace()).isNull();
            assertThat(apercu.gabarit().version()).isEqualTo(1);
            assertThat(apercu.gabarit().aConfirmer()).isTrue();
            assertThat(apercu.gabarit().sections()).extracting(VuesDesGabarits.VueSection::libelle)
                    .containsExactly("Constats d'évaluation", "Directives infirmières");
            assertThat(apercu.gabarit().sections().getFirst().libelleAnglais()).isEqualTo("Assessment findings");
            assertThat(apercu.gabarit().sections().getFirst().cloture()).isEqualTo("Résolu / satisfait");
            assertThat(apercu.gabarit().sections().get(1).cloture()).isNull();
            assertThat(gabarits.versions(ICI)).isEmpty();

            administrer.importer(PILOTE, "pti", pti());
            assertThat(administrer.apercu(PILOTE, "pti", pti()).remplace()).isEqualTo(1);
            assertThatThrownBy(() -> administrer.apercu(PILOTE, "pti", new GabaritDePlan.Definition(
                    pti().presentation(), List.of()))).isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("CE-11 — importer ajoute une version, signée; rien ne s'applique avant l'activation")
        void importer() {
            VueGabarit premiere = administrer.importer(PILOTE, "pti", pti());
            VueGabarit seconde = administrer.importer(PILOTE, "pti", pti());
            assertThat(premiere.version()).isEqualTo(1);
            assertThat(seconde.version()).isEqualTo(2);
            assertThat(seconde.definiPar()).isEqualTo("pil.roy");
            assertThat(seconde.definiA()).isEqualTo(MAINTENANT);
            assertThat(seconde.source()).startsWith("OIIQ");
            assertThat(administrer.gabarits(PILOTE).versions()).extracting(VueGabarit::version).containsExactly(1, 2);
            assertThat(administrer.gabarits(PILOTE).activations()).isEmpty();
            assertThat(rediger.gabaritApplicable(INFIRMIERE, type("PTI")).gabarit()).isNull();
        }

        @Test
        @DisplayName("activer fait suivre une version à un type actif; une activation vide rend le type libre")
        void activer() {
            administrer.importer(PILOTE, "pti", pti());
            VueActivation activation = administrer.activer(PILOTE, type("PTI"),
                    Optional.of(new ReferenceDeGabarit("pti", 1)));
            assertThat(activation.libelleDuType()).isEqualTo("Plan thérapeutique infirmier (PTI)");
            assertThat(activation.gabarit()).isEqualTo("pti");
            assertThat(activation.version()).isEqualTo(1);
            assertThat(activation.activePar()).isEqualTo("pil.roy");
            assertThat(rediger.gabaritApplicable(INFIRMIERE, type("PTI")).gabarit().code()).isEqualTo("pti");
            assertThat(administrer.gabarits(PILOTE).activations()).singleElement()
                    .extracting(VueActivation::type).isEqualTo(type("PTI").toString());

            VueActivation retiree = administrer.activer(PILOTE, type("PTI"), Optional.empty());
            assertThat(retiree.gabarit()).isNull();
            assertThat(retiree.version()).isNull();
            assertThat(rediger.gabaritApplicable(INFIRMIERE, type("PTI")).gabarit()).isNull();
        }

        @Test
        @DisplayName("une version inconnue, un type désactivé ou une personne sans la permission sont refusés")
        void refus() {
            assertThatThrownBy(() -> administrer.activer(PILOTE, type("PTI"),
                    Optional.of(new ReferenceDeGabarit("pti", 1)))).isInstanceOf(RessourceIntrouvable.class)
                    .hasMessageContaining("importez-le avant de l'activer");
            referentiels.desactiver(ICI, TypeDePlan.REFERENTIEL, type("PI"));
            assertThatThrownBy(() -> administrer.activer(PILOTE, type("PI"), Optional.empty()))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> administrer.gabarits(INFIRMIERE)).isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> administrer.importer(INFIRMIERE, "pti", pti())).isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> rediger.gabaritApplicable(PILOTE, type("PTI"))).isInstanceOf(AccesRefuse.class);
        }
    }

    @Nested
    @DisplayName("Plans selon leur gabarit")
    class Plans {

        @Test
        @DisplayName("CE-01 — à l'ouverture, le plan suit le gabarit du type et chaque inscription est numérotée")
        void ouverture() {
            UUID plan = ouvrirUnPti();
            VuePlan lu = consulter.plan(INFIRMIERE, usager, plan);
            assertThat(lu.gabarit().code()).isEqualTo("pti");
            assertThat(lu.courante().elements()).isEmpty();
            assertThat(lu.courante().inscriptions()).extracting(VueInscription::numero, VueInscription::initiales)
                    .containsExactly(org.assertj.core.groups.Tuple.tuple(1, "JT"),
                            org.assertj.core.groups.Tuple.tuple(2, "JT"));
            assertThat(lu.courante().inscriptions().getFirst().valeurs()).containsEntry("probleme", "Plaie au talon");
            assertThat(lu.courante().inscriptions().getFirst().closeLe()).isNull();
        }

        @Test
        @DisplayName("CE-06 — une révision clôt une inscription et en ajoute une au numéro suivant")
        void revision() {
            UUID plan = ouvrirUnPti();
            List<VueInscription> avant = consulter.plan(INFIRMIERE, usager, plan).courante().inscriptions();
            UUID premier = UUID.fromString(avant.getFirst().cle());
            UUID second = UUID.fromString(avant.get(1).cle());
            int numero = rediger.reviser(INFIRMIERE, usager, plan, new RedigerLesPlansDIntervention.Revision(1,
                    new Contenu(AUJOURDHUI, "Réévaluation", List.of(), List.of(
                            new SaisieDInscription(premier, "ignorée", AUJOURDHUI, "JT", Map.of("probleme",
                                    "Plaie au talon"), AUJOURDHUI, "JT"),
                            constat(second, "Risque de chute"), constat(null, "Douleur"),
                            new SaisieDInscription(null, "directives", AUJOURDHUI, "JT",
                                    Map.of("directive", "Pesée"), null, null)))));
            assertThat(numero).isEqualTo(2);
            VuesDesPlans.VueVersion v2 = consulter.version(INFIRMIERE, usager, plan, 2);
            assertThat(v2.inscriptions()).extracting(VueInscription::section, VueInscription::numero)
                    .containsExactly(org.assertj.core.groups.Tuple.tuple("constats", 1),
                            org.assertj.core.groups.Tuple.tuple("constats", 2),
                            org.assertj.core.groups.Tuple.tuple("constats", 3),
                            org.assertj.core.groups.Tuple.tuple("directives", 1));
            assertThat(v2.inscriptions().getFirst().closePar()).isEqualTo("JT");
            assertThat(consulter.comparer(INFIRMIERE, usager, plan, 1, 2).inscriptions())
                    .extracting(VuesDesGabarits.VueChangementDInscription::natureEnClair)
                    .containsExactly("Close", "Inscrite", "Inscrite");
        }

        @Test
        @DisplayName("une inscription citée sans figurer à la version précédente, ou vide, est refusée")
        void inscriptionsRefusees() {
            UUID plan = ouvrirUnPti();
            assertThatThrownBy(() -> rediger.reviser(INFIRMIERE, usager, plan, new RedigerLesPlansDIntervention
                    .Revision(1, new Contenu(AUJOURDHUI, "x", List.of(), List.of(constat(UUID.randomUUID(), "x"))))))
                    .hasMessageContaining("ne figure pas dans la version précédente");
            java.util.ArrayList<SaisieDInscription> avecUnTrou = new java.util.ArrayList<>();
            avecUnTrou.add(null);
            assertThatThrownBy(() -> rediger.reviser(INFIRMIERE, usager, plan, new RedigerLesPlansDIntervention
                    .Revision(1, new Contenu(AUJOURDHUI, "x", List.of(), avecUnTrou))))
                    .hasMessage("Chaque inscription dit sa rubrique, sa date et ses initiales.");
            assertThatThrownBy(() -> rediger.reviser(INFIRMIERE, usager, plan, new RedigerLesPlansDIntervention
                    .Revision(1, new Contenu(AUJOURDHUI, "x", null, null))))
                    .hasMessageContaining("au moins une problématique");
        }

        @Test
        @DisplayName("un plan garde son gabarit quand le type en suit un autre; un plan libre se lit sans gabarit")
        void stabilite() {
            UUID plan = ouvrirUnPti();
            administrer.importer(PILOTE, "pii", pii());
            administrer.activer(PILOTE, type("PTI"), Optional.of(new ReferenceDeGabarit("pii", 1)));
            assertThat(consulter.plan(INFIRMIERE, usager, plan).gabarit().code()).isEqualTo("pti");
            List<VueInscription> avant = consulter.plan(INFIRMIERE, usager, plan).courante().inscriptions();
            assertThat(rediger.reviser(INFIRMIERE, usager, plan, new RedigerLesPlansDIntervention.Revision(1,
                    new Contenu(AUJOURDHUI.plusDays(1), "Report", List.of(), avant.stream().map(inscrite ->
                            constat(UUID.fromString(inscrite.cle()), inscrite.valeurs().get("probleme"))).toList()))))
                    .isEqualTo(2);

            UUID libre = rediger.ouvrir(INFIRMIERE, usager, new RedigerLesPlansDIntervention.Ouverture(type("PI"),
                    "PI", null, new Contenu(AUJOURDHUI, null, List.of(element(List.of())))));
            VuePlan lu = consulter.plan(INFIRMIERE, usager, libre);
            assertThat(lu.gabarit()).isNull();
            assertThat(lu.courante().inscriptions()).isEmpty();
        }

        @Test
        @DisplayName("CE-10 — l'élément d'un PII suit les obligations du gabarit")
        void obligations() {
            administrer.importer(PILOTE, "pii", pii());
            administrer.activer(PILOTE, type("PI"), Optional.of(new ReferenceDeGabarit("pii", 1)));
            assertThatThrownBy(() -> rediger.ouvrir(INFIRMIERE, usager, new RedigerLesPlansDIntervention.Ouverture(
                    type("PI"), "PI", null, new Contenu(AUJOURDHUI, null, List.of(element(List.of()))))))
                    .hasMessageContaining("Ce plan exige « Responsables »");
        }

        @Test
        @DisplayName("un plan normé se confie dans son gabarit, ses inscriptions reconduites")
        void transfert() {
            administrer.importer(PILOTE, "pii", pii());
            administrer.activer(PILOTE, type("PII"), Optional.of(new ReferenceDeGabarit("pii", 1)));
            UUID plan = rediger.ouvrir(INFIRMIERE, usager, new RedigerLesPlansDIntervention.Ouverture(type("PII"),
                    "PII", null, new Contenu(AUJOURDHUI, null, List.of(element(List.of(new SaisieDeResponsable(
                    Responsable.Nature.INTERVENANT, "inf.tremblay", null)))))));
            ContexteAutorisation coordonnatrice = new ContexteAutorisation("coord", ICI, Set.of(),
                    Set.of(Role.ROLE_TS_PILOTAGE));
            assertThat(confier.confier(coordonnatrice, usager, plan, new ConfierLesPlans.Passation("inf.tremblay",
                    "inf.roy", AUJOURDHUI, "Congé"))).isEqualTo(2);
            assertThat(consulter.version(INFIRMIERE, usager, plan, 2).elements().getFirst().responsables())
                    .extracting(VuesDesPlans.VueResponsable::reference).containsExactly("inf.roy");
        }

        @Test
        @DisplayName("le gabarit qu'un plan cite, introuvable, est refusé plutôt qu'ignoré")
        void gabaritIntrouvable() {
            UUID plan = ouvrirUnPti();
            ConsulterLesPlansDIntervention aveugle = new ConsulterLesPlansDIntervention(new AccesAuxPlans.Dependances(
                    plans, usagers, new ProblemesPourLesPlans(new DepotsEnMemoire.Problemes()),
                    referentiels.consultation()), PorteesDEssai.duDossier(new DepotsEnMemoire.Consentements(),
                    HORLOGE), etablissement -> HORLOGE, new ConsulterLesPlansDIntervention.Sources(
                    ca.vinaitsolution.telesoin.domain.plan.DemandesDOrigine.AUCUNE, LectureDesGabaritsDePlan.AUCUN));
            assertThatThrownBy(() -> aveugle.plan(INFIRMIERE, usager, plan)).isInstanceOf(RessourceIntrouvable.class)
                    .hasMessage("Le gabarit « pti », version 1, que ce plan suit est introuvable dans votre "
                            + "établissement.");
        }

        private SaisieDElement element(List<SaisieDeResponsable> responsables) {
            return new SaisieDElement(null, new SaisieDIntention("Isolement", null, "Sortir", "Accompagnement"),
                    responsables, new SaisieDeSuivi(AUJOURDHUI.plusMonths(1), null, null, EtatDeLElement.ACTIF, null));
        }
    }
}
