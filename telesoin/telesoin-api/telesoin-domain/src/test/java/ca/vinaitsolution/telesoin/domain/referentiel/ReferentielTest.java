package ca.vinaitsolution.telesoin.domain.referentiel;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.ChampDeConfiguration;
import ca.vinaitsolution.telesoin.domain.plateforme.ConfigurationInvalide;
import ca.vinaitsolution.telesoin.domain.plateforme.DescripteurDeModule;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Supplier;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

@DisplayName("Référentiels (DYN-03, FONC-T03, FONC-T04)")
class ReferentielTest {

    private static final IdentifiantEtablissement GIM = new IdentifiantEtablissement("SQ-GIM");

    private static final TypeDeReferentiel ETAT_VISITE = TypeDeReferentiel.declarer("etat-de-visite", "sad")
            .attribut(ChampDeConfiguration.booleen("compteCommeRealisee", false))
            .valeurs(SemenceDeValeur.de("PLANIFIEE", "Planifiée"),
                    SemenceDeValeur.de("REALISEE", "Réalisée").avec("compteCommeRealisee", "true"));
    private static final TypeDeReferentiel CATEGORIE = TypeDeReferentiel.declarer("categorie", "sad")
            .valeurs(SemenceDeValeur.de("SOINS", "Soins"), SemenceDeValeur.de("AIDE", "Aide"));
    private static final TypeDeReferentiel SOUS_CATEGORIE = TypeDeReferentiel.declarer("sous-categorie", "sad")
            .sous("categorie")
            .valeurs(SemenceDeValeur.de("PANSEMENT", "Pansement").sous("SOINS"),
                    SemenceDeValeur.de("REPAS", "Repas").sous("AIDE"));

    private final AtomicLong compteur = new AtomicLong();
    private final Supplier<UUID> identifiants = () -> new UUID(1, compteur.incrementAndGet());

    private Referentiel etats() {
        return Referentiel.semer(ETAT_VISITE, GIM, identifiants, Optional.empty());
    }

    private static SaisieDeValeur saisie(String code, String libelle) {
        return new SaisieDeValeur(code, Libelles.francais(libelle), Map.of(), null, null);
    }

    private IdentifiantValeur nouvelId() {
        return new IdentifiantValeur(identifiants.get());
    }

    @Nested
    @DisplayName("semence")
    class Semence {

        @Test
        @DisplayName("reprend les valeurs déclarées, dans l'ordre, actives, attributs complétés par défaut")
        void semer() {
            Referentiel referentiel = etats();

            assertThat(referentiel.valeurs()).extracting(ValeurDeReferentiel::code).containsExactly("PLANIFIEE", "REALISEE");
            assertThat(referentiel.valeurs()).allMatch(ValeurDeReferentiel::active);
            assertThat(referentiel.parCode("PLANIFIEE").orElseThrow().attributVrai("compteCommeRealisee")).isFalse();
            assertThat(referentiel.parCode("REALISEE").orElseThrow().attributVrai("compteCommeRealisee")).isTrue();
            assertThat(referentiel.type()).isEqualTo(ETAT_VISITE);
            assertThat(referentiel.etablissement()).isEqualTo(GIM);
        }

        @Test
        @DisplayName("rattache les valeurs d'une liste dépendante à leur parent, déjà semé")
        void dependante() {
            Referentiel categories = Referentiel.semer(CATEGORIE, GIM, identifiants, Optional.empty());
            Referentiel sous = Referentiel.semer(SOUS_CATEGORIE, GIM, identifiants, Optional.of(categories));

            IdentifiantValeur soins = categories.parCode("SOINS").orElseThrow().id();
            assertThat(sous.parCode("PANSEMENT").orElseThrow().parentEventuel()).contains(soins);
            assertThat(sous.proposees(Optional.of(soins))).extracting(ValeurDeReferentiel::code).containsExactly("PANSEMENT");
            assertThatThrownBy(() -> Referentiel.semer(SOUS_CATEGORIE, GIM, identifiants, Optional.empty()))
                    .isInstanceOf(ReferentielInvalide.class).hasMessageContaining("Parent « SOINS » introuvable");
        }
    }

    @Nested
    @DisplayName("complément de la semence (US-564)")
    class ComplementDeLaSemence {

        private final TypeDeReferentiel etatsEnrichis = TypeDeReferentiel.declarer("etat-de-visite", "sad")
                .attribut(ChampDeConfiguration.booleen("compteCommeRealisee", false))
                .valeurs(SemenceDeValeur.de("PLANIFIEE", "Planifiée"), SemenceDeValeur.de("REALISEE", "Réalisée"),
                        SemenceDeValeur.de("ANNULEE", "Annulée"));

