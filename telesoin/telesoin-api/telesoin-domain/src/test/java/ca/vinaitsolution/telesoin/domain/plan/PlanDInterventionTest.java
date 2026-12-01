package ca.vinaitsolution.telesoin.domain.plan;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.Libelles;
import ca.vinaitsolution.telesoin.domain.referentiel.ValeurDeReferentiel;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.UUID;
import java.util.stream.IntStream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Plans d'intervention (critères 4.2 et 4.11 du Devis, ADR-0030) : ce qu'un plan admet, comment il se
 * révise sans rien perdre, et ce que dit la comparaison de deux versions.
 */
@DisplayName("Plan d'intervention (critères 4.2 et 4.11)")
class PlanDInterventionTest {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final IdentifiantUsager USAGER = new IdentifiantUsager(UUID.randomUUID());
    private static final IdentifiantValeur PTI = new IdentifiantValeur(UUID.randomUUID());
    private static final LocalDate JOUR = LocalDate.of(2027, 3, 1);
    private static final Instant INSTANT = Instant.parse("2027-03-01T15:00:00Z");
    private static final UUID CLE = UUID.fromString("00000000-0000-4000-8000-000000000001");
    private static final UUID AUTRE_CLE = UUID.fromString("00000000-0000-4000-8000-000000000002");
    private static final Responsable EQUIPE = Responsable.equipe(UUID.randomUUID(), "Soins infirmiers SAD");
    private static final Responsable INFIRMIERE = Responsable.intervenant("inf.tremblay", "Julie Tremblay");
    private static final Responsable PARTENAIRE = Responsable.partenaire("Coopérative de services à domicile");

    private static TypeDePlan type(boolean actif, boolean interdisciplinaire, boolean intersectoriel) {
        return new TypeDePlan(PTI, "PTI", actif,
                new TypeDePlan.Caracteres(interdisciplinaire, intersectoriel, Optional.of("INFIRMIERE")));
    }

    private static ElementDuPlan.Suivi suivi(EtatDeLElement etat, String atteint, String motif) {
        return new ElementDuPlan.Suivi(Optional.of(JOUR.plusMonths(1)),
                new ElementDuPlan.Resultats(Optional.of("Plaie refermée"), Optional.ofNullable(atteint)), etat,
                Optional.ofNullable(motif));
    }

    private static ElementDuPlan element(UUID cle, String objectif, List<Responsable> responsables,
                                         ElementDuPlan.Suivi suivi) {
        return new ElementDuPlan(cle, new ElementDuPlan.Intention("Plaie au talon", Optional.empty(), objectif,
                "Pansement aux deux jours"), responsables, suivi);
    }

    private static ElementDuPlan actif(UUID cle, String objectif) {
        return element(cle, objectif, List.of(INFIRMIERE), suivi(EtatDeLElement.ACTIF, null, null));
    }

    private static PlanDIntervention.Auteur auteur() {
        return new PlanDIntervention.Auteur("inf.tremblay", INSTANT);
    }

    private static PlanDIntervention.EnteteDuPlan entete() {
        return new PlanDIntervention.EnteteDuPlan(UUID.randomUUID(), ICI, USAGER,
                new PlanDIntervention.Designation(PTI, "  PTI de M. Gagnon ", null));
    }

    private static PlanDIntervention ouvert() {
        return PlanDIntervention.ouvrir(entete(), type(true, false, false),
                new PlanDIntervention.Contenu(JOUR, null, List.of(actif(CLE, "Cicatrisation"))), auteur());
    }

    @Nested
    @DisplayName("Textes, responsables et états")
    class Elements {

