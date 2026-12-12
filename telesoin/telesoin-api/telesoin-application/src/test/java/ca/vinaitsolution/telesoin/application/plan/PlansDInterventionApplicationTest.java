package ca.vinaitsolution.telesoin.application.plan;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.PlansDInterventionEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.PorteesDEssai;
import ca.vinaitsolution.telesoin.application.doubles.ReferentielsDEssai;
import ca.vinaitsolution.telesoin.application.plan.SaisieDesPlans.Contenu;
import ca.vinaitsolution.telesoin.application.sante.ProblemesPourLesPlans;
import ca.vinaitsolution.telesoin.application.plan.SaisieDesPlans.SaisieDElement;
import ca.vinaitsolution.telesoin.application.plan.SaisieDesPlans.SaisieDIntention;
import ca.vinaitsolution.telesoin.application.plan.SaisieDesPlans.SaisieDeResponsable;
import ca.vinaitsolution.telesoin.application.plan.SaisieDesPlans.SaisieDeSuivi;
import ca.vinaitsolution.telesoin.application.plan.VuesDesPlans.VueComparaison;
import ca.vinaitsolution.telesoin.application.plan.VuesDesPlans.VuePlan;
import ca.vinaitsolution.telesoin.application.plan.VuesDesPlans.VueResponsablesPossibles;
import ca.vinaitsolution.telesoin.application.plan.VuesDesPlans.VueTypeDePlan;
import ca.vinaitsolution.telesoin.domain.identite.CompteUtilisateur;
import ca.vinaitsolution.telesoin.domain.organisation.Equipe;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plan.DemandesDOrigine;
import ca.vinaitsolution.telesoin.domain.plan.DemandesDOrigine.DemandeDOrigine;
import ca.vinaitsolution.telesoin.domain.plan.EtatDeLElement;
import ca.vinaitsolution.telesoin.domain.plan.PlanDIntervention;
import ca.vinaitsolution.telesoin.domain.plan.Responsable;
import ca.vinaitsolution.telesoin.domain.plan.TypeDePlan;
import ca.vinaitsolution.telesoin.domain.sante.ProblemeDeSante;
import ca.vinaitsolution.telesoin.domain.usager.SourceUsager;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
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
 * Plans d'intervention (critères 4.2 et 4.11 du Devis, ADR-0030), cas d'utilisation contre des doubles
 * en mémoire : qui peut lire et rédiger, ce que la saisie vérifie dans l'établissement, et ce que la
 * lecture dit de l'évolution du plan.
 */
@DisplayName("Plans d'intervention — cas d'utilisation (critères 4.2 et 4.11)")
class PlansDInterventionApplicationTest {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final IdentifiantEtablissement AILLEURS = IdentifiantEtablissement.abitibiTemiscamingue();
    private static final Instant MAINTENANT = Instant.parse("2027-03-01T15:00:00Z");
    private static final LocalDate AUJOURDHUI = LocalDate.of(2027, 3, 1);
    private static final Clock HORLOGE = Clock.fixed(MAINTENANT, ZoneOffset.UTC);
    private static final IdentifiantEquipe EQUIPE = new IdentifiantEquipe(UUID.randomUUID());
    private static final IdentifiantEquipe EQUIPE_DISSOUTE = new IdentifiantEquipe(UUID.randomUUID());
    private static final ContexteAutorisation INFIRMIERE = new ContexteAutorisation("inf.tremblay", ICI, Set.of(),
            Set.of(Role.ROLE_TS_INTERVENANT));
    private static final ContexteAutorisation PILOTE = new ContexteAutorisation("pil.roy", ICI, Set.of(),
            Set.of(Role.ROLE_TS_PILOTAGE));

    private final PlansDInterventionEnMemoire plans = new PlansDInterventionEnMemoire();
    private final DepotsEnMemoire.Usagers usagers = new DepotsEnMemoire.Usagers();
    private final DepotsEnMemoire.Problemes problemes = new DepotsEnMemoire.Problemes();
    private final DepotsEnMemoire.Organisation organisation = new DepotsEnMemoire.Organisation();
    private final DepotsEnMemoire.Comptes comptes = new DepotsEnMemoire.Comptes();
    private final ReferentielsDEssai referentiels = new ReferentielsDEssai();
    /**
     * Les demandes de services que le port laisse lire. Il rend toutes celles qu'on lui a données, quel que soit
     * l'usager demandé : les plans doivent revérifier l'usager eux-mêmes (ADR-0124).
     */
    private final Map<UUID, DemandeDOrigine> demandesLisibles = new LinkedHashMap<>();
    private final DemandesDOrigine demandes = new DemandesDOrigine() {
        @Override
        public List<DemandeDOrigine> deLUsager(ContexteAutorisation contexte, IdentifiantUsager vise) {
            return List.copyOf(demandesLisibles.values());
        }

        @Override
        public Optional<DemandeDOrigine> lisible(ContexteAutorisation contexte, UUID demande) {
            return Optional.ofNullable(demandesLisibles.get(demande));
        }
    };
    private AccesAuxPlans.Dependances dependances;
    private ConsulterLesPlansDIntervention consulter;
    private RedigerLesPlansDIntervention rediger;
    private IdentifiantUsager usager;
    private UUID probleme;