        private Referentiel semeParUneVersionPrecedente() {
            return Referentiel.de(etatsEnrichis, GIM, etats().valeurs());
        }

        @Test
        @DisplayName("ajoute en fin de liste la valeur de départ qu'une version a ajoutée, sans toucher aux autres")
        void ajouteLaValeurManquante() {
            Referentiel existant = semeParUneVersionPrecedente();

            Referentiel complete = existant.completerLaSemence(identifiants, Optional.empty());

            assertThat(existant.manqueDeSemence()).isTrue();
            assertThat(complete.manqueDeSemence()).isFalse();
            assertThat(complete.valeurs()).extracting(ValeurDeReferentiel::code)
                    .containsExactly("PLANIFIEE", "REALISEE", "ANNULEE");
            assertThat(complete.parCode("PLANIFIEE")).isEqualTo(existant.parCode("PLANIFIEE"));
            assertThat(complete.parCode("ANNULEE").orElseThrow().active()).isTrue();
        }

        @Test
        @DisplayName("ne recrée pas une valeur de départ que l'établissement a désactivée")
        void respecteLaDesactivation() {
            Referentiel semee = Referentiel.semer(etatsEnrichis, GIM, identifiants, Optional.empty());
            Referentiel sansAnnulee = semee.desactiver(semee.parCode("ANNULEE").orElseThrow().id());

            assertThat(sansAnnulee.manqueDeSemence()).isFalse();
            assertThat(sansAnnulee.completerLaSemence(identifiants, Optional.empty()).valeurs())
                    .isEqualTo(sansAnnulee.valeurs());
        }

        @Test
        @DisplayName("laisse en attente la valeur dont le parent manque, ajoute celle dont le parent existe")
        void parentManquant() {
            Referentiel soinsSeulement = Referentiel.de(CATEGORIE, GIM, List.of()).ajouter(nouvelId(),
                    saisie("SOINS", "Soins"), Optional.empty());
            Referentiel sousVide = Referentiel.de(SOUS_CATEGORIE, GIM, List.of());

            Referentiel complete = sousVide.completerLaSemence(identifiants, Optional.of(soinsSeulement));

            assertThat(complete.valeurs()).extracting(ValeurDeReferentiel::code).containsExactly("PANSEMENT");
            assertThat(complete.manqueDeSemence()).isTrue();
            assertThat(sousVide.completerLaSemence(identifiants, Optional.empty()).valeurs()).isEmpty();
        }
    }

    @Nested
    @DisplayName("administration")
    class Administration {

        @Test
        @DisplayName("ajoute en fin de liste; refuse un code déjà pris")
        void ajouter() {
            IdentifiantValeur id = nouvelId();
            Referentiel referentiel = etats().ajouter(id, new SaisieDeValeur("CONJOINTE",
                    new Libelles("Visite conjointe", "Joint visit"), Map.of("compteCommeRealisee", "true"), null, "ICLSC-7"),
                    Optional.empty());

            ValeurDeReferentiel ajoutee = referentiel.valeur(id);
            assertThat(ajoutee.ordre()).isEqualTo(2);
            assertThat(ajoutee.libelles().dans("en-CA")).isEqualTo("Joint visit");
            assertThat(ajoutee.attribut("compteCommeRealisee")).contains("true");
            assertThat(ajoutee.codeExterne()).isEqualTo("ICLSC-7");
            assertThatThrownBy(() -> referentiel.ajouter(nouvelId(), saisie("CONJOINTE", "Autre"), Optional.empty()))
                    .isInstanceOf(ReferentielInvalide.class).hasMessageContaining("existe déjà");
        }

        @Test
        @DisplayName("refuse un attribut hors schéma : c'est le code qui déclare ce qu'il lit")
        void attributHorsSchema() {
            assertThatThrownBy(() -> etats().ajouter(nouvelId(), new SaisieDeValeur("X", Libelles.francais("X"),
                    Map.of("couleur", "rouge"), null, null), Optional.empty()))
                    .isInstanceOf(ConfigurationInvalide.class);
        }