        @Test
        @DisplayName("un texte est obligatoire, borné, et débarrassé de ses espaces de bord")
        void textes() {
            assertThat(TexteDuPlan.exiger("  Objectif ", "L'objectif", 20)).isEqualTo("Objectif");
            assertThatThrownBy(() -> TexteDuPlan.exiger(null, "L'objectif", 20))
                    .isInstanceOf(RegleMetierViolee.class).hasMessage("L'objectif est obligatoire.");
            assertThatThrownBy(() -> TexteDuPlan.exiger("   ", "L'objectif", 20)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> TexteDuPlan.exiger("x".repeat(21), "L'objectif", 20))
                    .hasMessage("L'objectif dépasse 20 caractères.");
            assertThat(TexteDuPlan.facultatif((Optional<String>) null, "Le motif", 5)).isEmpty();
            assertThat(TexteDuPlan.facultatif(Optional.of(" a "), "Le motif", 5)).contains("a");
        }

        @Test
        @DisplayName("un responsable dit sa nature et son nom; le partenaire n'a pas de référence")
        void responsables() {
            assertThat(PARTENAIRE.reference()).isNull();
            assertThat(new Responsable(Responsable.Nature.PARTENAIRE, "ignoree", "Ressource").reference()).isNull();
            assertThat(EQUIPE.enClair()).isEqualTo("Équipe : Soins infirmiers SAD");
            assertThat(INFIRMIERE.enClair()).isEqualTo("Intervenant : Julie Tremblay");
            assertThat(Responsable.Nature.PARTENAIRE.enClair()).isEqualTo("Partenaire");
            assertThatThrownBy(() -> new Responsable(null, "x", "y")).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> Responsable.equipe(null, "Équipe")).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> Responsable.intervenant("inf", " ")).isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("deux responsables sont les mêmes par leur référence, ou par le nom pour un partenaire")
        void memeResponsable() {
            assertThat(INFIRMIERE.designeLeMeme(Responsable.intervenant("inf.tremblay", "Autre nom"))).isTrue();
            assertThat(INFIRMIERE.designeLeMeme(Responsable.intervenant("inf.roy", "Julie Tremblay"))).isFalse();
            assertThat(INFIRMIERE.designeLeMeme(EQUIPE)).isFalse();
            assertThat(PARTENAIRE.designeLeMeme(Responsable.partenaire("COOPÉRATIVE DE SERVICES À DOMICILE"))).isTrue();
            assertThat(PARTENAIRE.designeLeMeme(Responsable.partenaire("Pharmacie"))).isFalse();
        }

        @Test
        @DisplayName("les états, situations et natures de changement se disent en mots")
        void enClair() {
            assertThat(EtatDeLElement.ACTIF.enClair()).isEqualTo("Actif");
            assertThat(EtatDeLElement.ATTEINT.enClair()).isEqualTo("Atteint");
            assertThat(EtatDeLElement.CESSE.enClair()).isEqualTo("Cessé");
            assertThat(SituationDeLaVersion.EN_VIGUEUR.enClair()).isEqualTo("En vigueur");
            assertThat(SituationDeLaVersion.A_VENIR.enClair()).isEqualTo("À venir");
            assertThat(SituationDeLaVersion.REMPLACEE.enClair()).isEqualTo("Remplacée");
            assertThat(ComparaisonDeVersions.Nature.AJOUTE.enClair()).isEqualTo("Ajouté");
            assertThat(ComparaisonDeVersions.Nature.MODIFIE.enClair()).isEqualTo("Modifié");
            assertThat(new EcartDeChamp(EcartDeChamp.MOYENS, "a", "b").libelle()).isEqualTo("Moyens et interventions");
        }