    @BeforeEach
    void preparer() {
        AtomicLong compteur = new AtomicLong();
        dependances = new AccesAuxPlans.Dependances(plans, usagers,
                new ProblemesPourLesPlans(problemes),
                referentiels.consultation());
        consulter = new ConsulterLesPlansDIntervention(dependances,
                PorteesDEssai.duDossier(new DepotsEnMemoire.Consentements(), HORLOGE), etablissement -> HORLOGE,
                demandes);
        rediger = new RedigerLesPlansDIntervention(dependances,
                PorteesDEssai.duDossier(new DepotsEnMemoire.Consentements(), HORLOGE),
                new RedigerLesPlansDIntervention.Annuaires(organisation, comptes, demandes),
                new RedigerLesPlansDIntervention.Sources(HORLOGE, () -> new UUID(0xB, compteur.incrementAndGet())));
        usager = inscrire(ICI);
        ProblemeDeSante plaie = ProblemeDeSante.consigner(new ProblemeDeSante.Description(usager, ICI,
                "Plaie de pression au talon", null, MAINTENANT, null), "inf.tremblay", MAINTENANT);
        problemes.enregistrer(plaie);
        probleme = plaie.identifiant();
        organisation.enregistrerEquipe(Equipe.constituer(EQUIPE, ICI, "PS-EST", "Soins infirmiers SAD",
                Set.of("inf.tremblay")));
        Equipe dissoute = Equipe.constituer(EQUIPE_DISSOUTE, ICI, "PS-EST", "Équipe dissoute", Set.of("inf.roy"));
        dissoute.desactiver();
        organisation.enregistrerEquipe(dissoute);
        comptes.avec(compte("inf.tremblay", ICI, "Julie Tremblay", Role.ROLE_TS_INTERVENANT))
                .avec(compte("ergo.cote", ICI, "Marc Côté", Role.ROLE_TS_INTERVENANT))
                .avec(compte("usager.gagnon", ICI, "Paul Gagnon", Role.ROLE_TS_USAGER))
                .avec(compte("inf.abitibi", AILLEURS, "Lise Abitibi", Role.ROLE_TS_INTERVENANT));
    }

    private Usager.Identite identite() {
        return new Usager.Identite(new NumeroAssuranceMaladie("TREL48531216"), "Gagnon", "Paul",
                LocalDate.of(1940, 1, 1), null, null);
    }

    private IdentifiantUsager inscrire(IdentifiantEtablissement etablissement) {
        Usager inscrit = Usager.inscrire(etablissement, identite(), SourceUsager.SAISIE_MANUELLE, MAINTENANT, "essai");
        usagers.enregistrer(inscrit);
        return inscrit.identifiant();
    }

    private static CompteUtilisateur compte(String identifiant, IdentifiantEtablissement etablissement, String nom,
                                            Role role) {
        return CompteUtilisateur.ouvrir(new CompteUtilisateur.Ouverture(identifiant, null, etablissement, nom,
                Set.of(role), "empreinte", false), MAINTENANT);
    }

    private UUID type(String code) {
        return referentiels.valeur(ICI, TypeDePlan.REFERENTIEL, code);
    }

    private static SaisieDeSuivi actif() {
        return new SaisieDeSuivi(AUJOURDHUI.plusMonths(1), "Plaie refermée", null, EtatDeLElement.ACTIF, null);
    }

    private SaisieDElement plaie(UUID cle, String objectif, SaisieDeSuivi suivi, SaisieDeResponsable... responsables) {
        return new SaisieDElement(cle, new SaisieDIntention("Plaie au talon", probleme, objectif,
                "Pansement aux deux jours"), List.of(responsables), suivi);
    }