        @Test
        @DisplayName("renomme et change ses attributs, jamais son code")
        void modifier() {
            Referentiel referentiel = etats();
            IdentifiantValeur planifiee = referentiel.parCode("PLANIFIEE").orElseThrow().id();

            Referentiel modifie = referentiel.modifier(planifiee, new SaisieDeValeur(null,
                    Libelles.francais("Prévue"), Map.of("compteCommeRealisee", "false"), null, null), Optional.empty());
            assertThat(modifie.valeur(planifiee).libelles().francais()).isEqualTo("Prévue");
            assertThat(modifie.valeur(planifiee).code()).isEqualTo("PLANIFIEE");
            assertThat(referentiel.modifier(planifiee, saisie("PLANIFIEE", "Même code"), Optional.empty())
                    .valeur(planifiee).libelles().francais()).isEqualTo("Même code");
            assertThatThrownBy(() -> referentiel.modifier(planifiee, saisie("AUTRE", "x"), Optional.empty()))
                    .hasMessageContaining("ne change pas");
        }

        @Test
        @DisplayName("désactive sans retirer : la valeur se résout encore, elle ne se propose plus; puis se réactive")
        void desactiver() {
            Referentiel referentiel = etats();
            IdentifiantValeur realisee = referentiel.parCode("REALISEE").orElseThrow().id();

            Referentiel desactive = referentiel.desactiver(realisee);
            assertThat(desactive.valeurs()).hasSize(2);
            assertThat(desactive.valeur(realisee).active()).isFalse();
            assertThat(desactive.proposees(Optional.empty())).extracting(ValeurDeReferentiel::code).containsExactly("PLANIFIEE");
            assertThat(desactive.reactiver(realisee).proposees(Optional.empty())).hasSize(2);
        }

        @Test
        @DisplayName("déplace une valeur et renumérote sans trou; borne le rang")
        void deplacer() {
            Referentiel referentiel = etats().ajouter(nouvelId(), saisie("ANNULEE", "Annulée"), Optional.empty());
            IdentifiantValeur annulee = referentiel.parCode("ANNULEE").orElseThrow().id();

            assertThat(referentiel.deplacer(annulee, 0).valeurs()).extracting(ValeurDeReferentiel::code)
                    .containsExactly("ANNULEE", "PLANIFIEE", "REALISEE");
            assertThat(referentiel.deplacer(annulee, 0).valeurs()).extracting(ValeurDeReferentiel::ordre)
                    .containsExactly(0, 1, 2);
            assertThat(referentiel.deplacer(annulee, -5).valeurs().getFirst().code()).isEqualTo("ANNULEE");
            assertThat(referentiel.deplacer(referentiel.parCode("PLANIFIEE").orElseThrow().id(), 99).valeurs()
                    .getLast().code()).isEqualTo("PLANIFIEE");
        }

        @Test
        @DisplayName("une valeur inconnue est introuvable")
        void introuvable() {
            assertThatThrownBy(() -> etats().desactiver(nouvelId())).isInstanceOf(RessourceIntrouvable.class);
        }
    }

    @Nested
    @DisplayName("listes dépendantes")
    class Dependantes {