        @Test
        @DisplayName("un élément cessé dit pourquoi, un élément atteint dit ce qui l'a été, et seul un cessé a un motif")
        void coherenceDuSuivi() {
            assertThatThrownBy(() -> suivi(EtatDeLElement.CESSE, null, null))
                    .hasMessageContaining("motif de cessation");
            assertThatThrownBy(() -> suivi(EtatDeLElement.ACTIF, null, "Refus de l'usager"))
                    .hasMessageContaining("Seul un élément cessé");
            assertThatThrownBy(() -> suivi(EtatDeLElement.ATTEINT, " ", null))
                    .hasMessageContaining("résultat atteint");
            assertThatThrownBy(() -> new ElementDuPlan.Suivi(null, null, null, null))
                    .hasMessageContaining("actif, atteint ou cessé");
            ElementDuPlan.Suivi minimal = new ElementDuPlan.Suivi(null, null, EtatDeLElement.ACTIF, null);
            assertThat(minimal.echeance()).isEmpty();
            assertThat(minimal.resultats().attendu()).isEmpty();
            assertThat(minimal.motifDeCessation()).isEmpty();
            assertThat(new ElementDuPlan.Resultats(null, null).atteint()).isEmpty();
            assertThat(suivi(EtatDeLElement.CESSE, null, " Déménagement ").motifDeCessation()).contains("Déménagement");
        }

        @Test
        @DisplayName("un élément porte une clé, une intention et un suivi, et au plus dix responsables distincts")
        void elementBorne() {
            ElementDuPlan.Suivi suivi = suivi(EtatDeLElement.ACTIF, null, null);
            ElementDuPlan.Intention intention = new ElementDuPlan.Intention("P", null, "O", "M");
            assertThat(intention.problemeDeSante()).isEmpty();
            assertThatThrownBy(() -> new ElementDuPlan(null, intention, List.of(), suivi))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ElementDuPlan(CLE, null, List.of(), suivi)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ElementDuPlan(CLE, intention, List.of(), null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThat(new ElementDuPlan(CLE, intention, null, suivi).responsables()).isEmpty();
            List<Responsable> onze = IntStream.range(0, 11).mapToObj(rang -> Responsable.partenaire("P" + rang)).toList();
            assertThatThrownBy(() -> new ElementDuPlan(CLE, intention, onze, suivi)).hasMessageContaining("au plus 10");
            assertThatThrownBy(() -> new ElementDuPlan(CLE, intention, List.of(INFIRMIERE,
                    Responsable.intervenant("inf.tremblay", "J. T.")), suivi)).hasMessageContaining("nommé deux fois");
            assertThatThrownBy(() -> new ElementDuPlan.Intention(" ", null, "O", "M")).hasMessageContaining("problématique");
            assertThat(element(CLE, "O", List.of(PARTENAIRE), suivi).engageUnPartenaire()).isTrue();
            assertThat(element(CLE, "O", List.of(EQUIPE), suivi).engageUnPartenaire()).isFalse();
        }

        @Test
        @DisplayName("les écarts entre deux versions d'un élément se lisent champ par champ, en clair")
        void ecarts() {
            UUID probleme = UUID.randomUUID();
            ElementDuPlan avant = new ElementDuPlan(CLE, new ElementDuPlan.Intention("P1", Optional.empty(), "O1", "M1"),
                    List.of(), new ElementDuPlan.Suivi(Optional.empty(), new ElementDuPlan.Resultats(Optional.empty(),
                    Optional.empty()), EtatDeLElement.ACTIF, Optional.empty()));
            ElementDuPlan apres = new ElementDuPlan(CLE, new ElementDuPlan.Intention("P2", Optional.of(probleme), "O2",
                    "M2"), List.of(EQUIPE, PARTENAIRE), new ElementDuPlan.Suivi(Optional.of(JOUR),
                    new ElementDuPlan.Resultats(Optional.of("attendu"), Optional.of("atteint")), EtatDeLElement.CESSE,
                    Optional.of("Hospitalisation")));

            List<EcartDeChamp> ecarts = apres.ecartsDepuis(avant);

            assertThat(ecarts).extracting(EcartDeChamp::champ).containsExactly(EcartDeChamp.PROBLEMATIQUE,
                    EcartDeChamp.PROBLEME_DE_SANTE, EcartDeChamp.OBJECTIF, EcartDeChamp.MOYENS,
                    EcartDeChamp.RESPONSABLES, EcartDeChamp.ECHEANCE, EcartDeChamp.RESULTAT_ATTENDU,
                    EcartDeChamp.RESULTAT_ATTEINT, EcartDeChamp.ETAT, EcartDeChamp.MOTIF_DE_CESSATION);
            assertThat(ecarts.get(1).apres()).isEqualTo(probleme.toString());
            assertThat(ecarts.get(4)).isEqualTo(new EcartDeChamp(EcartDeChamp.RESPONSABLES, null,
                    "Équipe : Soins infirmiers SAD; Partenaire : Coopérative de services à domicile"));
            assertThat(ecarts.get(5).apres()).isEqualTo("2027-03-01");
            assertThat(ecarts.get(8)).isEqualTo(new EcartDeChamp(EcartDeChamp.ETAT, "Actif", "Cessé"));
            assertThat(avant.ecartsDepuis(avant)).isEmpty();
        }
    }