    private static SaisieDeResponsable intervenant(String identifiant) {
        return new SaisieDeResponsable(Responsable.Nature.INTERVENANT, identifiant, null);
    }

    private static SaisieDeResponsable equipe(Object identifiant) {
        return new SaisieDeResponsable(Responsable.Nature.EQUIPE, String.valueOf(identifiant), "ignoré");
    }

    private UUID demandeDe(IdentifiantUsager vise, String libelle) {
        UUID demande = new UUID(0xD, demandesLisibles.size() + 1L);
        demandesLisibles.put(demande, new DemandeDOrigine(demande, vise, libelle, "Reçue", MAINTENANT));
        return demande;
    }

    private UUID ouvrirUnPsi(UUID demande) {
        return rediger.ouvrir(INFIRMIERE, usager, new RedigerLesPlansDIntervention.Ouverture(type("PSI"),
                "PSI", demande, new Contenu(AUJOURDHUI, null, List.of(plaie(null, "Maintien à domicile", actif(),
                        new SaisieDeResponsable(Responsable.Nature.PARTENAIRE, null, "Coopérative de soutien"))))));
    }

    private UUID ouvrirUnPti() {
        return rediger.ouvrir(INFIRMIERE, usager, new RedigerLesPlansDIntervention.Ouverture(type("PTI"),
                "PTI de M. Gagnon", null, new Contenu(AUJOURDHUI, null, List.of(plaie(null, "Cicatrisation", actif(),
                        intervenant("inf.tremblay"), equipe(EQUIPE.valeur()))))));
    }

    @Nested
    @DisplayName("Types et responsables")
    class TypesEtResponsables {

        @Test
        @DisplayName("les cinq types semés se proposent avec leurs attributs; un type désactivé ne se propose plus")
        void types() {
            List<VueTypeDePlan> types = consulter.types(PILOTE);
            assertThat(types).extracting(VueTypeDePlan::libelle).containsExactly("Plan thérapeutique infirmier (PTI)",
                    "Plan de soins", "Plan d'intervention (PI)", "Plan d'intervention interdisciplinaire (PII)",
                    "Plan de services individualisé (PSI)");
            assertThat(types.getFirst().professionResponsable()).isEqualTo("Infirmière ou infirmier");
            assertThat(types.getLast().interdisciplinaire()).isTrue();
            assertThat(types.getLast().intersectoriel()).isTrue();
            assertThat(types.get(1).professionResponsable()).isNull();

            referentiels.desactiver(ICI, TypeDePlan.REFERENTIEL, type("PLAN_DE_SOINS"));
            assertThat(consulter.types(INFIRMIERE)).hasSize(4);
        }

        @Test
        @DisplayName("seuls les équipes actives et les comptes d'intervenant actifs de l'établissement sont proposés")
        void responsablesPossibles() {
            VueResponsablesPossibles possibles = rediger.responsables(INFIRMIERE);
            assertThat(possibles.equipes()).extracting(VuesDesPlans.VueOption::libelle)
                    .containsExactly("Soins infirmiers SAD");
            assertThat(possibles.intervenants()).extracting(VuesDesPlans.VueOption::libelle)
                    .containsExactly("Julie Tremblay", "Marc Côté");
            assertThatThrownBy(() -> rediger.responsables(PILOTE)).isInstanceOf(AccesRefuse.class);
        }

        @Test
        @DisplayName("l'administration lit les types pour les configurer, jamais les plans d'un usager (US-635)")
        void administrationLitLesTypes() {
            ContexteAutorisation admin = new ContexteAutorisation("admin", ICI, Set.of(),
                    Set.of(Role.ROLE_TS_ADMINISTRATION));
            assertThat(consulter.types(admin)).hasSize(5);
            assertThatThrownBy(() -> consulter.plans(admin, usager)).isInstanceOf(AccesRefuse.class);
        }