        @Test
        @DisplayName("exigent un parent existant; une liste simple en refuse un")
        void parents() {
            Referentiel categories = Referentiel.semer(CATEGORIE, GIM, identifiants, Optional.empty());
            Referentiel sous = Referentiel.semer(SOUS_CATEGORIE, GIM, identifiants, Optional.of(categories));
            IdentifiantValeur aide = categories.parCode("AIDE").orElseThrow().id();

            Referentiel complete = sous.ajouter(nouvelId(), new SaisieDeValeur("COURSES", Libelles.francais("Courses"),
                    Map.of(), aide, null), Optional.of(categories));
            assertThat(complete.proposees(Optional.of(aide))).extracting(ValeurDeReferentiel::code)
                    .containsExactly("REPAS", "COURSES");

            assertThatThrownBy(() -> sous.ajouter(nouvelId(), saisie("SANS", "Sans parent"), Optional.of(categories)))
                    .hasMessageContaining("relève d'une valeur de « categorie »");
            assertThatThrownBy(() -> sous.ajouter(nouvelId(), new SaisieDeValeur("X", Libelles.francais("X"), Map.of(),
                    aide, null), Optional.empty()))
                    .hasMessageContaining("Référentiel parent « categorie » absent");
            assertThatThrownBy(() -> sous.ajouter(nouvelId(), new SaisieDeValeur("X", Libelles.francais("X"), Map.of(),
                    nouvelId(), null), Optional.of(categories)))
                    .isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> categories.ajouter(nouvelId(), new SaisieDeValeur("X", Libelles.francais("X"),
                    Map.of(), aide, null), Optional.empty()))
                    .hasMessageContaining("n'est pas une liste dépendante");
        }
    }

    @Nested
    @DisplayName("valeurs et libellés")
    class Valeurs {

        @Test
        @DisplayName("le français est obligatoire, l'anglais retombe sur le français; libellés bornés")
        void libelles() {
            assertThat(new Libelles(" Visite ", " ").dans("en")).isEqualTo("Visite");
            assertThat(new Libelles("Visite", "Visit").dans("en-CA")).isEqualTo("Visit");
            assertThat(new Libelles("Visite", "Visit").dans("fr")).isEqualTo("Visite");
            assertThat(new Libelles("Visite", "Visit").dans(null)).isEqualTo("Visite");
            assertThatThrownBy(() -> new Libelles(" ", "Visit")).hasMessageContaining("français est obligatoire");
            assertThatThrownBy(() -> Libelles.francais("x".repeat(121))).hasMessageContaining("120");
        }

        @Test
        @DisplayName("code en majuscules, ordre positif, code externe borné, identité complète")
        void invariants() {
            IdentifiantValeur id = nouvelId();
            Libelles libelles = Libelles.francais("V");
            assertThatThrownBy(() -> new ValeurDeReferentiel(id, GIM, "t", "minuscule", libelles, 0, true, null, null, null))
                    .hasMessageContaining("Code de valeur invalide");
            assertThatThrownBy(() -> new ValeurDeReferentiel(id, GIM, "t", null, libelles, 0, true, null, null, null))
                    .isInstanceOf(ReferentielInvalide.class);
            assertThatThrownBy(() -> new ValeurDeReferentiel(id, GIM, "t", "A", libelles, -1, true, null, null, null))
                    .hasMessageContaining("positif");
            assertThatThrownBy(() -> new ValeurDeReferentiel(id, GIM, "t", "A", libelles, 0, true, null, null, "x".repeat(61)))
                    .hasMessageContaining("60");
            assertThatThrownBy(() -> new ValeurDeReferentiel(null, GIM, "t", "A", libelles, 0, true, null, null, null))
                    .isInstanceOf(ReferentielInvalide.class);
            assertThatThrownBy(() -> new ValeurDeReferentiel(id, null, "t", "A", libelles, 0, true, null, null, null))
                    .isInstanceOf(ReferentielInvalide.class);
            assertThatThrownBy(() -> new ValeurDeReferentiel(id, GIM, null, "A", libelles, 0, true, null, null, null))
                    .isInstanceOf(ReferentielInvalide.class);
            assertThatThrownBy(() -> new ValeurDeReferentiel(id, GIM, "t", "A", null, 0, true, null, null, null))
                    .isInstanceOf(ReferentielInvalide.class);
            assertThatThrownBy(() -> new IdentifiantValeur(null)).isInstanceOf(ReferentielInvalide.class);
            ValeurDeReferentiel valeur = new ValeurDeReferentiel(id, GIM, "t", "A", libelles, 0, true, null, null, " ");
            assertThat(valeur.codeExterne()).isNull();
            assertThat(valeur.attributs()).isEmpty();
            assertThat(valeur.attribut("x")).isEmpty();
            assertThat(valeur.avecCodeExterne(" SNOMED-1 ").codeExterne()).isEqualTo("SNOMED-1");
        }
    }

    @Nested
    @DisplayName("déclarations")
    class Declarations {

        private final CatalogueDesModules modules = CatalogueDesModules.constituer(List.of(
                DescripteurDeModule.declarer("sad", "1", Set.of(), Set.of("sad"), false)
                        .avecReferentiels("etat-de-visite", "categorie", "sous-categorie")));

        @Test
        @DisplayName("le catalogue rend les types des modules offerts, parents d'abord")
        void catalogue() {
            CatalogueDesReferentiels catalogue = CatalogueDesReferentiels.constituer(modules,
                    List.of(ETAT_VISITE, CATEGORIE, SOUS_CATEGORIE));

            assertThat(catalogue.types(module -> true)).extracting(TypeDeReferentiel::cle)
                    .containsExactly("etat-de-visite", "categorie", "sous-categorie");
            assertThat(catalogue.types(module -> false)).isEmpty();
            assertThat(catalogue.type("categorie")).isEqualTo(CATEGORIE);
            assertThatThrownBy(() -> catalogue.type("inconnu")).isInstanceOf(RessourceIntrouvable.class);
        }

        @Test
        @DisplayName("refuse : module inconnu, type non annoncé, annoncé sans définition, doublon, parent déclaré après, semence orpheline")
        void incoherences() {
            assertThatThrownBy(() -> CatalogueDesReferentiels.constituer(modules,
                    List.of(TypeDeReferentiel.declarer("etat-de-visite", "inconnu"))))
                    .hasMessageContaining("module inconnu");
            assertThatThrownBy(() -> CatalogueDesReferentiels.constituer(modules,
                    List.of(ETAT_VISITE, CATEGORIE, SOUS_CATEGORIE, TypeDeReferentiel.declarer("autre", "sad"))))
                    .hasMessageContaining("n'annonce pas");
            assertThatThrownBy(() -> CatalogueDesReferentiels.constituer(modules, List.of(ETAT_VISITE, CATEGORIE)))
                    .hasMessageContaining("sans le définir");
            assertThatThrownBy(() -> CatalogueDesReferentiels.constituer(modules,
                    List.of(ETAT_VISITE, ETAT_VISITE, CATEGORIE, SOUS_CATEGORIE)))
                    .hasMessageContaining("deux fois");
            assertThatThrownBy(() -> CatalogueDesReferentiels.constituer(modules,
                    List.of(ETAT_VISITE, SOUS_CATEGORIE, CATEGORIE)))
                    .hasMessageContaining("déclaré avant lui");
            TypeDeReferentiel orpheline = TypeDeReferentiel.declarer("sous-categorie", "sad").sous("categorie")
                    .valeurs(SemenceDeValeur.de("X", "X").sous("INCONNU"));
            assertThatThrownBy(() -> CatalogueDesReferentiels.constituer(modules,
                    List.of(ETAT_VISITE, CATEGORIE, orpheline)))
                    .hasMessageContaining("parent inconnu « INCONNU »");
        }

        @Test
        @DisplayName("un type a une clé lisible, un module, un parent autre que lui, une semence cohérente")
        void type() {
            assertThatThrownBy(() -> TypeDeReferentiel.declarer("Type Invalide", "sad")).hasMessageContaining("Clé");
            assertThatThrownBy(() -> TypeDeReferentiel.declarer(null, "sad")).isInstanceOf(ReferentielInvalide.class);
            assertThatThrownBy(() -> TypeDeReferentiel.declarer("a".repeat(61), "sad")).isInstanceOf(ReferentielInvalide.class);
            assertThatThrownBy(() -> new TypeDeReferentiel("t", null, null, null, null)).hasMessageContaining("module");
            assertThatThrownBy(() -> TypeDeReferentiel.declarer("t", "sad").sous("t")).hasMessageContaining("lui-même");
            assertThatThrownBy(() -> TypeDeReferentiel.declarer("t", "sad")
                    .valeurs(SemenceDeValeur.de("A", "A"), SemenceDeValeur.de("A", "B"))).hasMessageContaining("répète");
            assertThatThrownBy(() -> TypeDeReferentiel.declarer("t", "sad").valeurs(SemenceDeValeur.de("A", "A").sous("P")))
                    .hasMessageContaining("ne relève d'aucun parent");
            assertThatThrownBy(() -> TypeDeReferentiel.declarer("t", "sad").sous("p").valeurs(SemenceDeValeur.de("A", "A")))
                    .hasMessageContaining("relève d'un parent");
            assertThatThrownBy(() -> TypeDeReferentiel.declarer("t", "sad").valeurs(SemenceDeValeur.de("A", "A").avec("x", "1")))
                    .isInstanceOf(ConfigurationInvalide.class);
            assertThatThrownBy(() -> new SemenceDeValeur("A", null, null, null)).hasMessageContaining("libellés");
            assertThat(new SemenceDeValeur("A", Libelles.francais("A"), null, null).attributs()).isEmpty();
            assertThat(SemenceDeValeur.de("A", "Un").enAnglais("One").libelles().anglais()).isEqualTo("One");
            assertThatThrownBy(() -> Referentiel.de(null, GIM, List.of())).isInstanceOf(ReferentielInvalide.class);
            assertThatThrownBy(() -> Referentiel.de(CATEGORIE, null, List.of())).isInstanceOf(ReferentielInvalide.class);
            assertThat(Referentiel.de(CATEGORIE, GIM, null).valeurs()).isEmpty();
            TypeDeReferentiel nu = new TypeDeReferentiel("t", new ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule("sad"),
                    null, null, null);
            assertThat(nu.attributs().champs()).isEmpty();
            assertThat(nu.semence()).isEmpty();
            assertThat(nu.parent()).isEmpty();
            assertThat(new SaisieDeValeur("A", Libelles.francais("A"), null, null, null).attributs()).isEmpty();
        }
    }
}