    @Nested
    @DisplayName("Types de plan")
    class Types {

        private ValeurDeReferentiel valeur(Map<String, String> attributs, boolean active) {
            return new ValeurDeReferentiel(PTI, ICI, TypeDePlan.REFERENTIEL, "PSI", Libelles.francais("PSI"), 1, active,
                    null, new TreeMap<>(attributs), null);
        }

        @Test
        @DisplayName("les attributs du référentiel décident, jamais le code de la valeur")
        void depuisLeReferentiel() {
            TypeDePlan psi = TypeDePlan.depuis(valeur(Map.of(TypeDePlan.ATTRIBUT_INTERDISCIPLINAIRE, "true",
                    TypeDePlan.ATTRIBUT_INTERSECTORIEL, "true", TypeDePlan.ATTRIBUT_PROFESSION_RESPONSABLE, " "), true));
            assertThat(psi.estActif()).isTrue();
            assertThat(psi.caracteres().estInterdisciplinaire()).isTrue();
            assertThat(psi.caracteres().estIntersectoriel()).isTrue();
            assertThat(psi.caracteres().professionResponsable()).isEmpty();

            TypeDePlan pti = TypeDePlan.depuis(valeur(Map.of(TypeDePlan.ATTRIBUT_PROFESSION_RESPONSABLE, "INFIRMIERE"),
                    false));
            assertThat(pti.estActif()).isFalse();
            assertThat(pti.caracteres().estIntersectoriel()).isFalse();
            assertThat(pti.caracteres().professionResponsable()).contains("INFIRMIERE");
            assertThat(TypeDePlan.depuis(valeur(Map.of(), true)).caracteres().professionResponsable()).isEmpty();
        }

        @Test
        @DisplayName("seul un plan intersectoriel engage un partenaire hors de l'établissement")
        void intersectoriel() {
            List<ElementDuPlan> avecPartenaire = List.of(element(CLE, "O", List.of(PARTENAIRE),
                    suivi(EtatDeLElement.ACTIF, null, null)));
            assertThatThrownBy(() -> type(true, true, false).exigerConforme(avecPartenaire))
                    .hasMessageContaining("n'engage pas de partenaire");
            type(true, false, true).exigerConforme(avecPartenaire);
        }

        @Test
        @DisplayName("un plan interdisciplinaire nomme qui porte chaque élément actif")
        void interdisciplinaire() {
            ElementDuPlan sansResponsable = element(CLE, "O", List.of(), suivi(EtatDeLElement.ACTIF, null, null));
            ElementDuPlan cesseSansResponsable = element(AUTRE_CLE, "O", List.of(),
                    suivi(EtatDeLElement.CESSE, null, "Refus"));
            assertThatThrownBy(() -> type(true, true, false).exigerConforme(List.of(sansResponsable)))
                    .hasMessageContaining("interdisciplinaire");
            type(true, true, false).exigerConforme(List.of(cesseSansResponsable, actif(CLE, "O")));
            type(true, false, false).exigerConforme(List.of(sansResponsable));
        }
    }

    @Nested
    @DisplayName("Versions")
    class Versions {

        private VersionDuPlan.Enregistrement enregistrement() {
            return new VersionDuPlan.Enregistrement(JOUR, "inf.tremblay", INSTANT);
        }