        @Test
        @DisplayName("refus par défaut : sans la permission, ni types ni plans")
        void refusParDefaut() {
            ContexteAutorisation parc = new ContexteAutorisation("parc", ICI, Set.of(), Set.of(Role.ROLE_TS_PARC));
            assertThatThrownBy(() -> consulter.types(parc)).isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> consulter.plans(parc, usager)).isInstanceOf(AccesRefuse.class);
        }
    }

    @Nested
    @DisplayName("Ouvrir et réviser (critère 4.2)")
    class Redaction {

        @Test
        @DisplayName("ouvrir un PTI : version 1, auteur de la session, responsables vérifiés et nommés en clair")
        void ouvrir() {
            UUID plan = ouvrirUnPti();

            VuePlan vue = consulter.plan(PILOTE, usager, plan);
            assertThat(vue.titre()).isEqualTo("PTI de M. Gagnon");
            assertThat(vue.type().professionResponsable()).isEqualTo("Infirmière ou infirmier");
            assertThat(vue.versionEnVigueur()).isOne();
            assertThat(vue.demandeDeService()).isNull();
            assertThat(vue.chronologie()).singleElement().satisfies(version -> {
                assertThat(version.auteur()).isEqualTo("inf.tremblay");
                assertThat(version.enregistreeA()).isEqualTo(MAINTENANT);
                assertThat(version.situationEnClair()).isEqualTo("En vigueur");
                assertThat(version.bilan().ajouts()).isOne();
            });
            assertThat(vue.courante().elements()).singleElement().satisfies(element -> {
                assertThat(element.intention().problemeDeSanteLibelle()).isEqualTo("Plaie de pression au talon");
                assertThat(element.responsables()).extracting(VuesDesPlans.VueResponsable::libelle)
                        .containsExactly("Julie Tremblay", "Soins infirmiers SAD");
                assertThat(element.suivi().etatEnClair()).isEqualTo("Actif");
                assertThat(element.suivi().resultatAttendu()).isEqualTo("Plaie refermée");
            });
            assertThat(consulter.plans(INFIRMIERE, usager)).singleElement().satisfies(resume -> {
                assertThat(resume.type()).isEqualTo("Plan thérapeutique infirmier (PTI)");
                assertThat(resume.ouvertPar()).isEqualTo("inf.tremblay");
                assertThat(resume.elementsActifs()).isOne();
                assertThat(resume.derniereVersion()).isOne();
            });
        }

        @Test
        @DisplayName("un PSI engage un partenaire nommé; il découle, s'il y a lieu, d'une demande de services")
        void psiAvecPartenaire() {
            UUID demande = demandeDe(usager, "Soins infirmiers — Plaie au talon");
            UUID plan = ouvrirUnPsi(demande);
            VuePlan vue = consulter.plan(INFIRMIERE, usager, plan);
            assertThat(vue.demandeDeService()).isEqualTo(new VuesDesPlans.VueDemandeDOrigine(demande.toString(),
                    "Soins infirmiers — Plaie au talon", "Reçue", MAINTENANT, true));
            assertThat(vue.courante().elements().getFirst().responsables()).singleElement()
                    .extracting(VuesDesPlans.VueResponsable::natureEnClair).isEqualTo("Partenaire");
        }

        @Test
        @DisplayName("réviser ajoute une version; un responsable reconduit le reste même si son compte est désactivé")
        void reviser() {
            UUID plan = ouvrirUnPti();
            UUID cle = UUID.fromString(consulter.plan(INFIRMIERE, usager, plan).courante().elements().getFirst().cle());
            CompteUtilisateur desactive = comptes.parIdentifiantDeConnexion("inf.tremblay").orElseThrow();
            desactive.desactiver();
            comptes.enregistrer(desactive);

            int numero = rediger.reviser(INFIRMIERE, usager, plan, new RedigerLesPlansDIntervention.Revision(1,
                    new Contenu(AUJOURDHUI, "Plaie refermée", List.of(
                            plaie(cle, "Cicatrisation", new SaisieDeSuivi(null, "Plaie refermée", "Refermée le 1er mars",
                                    EtatDeLElement.ATTEINT, null), intervenant("inf.tremblay")),
                            plaie(null, "Prévenir les chutes", actif(), intervenant("ergo.cote"))))));

            assertThat(numero).isEqualTo(2);
            assertThat(plans.nombreDeVersions(plan)).isEqualTo(2);
            VueComparaison comparaison = consulter.comparer(PILOTE, usager, plan, 1, 2);
            assertThat(comparaison.changements()).extracting(VuesDesPlans.VueChangement::natureEnClair)
                    .containsExactly("Atteint", "Ajouté");
            assertThat(comparaison.changements().getFirst().ecarts()).extracting(VuesDesPlans.VueEcart::libelle)
                    .contains("Responsables", "Échéance", "Résultat atteint", "État");
            assertThat(comparaison.dateDEntreeEnVigueurChangee()).isFalse();
            assertThat(consulter.plan(PILOTE, usager, plan).chronologie()).extracting(
                    version -> version.bilan().atteints() + "/" + version.bilan().ajouts() + "/" + version.situation())
                    .containsExactly("1/1/EN_VIGUEUR", "0/1/REMPLACEE");
            assertThat(consulter.version(PILOTE, usager, plan, 1).elements()).singleElement()
                    .extracting(element -> element.suivi().etat()).isEqualTo("ACTIF");
        }

        @Test
        @DisplayName("le lien à un problème du dossier se compare par son libellé")
        void lienAuProbleme() {
            UUID plan = ouvrirUnPti();
            UUID cle = UUID.fromString(consulter.plan(INFIRMIERE, usager, plan).courante().elements().getFirst().cle());
            rediger.reviser(INFIRMIERE, usager, plan, new RedigerLesPlansDIntervention.Revision(1, new Contenu(
                    AUJOURDHUI, "Lien retiré", List.of(new SaisieDElement(cle, new SaisieDIntention("Plaie au talon",
                    null, "Cicatrisation", "Pansement aux deux jours"), List.of(intervenant("inf.tremblay"),
                    equipe(EQUIPE.valeur())), actif())))));
            assertThat(consulter.comparer(INFIRMIERE, usager, plan, 1, 2).changements().getFirst().ecarts())
                    .singleElement().satisfies(ecart -> {
                        assertThat(ecart.avant()).isEqualTo("Plaie de pression au talon");
                        assertThat(ecart.apres()).isNull();
                    });
        }

        @Test
        @DisplayName("une version future est « à venir » : aucune n'est en vigueur avant sa date")
        void versionAVenir() {
            UUID plan = rediger.ouvrir(INFIRMIERE, usager, new RedigerLesPlansDIntervention.Ouverture(type("PI"),
                    "PI", null, new Contenu(AUJOURDHUI.plusDays(7), null, List.of(plaie(null, "Objectif", actif())))));
            VuePlan vue = consulter.plan(INFIRMIERE, usager, plan);
            assertThat(vue.versionEnVigueur()).isNull();
            assertThat(vue.courante().resume().situationEnClair()).isEqualTo("À venir");
            assertThat(consulter.plans(INFIRMIERE, usager).getFirst().versionEnVigueur()).isNull();
        }

        @Test
        @DisplayName("la saisie se vérifie dans l'établissement : équipe, intervenant, problème, clé, type actif")
        void verificationsDeLaSaisie() {
            assertThatThrownBy(() -> ouvrirAvec(plaie(null, "O", actif(), equipe(EQUIPE_DISSOUTE.valeur()))))
                    .hasMessageContaining("équipe n'existe pas");
            assertThatThrownBy(() -> ouvrirAvec(plaie(null, "O", actif(), equipe("pas-un-uuid"))))
                    .hasMessageContaining("par son identifiant");
            assertThatThrownBy(() -> ouvrirAvec(plaie(null, "O", actif(),
                    new SaisieDeResponsable(Responsable.Nature.EQUIPE, null, null))))
                    .hasMessageContaining("par son identifiant");
            assertThatThrownBy(() -> ouvrirAvec(plaie(null, "O", actif(), intervenant("inf.abitibi"))))
                    .hasMessageContaining("pas de compte actif");
            assertThatThrownBy(() -> ouvrirAvec(plaie(null, "O", actif(), intervenant(null))))
                    .hasMessageContaining("pas de compte actif");
            assertThatThrownBy(() -> ouvrirAvec(plaie(null, "O", actif(), new SaisieDeResponsable(null, "x", "y"))))
                    .hasMessageContaining("intervenant, d'une équipe ou d'un partenaire");
            assertThatThrownBy(() -> ouvrirAvec(new SaisieDElement(null, new SaisieDIntention("P", UUID.randomUUID(),
                    "O", "M"), null, actif()))).hasMessageContaining("ne figure pas au dossier");
            assertThatThrownBy(() -> ouvrirAvec(new SaisieDElement(null, null, null, actif())))
                    .hasMessageContaining("Chaque élément");
            assertThatThrownBy(() -> ouvrirAvec(plaie(null, "O", null))).hasMessageContaining("Chaque élément");
            assertThatThrownBy(() -> ouvrirAvec((SaisieDElement) null)).hasMessageContaining("Chaque élément");
            assertThatThrownBy(() -> rediger.ouvrir(INFIRMIERE, usager, new RedigerLesPlansDIntervention.Ouverture(
                    type("PTI"), "T", null, null))).hasMessageContaining("au moins une problématique");
            assertThatThrownBy(() -> rediger.ouvrir(INFIRMIERE, usager, new RedigerLesPlansDIntervention.Ouverture(
                    type("PTI"), "T", null, new Contenu(AUJOURDHUI, null, null))))
                    .hasMessageContaining("au moins une problématique");

            UUID plan = ouvrirUnPti();
            assertThatThrownBy(() -> rediger.reviser(INFIRMIERE, usager, plan, new RedigerLesPlansDIntervention.Revision(
                    1, new Contenu(AUJOURDHUI, "M", List.of(plaie(UUID.randomUUID(), "O", actif()))))))
                    .hasMessageContaining("ne figure pas dans la version précédente");

            referentiels.desactiver(ICI, TypeDePlan.REFERENTIEL, type("PI"));
            assertThatThrownBy(() -> rediger.ouvrir(INFIRMIERE, usager, new RedigerLesPlansDIntervention.Ouverture(
                    type("PI"), "T", null, new Contenu(AUJOURDHUI, null, List.of(plaie(null, "O", actif()))))))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("désactivée");
        }

        private UUID ouvrirAvec(SaisieDElement element) {
            List<SaisieDElement> elements = new ArrayList<>();
            elements.add(element);
            return rediger.ouvrir(INFIRMIERE, usager, new RedigerLesPlansDIntervention.Ouverture(type("PSI"), "T", null,
                    new Contenu(AUJOURDHUI, null, elements)));
        }

        @Test
        @DisplayName("le type d'un plan désactivé depuis n'empêche pas de le réviser")
        void typeDesactiveDepuis() {
            UUID plan = ouvrirUnPti();
            UUID cle = UUID.fromString(consulter.plan(INFIRMIERE, usager, plan).courante().elements().getFirst().cle());
            referentiels.desactiver(ICI, TypeDePlan.REFERENTIEL, type("PTI"));
            assertThat(rediger.reviser(INFIRMIERE, usager, plan, new RedigerLesPlansDIntervention.Revision(1,
                    new Contenu(AUJOURDHUI.plusDays(1), "Report", List.of(plaie(cle, "Cicatrisation", actif(),
                            intervenant("inf.tremblay"), equipe(EQUIPE.valeur()))))))).isEqualTo(2);
        }
    }

    @Nested
    @DisplayName("Droits et cloisonnement")
    class Droits {

        @Test
        @DisplayName("le pilotage lit sans rédiger; un usager inconnu ou d'un autre établissement est introuvable")
        void lectureEtRedaction() {
            UUID plan = ouvrirUnPti();
            assertThatThrownBy(() -> rediger.reviser(PILOTE, usager, plan, new RedigerLesPlansDIntervention.Revision(1,
                    new Contenu(AUJOURDHUI, "M", List.of())))).isInstanceOf(AccesRefuse.class);
            IdentifiantUsager inconnu = new IdentifiantUsager(UUID.randomUUID());
            assertThatThrownBy(() -> consulter.plans(INFIRMIERE, inconnu)).isInstanceOf(RessourceIntrouvable.class);
            IdentifiantUsager voisin = inscrire(AILLEURS);
            assertThatThrownBy(() -> consulter.plans(INFIRMIERE, voisin)).isInstanceOf(RessourceIntrouvable.class);
        }

        @Test
        @DisplayName("le plan d'un autre usager ne se lit pas sous celui-ci")
        void planDUnAutreUsager() {
            UUID plan = ouvrirUnPti();
            IdentifiantUsager autre = inscrire(ICI);
            assertThatThrownBy(() -> consulter.plan(INFIRMIERE, autre, plan)).isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> consulter.version(INFIRMIERE, usager, UUID.randomUUID(), 1))
                    .isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> consulter.version(INFIRMIERE, usager, plan, 9))
                    .isInstanceOf(RessourceIntrouvable.class);
        }

        @Test
        @DisplayName("à portée d'équipe, l'usager qu'aucune équipe de la personne ne suit reste fermé")
        void porteeDEquipe() {
            ouvrirUnPti();
            String permission = "dossier-sante.plans.consulter";
            ContexteAutorisation dEquipe = new ContexteAutorisation("inf.equipe", ICI, Set.of(EQUIPE),
                    Set.of(Role.ROLE_TS_INTERVENANT), Set.of(permission)).avecPortee(Set.of(permission));
            assertThatThrownBy(() -> consulter.plans(dEquipe, usager)).isInstanceOf(AccesRefuse.class);
        }

        @Test
        @DisplayName("un plan d'un autre établissement rendu par un dépôt qui fuit est refusé")
        void defenseEnProfondeur() {
            UUID plan = ouvrirUnPti();
            PlanDIntervention fuite = plans.parIdentifiant(ICI, plan).orElseThrow();
            PlanDIntervention etranger = PlanDIntervention.reconstituer(new PlanDIntervention.EnteteDuPlan(plan,
                    AILLEURS, usager, fuite.entete().designation()), fuite.versions());
            PlansDInterventionEnMemoire quiFuit = new PlansDInterventionEnMemoire() {
                @Override
                public Optional<PlanDIntervention> parIdentifiant(IdentifiantEtablissement etablissement, UUID id) {
                    return Optional.of(etranger);
                }
            };
            ConsulterLesPlansDIntervention fuyant = new ConsulterLesPlansDIntervention(new AccesAuxPlans.Dependances(
                    quiFuit, usagers, new ProblemesPourLesPlans(problemes), referentiels.consultation()),
                    PorteesDEssai.duDossier(new DepotsEnMemoire.Consentements(), HORLOGE), etablissement -> HORLOGE);
            assertThatThrownBy(() -> fuyant.plan(INFIRMIERE, usager, plan)).isInstanceOf(AccesRefuse.class);
        }
    }
    @Nested
    @DisplayName("Lien avec la demande de services (critère 4.2, ADR-0124)")
    class DemandeDOrigineDuPlan {

        @Test
        @DisplayName("les demandes proposées à l'ouverture sont celles de l'usager, même si le port en rend d'autres")
        void demandesPossibles() {
            UUID sienne = demandeDe(usager, "Soins infirmiers — Plaie au talon");
            demandeDe(IdentifiantUsager.de(new UUID(9, 9).toString()), "Ergothérapie — Autre usager");

            assertThat(rediger.demandesPossibles(INFIRMIERE, usager)).singleElement().satisfies(demande -> {
                assertThat(demande.identifiant()).isEqualTo(sienne.toString());
                assertThat(demande.libelle()).isEqualTo("Soins infirmiers — Plaie au talon");
                assertThat(demande.lisible()).isTrue();
            });
        }

        @Test
        @DisplayName("la demande d'un autre usager est refusée à l'ouverture, et aucun plan n'est ouvert")
        void demandeDUnAutreUsager() {
            UUID autre = demandeDe(IdentifiantUsager.de(new UUID(9, 9).toString()), "Ergothérapie — Autre usager");

            assertThatThrownBy(() -> ouvrirUnPsi(autre)).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("concerne un autre usager");
            assertThat(consulter.plans(INFIRMIERE, usager)).isEmpty();
        }

        @Test
        @DisplayName("une demande introuvable ou hors de portée est refusée à l'ouverture")
        void demandeIntrouvable() {
            assertThatThrownBy(() -> ouvrirUnPsi(new UUID(0xE, 1))).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("introuvable dans votre établissement ou hors de votre portée");
            assertThat(consulter.plans(INFIRMIERE, usager)).isEmpty();
        }

        @Test
        @DisplayName("une demande devenue illisible garde son identifiant, sans libellé")
        void demandeDevenueIllisible() {
            UUID demande = demandeDe(usager, "Soins infirmiers — Plaie au talon");
            UUID plan = ouvrirUnPsi(demande);
            demandesLisibles.clear();

            assertThat(consulter.plan(INFIRMIERE, usager, plan).demandeDeService()).isEqualTo(
                    new VuesDesPlans.VueDemandeDOrigine(demande.toString(), null, null, null, false));
        }

        @Test
        @DisplayName("une demande que le port attribue à un autre usager ne se nomme pas sous le plan")
        void demandeAttribueeAilleurs() {
            UUID demande = demandeDe(usager, "Soins infirmiers — Plaie au talon");
            UUID plan = ouvrirUnPsi(demande);
            demandesLisibles.put(demande, new DemandeDOrigine(demande, IdentifiantUsager.de(new UUID(9, 9).toString()),
                    "Ergothérapie", "Reçue", MAINTENANT));

            assertThat(consulter.plan(INFIRMIERE, usager, plan).demandeDeService().lisible()).isFalse();
        }

        @Test
        @DisplayName("sans port des demandes, la lecture garde l'identifiant et l'ouverture refuse toute demande")
        void sansPortDesDemandes() {
            UUID demande = demandeDe(usager, "Soins infirmiers — Plaie au talon");
            UUID plan = ouvrirUnPsi(demande);
            ConsulterLesPlansDIntervention sansPort = new ConsulterLesPlansDIntervention(dependances,
                    PorteesDEssai.duDossier(new DepotsEnMemoire.Consentements(), HORLOGE), etablissement -> HORLOGE);

            assertThat(sansPort.plan(INFIRMIERE, usager, plan).demandeDeService().lisible()).isFalse();
            assertThat(new RedigerLesPlansDIntervention.Annuaires(organisation, comptes).demandes())
                    .isSameAs(DemandesDOrigine.AUCUNE);
        }

        @Test
        @DisplayName("les plans issus d'une demande se lisent depuis elle, sous les droits de lecture des plans")
        void plansIssusDeLaDemande() {
            UUID demande = demandeDe(usager, "Soins infirmiers — Plaie au talon");
            UUID plan = ouvrirUnPsi(demande);
            ouvrirUnPti();
            PlansPourLesDemandes issus = new PlansPourLesDemandes(dependances,
                    PorteesDEssai.duDossier(new DepotsEnMemoire.Consentements(), HORLOGE), etablissement -> HORLOGE);

            assertThat(issus.issusDe(INFIRMIERE, usager, demande)).singleElement().satisfies(issu -> {
                assertThat(issu.identifiant()).isEqualTo(plan);
                assertThat(issu.usager()).isEqualTo(usager);
                assertThat(issu.type()).isEqualTo(consulter.plan(INFIRMIERE, usager, plan).type().libelle());
                assertThat(issu.titre()).isEqualTo("PSI");
            });
            assertThat(issus.issusDe(INFIRMIERE, usager, new UUID(0xE, 2))).isEmpty();
            ContexteAutorisation sansDroit = new ContexteAutorisation("adm.roy", ICI, Set.of(), Set.of());
            assertThat(issus.issusDe(sansDroit, usager, demande)).isEmpty();
        }
    }

    @Nested
    @DisplayName("Lecture offerte aux partenaires (addenda 1, Q18; ADR-0178)")
    class LectureOfferteAuxPartenaires {

        private PlansOuvertsAuxPartenaires ouverts() {
            return new PlansOuvertsAuxPartenaires(dependances,
                    PorteesDEssai.duDossier(new DepotsEnMemoire.Consentements(), HORLOGE), etablissement -> HORLOGE);
        }

        @Test
        @DisplayName("sous les droits des plans : rédiger pour nommer, consulter pour lire; le type dit s'il est intersectoriel")
        void sousLesDroitsDesPlans() {
            UUID psi = ouvrirUnPsi(null);
            UUID pti = ouvrirUnPti();

            assertThat(ouverts().aGerer(INFIRMIERE, usager, psi)).hasValueSatisfying(lu -> {
                assertThat(lu.plan().identifiant()).isEqualTo(psi);
                assertThat(lu.type().caracteres().estIntersectoriel()).isTrue();
                assertThat(lu.aujourdhui()).isEqualTo(AUJOURDHUI);
            });
            assertThat(ouverts().aConsulter(PILOTE, usager, pti)).hasValueSatisfying(lu ->
                    assertThat(lu.type().caracteres().estIntersectoriel()).isFalse());
            assertThatThrownBy(() -> ouverts().aGerer(PILOTE, usager, psi)).isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> ouverts().aGerer(INFIRMIERE, usager, UUID.randomUUID()))
                    .isInstanceOf(RessourceIntrouvable.class);
            assertThat(ouverts().plansLisibles(INFIRMIERE, usager)).isTrue();
            assertThat(ouverts().plansLisibles(new ContexteAutorisation("adm.roy", ICI, Set.of(), Set.of()), usager))
                    .isFalse();
        }

        @Test
        @DisplayName("pour le portail, sans droit de la personne, mais dans l'établissement et pour cet usager seulement")
        void pourLePortail() {
            UUID psi = ouvrirUnPsi(null);
            ContexteAutorisation partenaire = new ContexteAutorisation("eesad.julie", ICI, Set.of(),
                    Set.of(Role.ROLE_TS_PARTENAIRE));

            assertThat(ouverts().pourLePortail(partenaire, usager, psi)).isPresent();
            assertThat(ouverts().pourLePortail(partenaire, inscrire(ICI), psi)).isEmpty();
            assertThat(ouverts().pourLePortail(partenaire, usager, UUID.randomUUID())).isEmpty();
            assertThat(ouverts().pourLePortail(new ContexteAutorisation("x", AILLEURS, Set.of(), Set.of()), usager,
                    psi)).isEmpty();
        }
    }
}