        @Test
        @DisplayName("une version est numérotée, datée, signée de son auteur et porte au moins un élément")
        void bornes() {
            assertThatThrownBy(() -> new VersionDuPlan(0, enregistrement(), null, List.of(actif(CLE, "O"))))
                    .hasMessageContaining("à partir de 1");
            assertThatThrownBy(() -> new VersionDuPlan.Enregistrement(null, "a", INSTANT))
                    .hasMessageContaining("date d'entrée en vigueur");
            assertThatThrownBy(() -> new VersionDuPlan.Enregistrement(JOUR, " ", INSTANT))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new VersionDuPlan.Enregistrement(JOUR, "a", null))
                    .isInstanceOf(NullPointerException.class);
            assertThatThrownBy(() -> new VersionDuPlan(1, null, null, List.of(actif(CLE, "O"))))
                    .isInstanceOf(NullPointerException.class);
            assertThatThrownBy(() -> new VersionDuPlan(2, enregistrement(), Optional.of(" "), List.of(actif(CLE, "O"))))
                    .hasMessageContaining("indiquez le motif");
            assertThatThrownBy(() -> new VersionDuPlan(1, enregistrement(), null, null))
                    .hasMessageContaining("au moins une problématique");
            List<ElementDuPlan> trop = new ArrayList<>();
            IntStream.range(0, 51).forEach(rang -> trop.add(actif(UUID.randomUUID(), "O" + rang)));
            assertThatThrownBy(() -> new VersionDuPlan(1, enregistrement(), null, trop))
                    .hasMessageContaining("au plus 50");
            assertThatThrownBy(() -> new VersionDuPlan(1, enregistrement(), null, List.of(actif(CLE, "A"),
                    actif(CLE, "B")))).hasMessageContaining("deux fois");
        }

        @Test
        @DisplayName("une version se lit : date, auteur, instant, éléments par clé et décompte par état")
        void lecture() {
            VersionDuPlan version = new VersionDuPlan(1, enregistrement(), Optional.empty(), List.of(actif(CLE, "A"),
                    element(AUTRE_CLE, "B", List.of(), suivi(EtatDeLElement.ATTEINT, "Fait", null))));
            assertThat(version.enVigueurLe()).isEqualTo(JOUR);
            assertThat(version.auteur()).isEqualTo("inf.tremblay");
            assertThat(version.enregistreeA()).isEqualTo(INSTANT);
            assertThat(version.element(AUTRE_CLE)).get().extracting(ElementDuPlan::objectif).isEqualTo("B");
            assertThat(version.element(UUID.randomUUID())).isEmpty();
            assertThat(version.compte(EtatDeLElement.ACTIF)).isOne();
            assertThat(version.compte(EtatDeLElement.CESSE)).isZero();
        }
    }

    @Nested
    @DisplayName("Ouverture et révision")
    class Revision {

        @Test
        @DisplayName("l'en-tête porte identifiant, établissement, usager et désignation; le titre est obligatoire")
        void enteteBorne() {
            PlanDIntervention.Designation designation = new PlanDIntervention.Designation(PTI, "Titre", null);
            assertThat(designation.demandeDeService()).isEmpty();
            assertThatThrownBy(() -> new PlanDIntervention.EnteteDuPlan(null, ICI, USAGER, designation))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new PlanDIntervention.EnteteDuPlan(UUID.randomUUID(), null, USAGER, designation))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new PlanDIntervention.EnteteDuPlan(UUID.randomUUID(), ICI, null, designation))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new PlanDIntervention.EnteteDuPlan(UUID.randomUUID(), ICI, USAGER, null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new PlanDIntervention.Designation(null, "T", null))
                    .isInstanceOf(NullPointerException.class);
            assertThatThrownBy(() -> new PlanDIntervention.Designation(PTI, "x".repeat(201), null))
                    .hasMessageContaining("200");
        }

        @Test
        @DisplayName("un plan s'ouvre avec sa version 1, d'un type actif qui est le sien et dont il respecte les règles")
        void ouverture() {
            PlanDIntervention plan = ouvert();
            assertThat(plan.entete().designation().titre()).isEqualTo("PTI de M. Gagnon");
            assertThat(plan.etablissement()).isEqualTo(ICI);
            assertThat(plan.usager()).isEqualTo(USAGER);
            assertThat(plan.versions()).singleElement().satisfies(version -> {
                assertThat(version.numero()).isOne();
                assertThat(version.motif()).isEmpty();
                assertThat(version.auteur()).isEqualTo("inf.tremblay");
            });
            assertThat(plan.premiere()).isSameAs(plan.derniere());

            PlanDIntervention.Contenu contenu = new PlanDIntervention.Contenu(JOUR, null, List.of(actif(CLE, "O")));
            TypeDePlan autre = new TypeDePlan(new IdentifiantValeur(UUID.randomUUID()), "PI", true,
                    new TypeDePlan.Caracteres(false, false, Optional.empty()));
            assertThatThrownBy(() -> PlanDIntervention.ouvrir(entete(), autre, contenu, auteur()))
                    .hasMessageContaining("n'est pas celui du plan");
            assertThatThrownBy(() -> PlanDIntervention.ouvrir(entete(), type(false, false, false), contenu, auteur()))
                    .hasMessageContaining("désactivé");
            PlanDIntervention.Contenu avecPartenaire = new PlanDIntervention.Contenu(JOUR, null,
                    List.of(element(CLE, "O", List.of(PARTENAIRE), suivi(EtatDeLElement.ACTIF, null, null))));
            assertThatThrownBy(() -> PlanDIntervention.ouvrir(entete(), type(true, false, false), avecPartenaire,
                    auteur())).hasMessageContaining("partenaire");
            assertThatThrownBy(() -> PlanDIntervention.reconstituer(entete(), List.of()))
                    .hasMessageContaining("au moins une version");
        }

        @Test
        @DisplayName("réviser ajoute une version complète, motivée, sans rien retirer ni reculer dans le temps")
        void revision() {
            PlanDIntervention plan = ouvert();
            TypeDePlan type = type(true, false, false);
            ElementDuPlan atteint = element(CLE, "Cicatrisation", List.of(INFIRMIERE),
                    suivi(EtatDeLElement.ATTEINT, "Plaie refermée le 20 mars", null));

            VersionDuPlan deuxieme = plan.reviser(type, 1, new PlanDIntervention.Contenu(JOUR.plusDays(20),
                    "Réévaluation", List.of(atteint, actif(AUTRE_CLE, "Prévenir les chutes"))), auteur());

            assertThat(deuxieme.numero()).isEqualTo(2);
            assertThat(plan.versions()).hasSize(2);
            assertThat(plan.derniere()).isEqualTo(deuxieme);
            assertThat(plan.version(1).elements()).singleElement().extracting(ElementDuPlan::etat)
                    .isEqualTo(EtatDeLElement.ACTIF);
        }

        @Test
        @DisplayName("une révision préparée sur une version dépassée est refusée plutôt que d'écraser l'autre")
        void versionDepassee() {
            PlanDIntervention plan = ouvert();
            PlanDIntervention.Contenu contenu = new PlanDIntervention.Contenu(JOUR, "Motif",
                    List.of(actif(CLE, "Autre objectif")));
            plan.reviser(type(true, false, false), 1, contenu, auteur());
            assertThatThrownBy(() -> plan.reviser(type(true, false, false), 1, contenu, auteur()))
                    .hasMessageContaining("Une autre version (2)");
        }

        @Test
        @DisplayName("un élément ne se retire pas, la date ne recule pas, une version identique n'est pas ajoutée")
        void continuite() {
            PlanDIntervention plan = ouvert();
            TypeDePlan type = type(true, false, false);
            assertThatThrownBy(() -> plan.reviser(type, 1, new PlanDIntervention.Contenu(JOUR, "Motif",
                    List.of(actif(AUTRE_CLE, "Autre"))), auteur())).hasMessageContaining("ne se retire pas");
            assertThatThrownBy(() -> plan.reviser(type, 1, new PlanDIntervention.Contenu(JOUR.minusDays(1), "Motif",
                    List.of(actif(CLE, "Cicatrisation"))), auteur())).hasMessageContaining("au plus tôt le 2027-03-01");
            assertThatThrownBy(() -> plan.reviser(type, 1, new PlanDIntervention.Contenu(JOUR, "Motif",
                    List.of(actif(CLE, "Cicatrisation"))), auteur())).hasMessageContaining("Rien ne change");
            assertThatThrownBy(() -> plan.reviser(type(true, true, false), 1, new PlanDIntervention.Contenu(JOUR,
                    "Motif", List.of(element(CLE, "Cicatrisation", List.of(), suivi(EtatDeLElement.ACTIF, null, null)))),
                    auteur())).hasMessageContaining("interdisciplinaire");
            assertThat(plan.reviser(type, 1, new PlanDIntervention.Contenu(JOUR.plusDays(1), "Report",
                    List.of(actif(CLE, "Cicatrisation"))), auteur()).numero()).isEqualTo(2);
            assertThat(plan.versions()).hasSize(2);
        }
    }

    @Nested
    @DisplayName("Évolution dans le temps (critère 4.11)")
    class Evolution {

        private PlanDIntervention plan;

        private void troisVersions() {
            plan = ouvert();
            TypeDePlan type = type(true, false, false);
            plan.reviser(type, 1, new PlanDIntervention.Contenu(JOUR.plusDays(10), "Ajout d'un objectif",
                    List.of(actif(CLE, "Cicatrisation complète"), actif(AUTRE_CLE, "Prévenir les chutes"))), auteur());
            plan.reviser(type, 2, new PlanDIntervention.Contenu(JOUR.plusDays(30), "Bilan",
                    List.of(element(CLE, "Cicatrisation complète", List.of(INFIRMIERE),
                                    suivi(EtatDeLElement.ATTEINT, "Refermée", null)),
                            element(AUTRE_CLE, "Prévenir les chutes", List.of(INFIRMIERE),
                                    suivi(EtatDeLElement.CESSE, null, "Hébergement")))), auteur());
        }

        @Test
        @DisplayName("la version en vigueur est la plus récente dont la date est arrivée; les autres sont à venir ou remplacées")
        void situation() {
            troisVersions();
            LocalDate entreDeuxEtTrois = JOUR.plusDays(15);
            assertThat(plan.enVigueurAu(entreDeuxEtTrois)).get().extracting(VersionDuPlan::numero).isEqualTo(2);
            assertThat(plan.enVigueurAu(JOUR.minusDays(1))).isEmpty();
            assertThat(plan.situation(plan.version(1), entreDeuxEtTrois)).isEqualTo(SituationDeLaVersion.REMPLACEE);
            assertThat(plan.situation(plan.version(2), entreDeuxEtTrois)).isEqualTo(SituationDeLaVersion.EN_VIGUEUR);
            assertThat(plan.situation(plan.version(3), entreDeuxEtTrois)).isEqualTo(SituationDeLaVersion.A_VENIR);
            assertThatThrownBy(() -> plan.version(4)).isInstanceOf(RessourceIntrouvable.class);
        }

        @Test
        @DisplayName("ADR-0179 : on remet la version désignée, sinon celle en vigueur, sinon la plus récente")
        void versionARemettre() {
            troisVersions();
            LocalDate entreDeuxEtTrois = JOUR.plusDays(15);
            assertThat(plan.versionARemettre(Optional.empty(), entreDeuxEtTrois).numero()).isEqualTo(2);
            assertThat(plan.versionARemettre(Optional.of(1), entreDeuxEtTrois).numero()).isEqualTo(1);
            assertThat(plan.versionARemettre(Optional.empty(), JOUR.minusDays(1)).numero()).isEqualTo(3);
            assertThatThrownBy(() -> plan.versionARemettre(Optional.of(9), entreDeuxEtTrois))
                    .isInstanceOf(RessourceIntrouvable.class);
        }

        @Test
        @DisplayName("comparer deux versions dit ce qui est ajouté, modifié, atteint ou cessé, en mots")
        void comparaison() {
            troisVersions();
            ComparaisonDeVersions unADeux = plan.comparer(1, 2);
            assertThat(unADeux.changements()).extracting(ComparaisonDeVersions.Changement::nature)
                    .containsExactly(ComparaisonDeVersions.Nature.MODIFIE, ComparaisonDeVersions.Nature.AJOUTE);
            assertThat(unADeux.changements().getFirst().ecarts()).singleElement()
                    .isEqualTo(new EcartDeChamp(EcartDeChamp.OBJECTIF, "Cicatrisation", "Cicatrisation complète"));
            assertThat(unADeux.changements().get(1).ecarts()).isEmpty();
            assertThat(unADeux.dateDEntreeEnVigueurChangee()).isTrue();
            assertThat(unADeux.estSansChangement()).isFalse();

            ComparaisonDeVersions deuxATrois = plan.comparer(2, 3);
            assertThat(deuxATrois.changements()).extracting(ComparaisonDeVersions.Changement::nature)
                    .containsExactly(ComparaisonDeVersions.Nature.ATTEINT, ComparaisonDeVersions.Nature.CESSE);
            assertThat(deuxATrois.compte(ComparaisonDeVersions.Nature.CESSE)).isOne();
            assertThat(deuxATrois.compte(ComparaisonDeVersions.Nature.AJOUTE)).isZero();
            assertThat(ComparaisonDeVersions.Nature.CESSE.enClair()).isEqualTo("Cessé");
            assertThat(ComparaisonDeVersions.Nature.ATTEINT.enClair()).isEqualTo("Atteint");

            assertThatThrownBy(() -> plan.comparer(2, 2)).hasMessageContaining("plus récente");
            assertThatThrownBy(() -> plan.comparer(3, 1)).hasMessageContaining("plus récente");
        }

        @Test
        @DisplayName("un élément cessé puis repris est « modifié », non « ajouté »")
        void reprise() {
            troisVersions();
            plan.reviser(type(true, false, false), 3, new PlanDIntervention.Contenu(JOUR.plusDays(30), "Retour à domicile",
                    List.of(element(CLE, "Cicatrisation complète", List.of(INFIRMIERE),
                                    suivi(EtatDeLElement.ATTEINT, "Refermée", null)),
                            actif(AUTRE_CLE, "Prévenir les chutes"))), auteur());
            ComparaisonDeVersions comparaison = plan.comparer(3, 4);
            assertThat(comparaison.changements()).singleElement().satisfies(changement -> {
                assertThat(changement.nature()).isEqualTo(ComparaisonDeVersions.Nature.MODIFIE);
                assertThat(changement.element()).isEqualTo(AUTRE_CLE);
                assertThat(changement.objectif()).isEqualTo("Prévenir les chutes");
            });
            assertThat(comparaison.dateDEntreeEnVigueurChangee()).isFalse();
        }

        @Test
        @DisplayName("chaque version dit ce qu'elle a apporté; la première ajoute tout")
        void apports() {
            troisVersions();
            assertThat(plan.changementsApportesPar(plan.version(1))).singleElement()
                    .extracting(ComparaisonDeVersions.Changement::nature).isEqualTo(ComparaisonDeVersions.Nature.AJOUTE);
            assertThat(plan.changementsApportesPar(plan.version(3))).hasSize(2);
            PlanDIntervention relu = PlanDIntervention.reconstituer(plan.entete(), plan.versions().reversed());
            assertThat(relu.premiere().numero()).isOne();
            assertThat(relu.identifiant()).isEqualTo(plan.identifiant());
        }
    }
}
