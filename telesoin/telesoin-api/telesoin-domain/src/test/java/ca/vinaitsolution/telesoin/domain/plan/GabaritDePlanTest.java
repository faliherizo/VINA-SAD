package ca.vinaitsolution.telesoin.domain.plan;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.SignatureDeVersion;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.Libelles;
import java.time.Instant;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.IntStream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Gabarits de plan administrables par type (critère 4.2 du Devis, point ambigu 4.2, ADR-0142) : ce qu'un gabarit
 * admet à l'import, ce qu'il exige d'une version de plan, et comment les inscriptions en registre se conservent
 * d'une version à l'autre.
 */
@DisplayName("Gabarits de plan (critère 4.2, ADR-0142)")
class GabaritDePlanTest {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final IdentifiantEtablissement AILLEURS = new IdentifiantEtablissement("autre-etablissement");
    private static final IdentifiantValeur PTI = new IdentifiantValeur(UUID.randomUUID());
    private static final LocalDate JOUR = LocalDate.of(2027, 3, 1);
    private static final Instant INSTANT = Instant.parse("2027-03-01T15:00:00Z");
    private static final SignatureDeVersion SIGNATURE = new SignatureDeVersion("pilote", INSTANT);
    private static final EntreeDeRegistre.Visa VISA = new EntreeDeRegistre.Visa(JOUR, "JT");

    private static Libelles nom(String francais) {
        return new Libelles(francais, francais + " (en)");
    }

    private static ChampDuGabarit texte(String code, boolean obligatoire) {
        return new ChampDuGabarit(code, nom(code), NatureDeChamp.TEXTE, obligatoire);
    }

    private static SectionDuGabarit constats() {
        return new SectionDuGabarit("constats", nom("Constats d'évaluation"), NatureDeSection.REGISTRE, true,
                List.of(texte("probleme", true), new ChampDuGabarit("heure", nom("Heure"), NatureDeChamp.HEURE, false),
                        texte("services", false)),
                Optional.of(nom("Résolu / satisfait")));
    }

    private static SectionDuGabarit directives() {
        return new SectionDuGabarit("directives", nom("Directives infirmières"), NatureDeSection.REGISTRE, false,
                List.of(texte("directive", true)), Optional.of(nom("Cessée")));
    }

    private static SectionDuGabarit notes() {
        return new SectionDuGabarit("notes", nom("Notes"), NatureDeSection.REGISTRE, false,
                List.of(texte("note", true)), Optional.empty());
    }

    private static SectionDuGabarit elements(boolean obligatoire, ChampDuGabarit... champs) {
        return new SectionDuGabarit("elements", nom("Besoins et objectifs"), NatureDeSection.ELEMENTS, obligatoire,
                List.of(champs), null);
    }

    private static GabaritDePlan gabarit(SectionDuGabarit... sections) {
        return GabaritDePlan.definir(UUID.randomUUID(), ICI, "pti",
                new GabaritDePlan.Definition(new GabaritDePlan.Presentation(nom("PTI"), Optional.of("OIIQ"), true),
                        List.of(sections)), Optional.empty(), SIGNATURE);
    }

    private static GabaritDePlan pti() {
        return gabarit(constats(), directives(), notes());
    }

    private static GabaritDePlan pii() {
        return gabarit(elements(true, texte("problematique", true), texte("responsables", true),
                new ChampDuGabarit("echeance", nom("Échéance"), NatureDeChamp.DATE, true),
                texte("resultat-attendu", true)));
    }

    private static EntreeDeRegistre inscription(UUID cle, String section, int numero, Map<String, String> valeurs) {
        return new EntreeDeRegistre(cle, section, numero, VISA, valeurs, Optional.empty());
    }

    private static EntreeDeRegistre constat(UUID cle, int numero) {
        return inscription(cle, "constats", numero, Map.of("probleme", "Plaie au talon " + numero));
    }

    private static TypeDePlan type() {
        return new TypeDePlan(PTI, "PTI", true, new TypeDePlan.Caracteres(false, false, Optional.empty()));
    }

    private static PlanDIntervention.EnteteDuPlan entete() {
        return new PlanDIntervention.EnteteDuPlan(UUID.randomUUID(), ICI, new IdentifiantUsager(UUID.randomUUID()),
                new PlanDIntervention.Designation(PTI, "PTI de M. Gagnon", Optional.empty()));
    }

    private static PlanDIntervention.Auteur auteur() {
        return new PlanDIntervention.Auteur("inf.tremblay", INSTANT);
    }

    private static PlanDIntervention.Contenu contenu(List<ElementDuPlan> elements, List<EntreeDeRegistre> entrees) {
        return new PlanDIntervention.Contenu(JOUR, null, elements, entrees);
    }

    private static VersionDuPlan version(List<ElementDuPlan> elements, List<EntreeDeRegistre> entrees) {
        return new VersionDuPlan(1, new VersionDuPlan.Enregistrement(JOUR, "inf", INSTANT), Optional.empty(), elements,
                new RegistresDeLaVersion(Optional.of(new ReferenceDeGabarit("pti", 1)), entrees));
    }

    private static ElementDuPlan element(List<Responsable> responsables, LocalDate echeance, String attendu) {
        return new ElementDuPlan(UUID.randomUUID(), new ElementDuPlan.Intention("Isolement", Optional.empty(),
                "Sortir deux fois par semaine", "Accompagnement"), responsables,
                new ElementDuPlan.Suivi(Optional.ofNullable(echeance),
                        new ElementDuPlan.Resultats(Optional.ofNullable(attendu), Optional.empty()),
                        EtatDeLElement.ACTIF, Optional.empty()));
    }

    private static ElementDuPlan complet() {
        return element(List.of(Responsable.intervenant("inf", "Julie Tremblay")), JOUR, "Deux sorties");
    }

    @Nested
    @DisplayName("Champs, codes et natures")
    class Champs {

        @Test
        @DisplayName("une date et une heure s'écrivent au format ISO; un texte admet tout")
        void natures() {
            assertThat(NatureDeChamp.TEXTE.admet("n'importe quoi")).isTrue();
            assertThat(NatureDeChamp.DATE.admet("2027-03-01")).isTrue();
            assertThat(NatureDeChamp.DATE.admet("1er mars")).isFalse();
            assertThat(NatureDeChamp.HEURE.admet("14:30")).isTrue();
            assertThat(NatureDeChamp.HEURE.admet("14 h 30")).isFalse();
            assertThat(NatureDeChamp.DATE.enClair()).isEqualTo("date (AAAA-MM-JJ)");
        }

        @Test
        @DisplayName("un code tient en minuscules, chiffres et traits d'union")
        void codes() {
            assertThat(CodeDeGabarit.exiger("constats-2")).isEqualTo("constats-2");
            assertThatThrownBy(() -> CodeDeGabarit.exiger(null)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> CodeDeGabarit.exiger("Constats")).hasMessageContaining("« Constats »");
            assertThatThrownBy(() -> new ReferenceDeGabarit("pti", 0)).hasMessageContaining("à partir de 1");
        }

        @Test
        @DisplayName("un champ porte ses libellés et sa nature")
        void champ() {
            assertThat(texte("probleme", true).libelle()).isEqualTo("probleme");
            assertThatThrownBy(() -> new ChampDuGabarit("a", null, NatureDeChamp.TEXTE, true))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ChampDuGabarit("a", nom("A"), null, true))
                    .hasMessage("Un champ de gabarit porte ses libellés et sa nature.");
        }
    }

    @Nested
    @DisplayName("Sections")
    class Sections {

        @Test
        @DisplayName("une section porte ses libellés et sa nature, et nomme chaque champ une fois")
        void identite() {
            assertThatThrownBy(() -> new SectionDuGabarit("a", null, NatureDeSection.REGISTRE, true,
                    List.of(texte("x", true)), Optional.empty())).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new SectionDuGabarit("a", nom("A"), null, true, List.of(texte("x", true)),
                    Optional.empty())).hasMessage("Une section de gabarit porte ses libellés et sa nature.");
            assertThatThrownBy(() -> new SectionDuGabarit("a", nom("A"), NatureDeSection.REGISTRE, true,
                    List.of(texte("x", true), texte("x", false)), Optional.empty()))
                    .hasMessage("Le champ « x » figure deux fois dans la section « A ».");
        }

        @Test
        @DisplayName("un registre porte de 1 à 20 champs")
        void registre() {
            assertThatThrownBy(() -> new SectionDuGabarit("a", nom("A"), NatureDeSection.REGISTRE, true, null, null))
                    .hasMessage("La section « A » porte de 1 à 20 champs.");
            List<ChampDuGabarit> trop = IntStream.rangeClosed(1, 21).mapToObj(rang -> texte("c" + rang, false)).toList();
            assertThatThrownBy(() -> new SectionDuGabarit("a", nom("A"), NatureDeSection.REGISTRE, true, trop,
                    Optional.empty())).hasMessage("La section « A » porte de 1 à 20 champs.");
            SectionDuGabarit constats = constats();
            assertThat(constats.libelle()).isEqualTo("Constats d'évaluation");
            assertThat(constats.exige("probleme")).isTrue();
            assertThat(constats.exige("services")).isFalse();
            assertThat(constats.exige("inconnu")).isFalse();
            assertThat(constats.libelleDe("probleme")).isEqualTo("probleme");
            assertThat(constats.libelleDe("inconnu")).isEqualTo("inconnu");
        }

        @Test
        @DisplayName("une section d'éléments renomme les champs connus, sans clôture ni champ facultatif imposé")
        void elementsDuModele() {
            assertThat(elements(false).champs()).isEmpty();
            assertThat(elements(true, texte("problematique", true), texte("responsables", false)).exige("responsables"))
                    .isFalse();
            assertThatThrownBy(() -> new SectionDuGabarit("e", nom("E"), NatureDeSection.ELEMENTS, true, List.of(),
                    Optional.of(nom("Close")))).hasMessageContaining("ne se closent pas");
            assertThatThrownBy(() -> elements(true, texte("humeur", true)))
                    .hasMessageContaining("« humeur » n'est pas un champ d'élément");
            assertThatThrownBy(() -> elements(true, texte("echeance", true)))
                    .hasMessageContaining("« echeance » n'est pas un champ d'élément de cette nature");
            assertThatThrownBy(() -> elements(true, texte("objectif", false)))
                    .hasMessageContaining("« objectif » est toujours exigé");
        }
    }

    @Nested
    @DisplayName("Définition et versions")
    class Definition {

        @Test
        @DisplayName("un gabarit porte son identité, son nom et de 1 à 20 sections distinctes")
        void identite() {
            GabaritDePlan.Presentation presentation = new GabaritDePlan.Presentation(nom("PTI"), null, false);
            assertThat(presentation.source()).isEmpty();
            assertThatThrownBy(() -> new GabaritDePlan.Presentation(null, Optional.empty(), true))
                    .hasMessage("Un gabarit de plan porte son nom, en français au moins.");
            assertThatThrownBy(() -> new GabaritDePlan.Presentation(nom("PTI"), Optional.of("x".repeat(501)), true))
                    .hasMessageContaining("dépasse 500");
            ReferenceDeGabarit reference = new ReferenceDeGabarit("pti", 1);
            List<SectionDuGabarit> sections = List.of(notes());
            List<Runnable> incomplets = List.of(
                    () -> new GabaritDePlan(null, ICI, reference, presentation, sections, SIGNATURE),
                    () -> new GabaritDePlan(UUID.randomUUID(), null, reference, presentation, sections, SIGNATURE),
                    () -> new GabaritDePlan(UUID.randomUUID(), ICI, null, presentation, sections, SIGNATURE),
                    () -> new GabaritDePlan(UUID.randomUUID(), ICI, reference, null, sections, SIGNATURE),
                    () -> new GabaritDePlan(UUID.randomUUID(), ICI, reference, presentation, sections, null));
            incomplets.forEach(incomplet -> assertThatThrownBy(incomplet::run).hasMessageContaining("porte son"));
            assertThatThrownBy(() -> new GabaritDePlan(UUID.randomUUID(), ICI, reference, presentation, null,
                    SIGNATURE)).hasMessage("Un gabarit de plan porte de 1 à 20 sections.");
            List<SectionDuGabarit> trop = IntStream.rangeClosed(1, 21).mapToObj(rang -> new SectionDuGabarit(
                    "s" + rang, nom("S"), NatureDeSection.REGISTRE, false, List.of(texte("x", true)), null)).toList();
            assertThatThrownBy(() -> gabarit(trop.toArray(SectionDuGabarit[]::new)))
                    .hasMessage("Un gabarit de plan porte de 1 à 20 sections.");
            assertThatThrownBy(() -> gabarit(notes(), notes()))
                    .hasMessage("La section « notes » figure deux fois dans le gabarit.");
            SectionDuGabarit autres = new SectionDuGabarit("autres", nom("Autres"), NatureDeSection.ELEMENTS, false,
                    List.of(), Optional.empty());
            assertThatThrownBy(() -> gabarit(elements(false), autres))
                    .hasMessage("Un gabarit de plan a au plus une section d'éléments.");
        }

        @Test
        @DisplayName("CE-11 — importer le même code ajoute une version; la précédente reste")
        void versions() {
            GabaritDePlan premiere = pti();
            assertThat(premiere.code()).isEqualTo("pti");
            assertThat(premiere.version()).isEqualTo(1);
            assertThat(premiere.presentation().estAConfirmer()).isTrue();
            GabaritDePlan.Definition definition = new GabaritDePlan.Definition(premiere.presentation(), List.of(notes()));
            GabaritDePlan seconde = GabaritDePlan.definir(UUID.randomUUID(), ICI, "pti", definition,
                    Optional.of(premiere), SIGNATURE);
            assertThat(seconde.reference()).isEqualTo(new ReferenceDeGabarit("pti", 2));
            assertThat(premiere.sections()).hasSize(3);
            assertThatThrownBy(() -> GabaritDePlan.definir(UUID.randomUUID(), AILLEURS, "pti", definition,
                    Optional.of(premiere), SIGNATURE)).hasMessageContaining("même gabarit de plan");
            assertThatThrownBy(() -> GabaritDePlan.definir(UUID.randomUUID(), ICI, "pii", definition,
                    Optional.of(premiere), SIGNATURE)).hasMessageContaining("même gabarit de plan");
            assertThatThrownBy(() -> GabaritDePlan.definir(UUID.randomUUID(), ICI, "PII", definition,
                    Optional.empty(), SIGNATURE)).hasMessageContaining("« PII »");
        }

        @Test
        @DisplayName("les sections se lisent par code, dans l'ordre du gabarit")
        void sections() {
            GabaritDePlan pti = pti();
            assertThat(pti.sections()).extracting(SectionDuGabarit::code).containsExactly("constats", "directives",
                    "notes");
            assertThat(pti.section("directives")).isPresent();
            assertThat(pti.section("inconnue")).isEmpty();
            assertThat(pti.sectionDesElements()).isEmpty();
            assertThat(pii().sectionDesElements()).isPresent();
        }

        @Test
        @DisplayName("une activation désigne son établissement, son type et son auteur; sans gabarit, le type est libre")
        void activation() {
            ReferenceDeGabarit reference = new ReferenceDeGabarit("pti", 1);
            assertThat(new ActivationDeGabarit(ICI, PTI, Optional.of(reference), SIGNATURE).estActive()).isTrue();
            assertThat(new ActivationDeGabarit(ICI, PTI, null, SIGNATURE).estActive()).isFalse();
            List<Runnable> incompletes = List.of(
                    () -> new ActivationDeGabarit(null, PTI, Optional.empty(), SIGNATURE),
                    () -> new ActivationDeGabarit(ICI, null, Optional.empty(), SIGNATURE),
                    () -> new ActivationDeGabarit(ICI, PTI, Optional.empty(), null));
            incompletes.forEach(incomplete -> assertThatThrownBy(incomplete::run)
                    .hasMessageContaining("désigne son établissement"));
            assertThat(LectureDesGabaritsDePlan.AUCUN.applicable(ICI, PTI)).isEmpty();
            assertThat(LectureDesGabaritsDePlan.AUCUN.version(ICI, reference)).isEmpty();
        }
    }

    @Nested
    @DisplayName("Inscriptions en registre")
    class Inscriptions {

        @Test
        @DisplayName("une inscription se date et se paraphe; une clôture ne précède pas l'inscription")
        void visa() {
            assertThat(new EntreeDeRegistre.Visa(JOUR, " J.-T. ").initiales()).isEqualTo("J.-T.");
            assertThatThrownBy(() -> new EntreeDeRegistre.Visa(JOUR, null)).hasMessageContaining("se paraphe");
            assertThatThrownBy(() -> new EntreeDeRegistre.Visa(JOUR, "Julie Tremblay")).isInstanceOf(
                    RegleMetierViolee.class);
            assertThatThrownBy(() -> new EntreeDeRegistre.Visa(null, "JT")).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new EntreeDeRegistre(null, "constats", 1, VISA, Map.of(), Optional.empty()))
                    .hasMessage("Une inscription porte sa clé, sa date et ses initiales.");
            assertThatThrownBy(() -> new EntreeDeRegistre(UUID.randomUUID(), "constats", 1, null, Map.of(), null))
                    .hasMessage("Une inscription porte sa clé, sa date et ses initiales.");
            assertThatThrownBy(() -> new EntreeDeRegistre(UUID.randomUUID(), "constats", 0, VISA, null, null))
                    .hasMessageContaining("à partir de 1");
            EntreeDeRegistre.Visa veille = new EntreeDeRegistre.Visa(JOUR.minusDays(1), "JT");
            assertThatThrownBy(() -> new EntreeDeRegistre(UUID.randomUUID(), "constats", 3, VISA, Map.of(),
                    Optional.of(veille))).hasMessage("L'inscription 3 ne se clôt pas avant d'avoir été inscrite.");
            EntreeDeRegistre close = new EntreeDeRegistre(UUID.randomUUID(), "constats", 3, VISA, null,
                    Optional.of(VISA));
            assertThat(close.estClose()).isTrue();
            assertThat(close.valeurs()).isEmpty();
        }

        @Test
        @DisplayName("un champ vide n'est pas retenu; une valeur trop longue est refusée")
        void valeurs() {
            Map<String, String> saisies = new HashMap<>();
            saisies.put("probleme", "  Plaie  ");
            saisies.put("services", "  ");
            saisies.put("heure", null);
            assertThat(inscription(UUID.randomUUID(), "constats", 1, saisies).valeurs())
                    .containsExactly(Map.entry("probleme", "Plaie"));
            assertThatThrownBy(() -> inscription(UUID.randomUUID(), "constats", 1, Map.of("probleme", "x".repeat(1001))))
                    .hasMessageContaining("« probleme » dépasse 1000");
        }

        @Test
        @DisplayName("une inscription prolonge l'antérieure si rien n'en change, sa clôture antérieure comprise")
        void prolongation() {
            UUID cle = UUID.randomUUID();
            EntreeDeRegistre ouverte = constat(cle, 1);
            EntreeDeRegistre close = new EntreeDeRegistre(cle, "constats", 1, VISA, ouverte.valeurs(),
                    Optional.of(VISA));
            assertThat(ouverte.prolonge(ouverte)).isTrue();
            assertThat(close.prolonge(ouverte)).isTrue();
            assertThat(close.prolonge(close)).isTrue();
            assertThat(ouverte.prolonge(close)).isFalse();
            assertThat(inscription(cle, "directives", 1, ouverte.valeurs()).prolonge(ouverte)).isFalse();
            assertThat(constat(cle, 2).prolonge(ouverte)).isFalse();
            assertThat(new EntreeDeRegistre(cle, "constats", 1, new EntreeDeRegistre.Visa(JOUR, "AB"),
                    ouverte.valeurs(), Optional.empty()).prolonge(ouverte)).isFalse();
            assertThat(inscription(cle, "constats", 1, Map.of("probleme", "Autre")).prolonge(ouverte)).isFalse();
            EntreeDeRegistre.Visa lendemain = new EntreeDeRegistre.Visa(JOUR.plusDays(1), "JT");
            assertThat(new EntreeDeRegistre(cle, "constats", 1, VISA, ouverte.valeurs(), Optional.of(lendemain))
                    .prolonge(close)).isFalse();
        }

        @Test
        @DisplayName("une version sans gabarit n'a pas d'inscription; chaque inscription y figure une fois")
        void registres() {
            Optional<ReferenceDeGabarit> pti = Optional.of(new ReferenceDeGabarit("pti", 1));
            assertThat(new RegistresDeLaVersion(null, null)).isEqualTo(RegistresDeLaVersion.AUCUN);
            assertThatThrownBy(() -> new RegistresDeLaVersion(Optional.empty(), List.of(constat(UUID.randomUUID(), 1))))
                    .hasMessageContaining("aucun gabarit");
            List<EntreeDeRegistre> trop = IntStream.rangeClosed(1, 201)
                    .mapToObj(numero -> constat(UUID.randomUUID(), numero)).toList();
            assertThatThrownBy(() -> new RegistresDeLaVersion(pti, trop)).hasMessageContaining("au plus 200");
            UUID cle = UUID.randomUUID();
            assertThatThrownBy(() -> new RegistresDeLaVersion(pti, List.of(constat(cle, 1), constat(cle, 2))))
                    .hasMessageContaining("figure deux fois");
            assertThatThrownBy(() -> new RegistresDeLaVersion(pti,
                    List.of(constat(UUID.randomUUID(), 1), constat(UUID.randomUUID(), 1))))
                    .hasMessage("L'inscription 1 de la rubrique « constats » figure deux fois dans la version.");
            RegistresDeLaVersion registres = new RegistresDeLaVersion(pti, List.of(constat(cle, 4),
                    inscription(UUID.randomUUID(), "directives", 1, Map.of())));
            assertThat(registres.entree(cle)).isPresent();
            assertThat(registres.entree(UUID.randomUUID())).isEmpty();
            assertThat(registres.dernierNumero("constats")).isEqualTo(4);
            assertThat(registres.dernierNumero("notes")).isZero();
        }

        @Test
        @DisplayName("une version porte au moins un élément ou une inscription")
        void versionNonVide() {
            assertThat(version(List.of(), List.of(constat(UUID.randomUUID(), 1))).elements()).isEmpty();
            assertThatThrownBy(() -> version(List.of(), List.of())).hasMessageContaining("au moins une problématique");
            assertThat(new VersionDuPlan(1, new VersionDuPlan.Enregistrement(JOUR, "inf", INSTANT), Optional.empty(),
                    List.of(complet()), null).registres()).isEqualTo(RegistresDeLaVersion.AUCUN);
        }
    }

    @Nested
    @DisplayName("Conformité d'une version au gabarit")
    class Conformite {

        @Test
        @DisplayName("CE-02 — une rubrique obligatoire reçoit au moins une inscription")
        void rubriqueObligatoire() {
            EntreeDeRegistre directive = inscription(UUID.randomUUID(), "directives", 1, Map.of("directive", "Pesée"));
            assertThatThrownBy(() -> pti().exigerConforme(version(List.of(), List.of(directive))))
                    .hasMessage("« Constats d'évaluation » est obligatoire dans ce plan : inscrivez-y au moins une "
                            + "entrée.");
            assertThatCode(() -> pti().exigerConforme(version(List.of(), List.of(constat(UUID.randomUUID(), 1)))))
                    .doesNotThrowAnyException();
            GabaritDePlan grille = gabarit(elements(true), notes());
            EntreeDeRegistre note = inscription(UUID.randomUUID(), "notes", 1, Map.of("note", "Rien"));
            assertThatThrownBy(() -> grille.exigerConforme(version(List.of(), List.of(note))))
                    .hasMessageContaining("« Besoins et objectifs » est obligatoire");
            assertThatCode(() -> gabarit(elements(false), notes()).exigerConforme(version(List.of(), List.of(note))))
                    .doesNotThrowAnyException();
        }

        @Test
        @DisplayName("CE-03 — un champ obligatoire est rempli, et chaque champ a la nature attendue")
        void champs() {
            UUID cle = UUID.randomUUID();
            assertThatThrownBy(() -> pti().exigerConforme(version(List.of(), List.of(inscription(cle, "constats", 2,
                    Map.of("services", "Nutrition"))))))
                    .hasMessage("« probleme » est obligatoire dans la rubrique « Constats d'évaluation » "
                            + "(inscription 2).");
            assertThatThrownBy(() -> pti().exigerConforme(version(List.of(), List.of(inscription(cle, "constats", 1,
                    Map.of("probleme", "Plaie", "heure", "midi"))))))
                    .hasMessage("« Heure » attend une heure (HH:MM) : « midi » n'en est pas une.");
            assertThatCode(() -> pti().exigerConforme(version(List.of(), List.of(inscription(cle, "constats", 1,
                    Map.of("probleme", "Plaie", "heure", "09:15")))))).doesNotThrowAnyException();
            assertThatThrownBy(() -> pti().exigerConforme(version(List.of(), List.of(inscription(cle, "constats", 1,
                    Map.of("probleme", "Plaie", "humeur", "bonne"))))))
                    .hasMessage("Le champ « humeur » n'existe pas dans la rubrique « Constats d'évaluation ».");
        }

        @Test
        @DisplayName("CE-04 et CE-05 — la structure est fermée : rubriques du gabarit, éléments s'il en prévoit")
        void structureFermee() {
            assertThatThrownBy(() -> pti().exigerConforme(version(List.of(), List.of(constat(UUID.randomUUID(), 1),
                    inscription(UUID.randomUUID(), "observations", 1, Map.of())))))
                    .hasMessage("La rubrique « observations » n'existe pas dans ce gabarit.");
            assertThatThrownBy(() -> pii().exigerConforme(version(List.of(complet()),
                    List.of(inscription(UUID.randomUUID(), "elements", 1, Map.of())))))
                    .hasMessage("La rubrique « elements » n'existe pas dans ce gabarit.");
            assertThatThrownBy(() -> pti().exigerConforme(version(List.of(complet()),
                    List.of(constat(UUID.randomUUID(), 1))))).hasMessageContaining("ne prévoit pas d'objectifs");
        }

        @Test
        @DisplayName("seules les rubriques qui se closent admettent une clôture")
        void cloture() {
            EntreeDeRegistre noteClose = new EntreeDeRegistre(UUID.randomUUID(), "notes", 1, VISA, Map.of("note", "x"),
                    Optional.of(VISA));
            assertThatThrownBy(() -> pti().exigerConforme(version(List.of(), List.of(constat(UUID.randomUUID(), 1),
                    noteClose)))).hasMessage("Les inscriptions de la rubrique « Notes » ne se closent pas.");
            EntreeDeRegistre constatClos = new EntreeDeRegistre(UUID.randomUUID(), "constats", 1, VISA,
                    Map.of("probleme", "x"), Optional.of(VISA));
            assertThatCode(() -> pti().exigerConforme(version(List.of(), List.of(constatClos))))
                    .doesNotThrowAnyException();
        }

        @Test
        @DisplayName("CE-10 — la section des éléments rend obligatoires responsables, échéance et résultat attendu")
        void obligationsDesElements() {
            assertThatCode(() -> pii().exigerConforme(version(List.of(complet()), List.of())))
                    .doesNotThrowAnyException();
            assertThatThrownBy(() -> pii().exigerConforme(version(List.of(element(List.of(), JOUR, "x")), List.of())))
                    .hasMessage("Ce plan exige « responsables » pour chaque élément : « Sortir deux fois par semaine » "
                            + "ne le précise pas.");
            List<Responsable> infirmiere = List.of(Responsable.intervenant("inf", "Julie"));
            assertThatThrownBy(() -> pii().exigerConforme(version(List.of(element(infirmiere, null, "x")), List.of())))
                    .hasMessageContaining("« Échéance »");
            assertThatThrownBy(() -> pii().exigerConforme(version(List.of(element(infirmiere, JOUR, null)),
                    List.of()))).hasMessageContaining("« resultat-attendu »");
            assertThatCode(() -> gabarit(elements(true)).exigerConforme(version(List.of(element(List.of(), null, null)),
                    List.of()))).doesNotThrowAnyException();
        }
    }

    @Nested
    @DisplayName("Un plan selon son gabarit")
    class Plans {

        private PlanDIntervention ouvert(GabaritDePlan gabarit, List<EntreeDeRegistre> entrees) {
            return PlanDIntervention.ouvrir(entete(), new PlanDIntervention.Cadre(type(), Optional.of(gabarit)),
                    contenu(List.of(), entrees), auteur());
        }

        private PlanDIntervention.Contenu revision(List<EntreeDeRegistre> entrees) {
            return new PlanDIntervention.Contenu(JOUR, "Évaluation du 1er mars", List.of(), entrees);
        }

        @Test
        @DisplayName("CE-01 — la première version cite le gabarit et porte ses inscriptions")
        void ouverture() {
            GabaritDePlan pti = pti();
            PlanDIntervention plan = ouvert(pti, List.of(constat(UUID.randomUUID(), 1),
                    inscription(UUID.randomUUID(), "directives", 1, Map.of("directive", "Pansement aux deux jours"))));
            assertThat(plan.premiere().registres().gabarit()).contains(new ReferenceDeGabarit("pti", 1));
            assertThat(plan.premiere().registres().entrees()).extracting(EntreeDeRegistre::numero).containsExactly(1, 1);
            assertThatNullPointerException().isThrownBy(() -> new PlanDIntervention.Cadre(null, Optional.empty()));
            assertThat(new PlanDIntervention.Cadre(type(), null).gabarit()).isEmpty();
            assertThatThrownBy(() -> ouvert(pti, List.of(inscription(UUID.randomUUID(), "directives", 1,
                    Map.of("directive", "Pesée"))))).hasMessageContaining("« Constats d'évaluation » est obligatoire");
        }

        @Test
        @DisplayName("CE-06 — une révision clôt un constat et en inscrit un autre; la comparaison le dit")
        void revisionEtHistorique() {
            GabaritDePlan pti = pti();
            UUID premier = UUID.randomUUID();
            UUID directive = UUID.randomUUID();
            EntreeDeRegistre laDirective = inscription(directive, "directives", 1, Map.of("directive", "Pesée"));
            PlanDIntervention plan = ouvert(pti, List.of(constat(premier, 1), laDirective));
            EntreeDeRegistre resolu = new EntreeDeRegistre(premier, "constats", 1, VISA, constat(premier, 1).valeurs(),
                    Optional.of(new EntreeDeRegistre.Visa(JOUR, "JT")));
            UUID second = UUID.randomUUID();
            VersionDuPlan v2 = plan.reviser(new PlanDIntervention.Cadre(type(), Optional.of(pti)), 1,
                    revision(List.of(resolu, constat(second, 2), laDirective)), auteur());
            assertThat(v2.numero()).isEqualTo(2);
            ComparaisonDeVersions comparaison = plan.comparer(1, 2);
            assertThat(comparaison.inscriptions()).extracting(ComparaisonDeVersions.ChangementDInscription::numero,
                            changement -> changement.nature().enClair())
                    .containsExactly(org.assertj.core.groups.Tuple.tuple(1, "Close"),
                            org.assertj.core.groups.Tuple.tuple(2, "Inscrite"));
            assertThat(comparaison.estSansChangement()).isFalse();
            assertThat(comparaison.changements()).isEmpty();
            VersionDuPlan v3 = plan.reviser(new PlanDIntervention.Cadre(type(), Optional.of(pti)), 2,
                    new PlanDIntervention.Contenu(JOUR.plusDays(1), "Report", List.of(), v2.registres().entrees()),
                    auteur());
            assertThat(plan.comparer(2, 3).inscriptions()).isEmpty();
            assertThat(v3.registres().gabarit()).contains(pti.reference());
            assertThatThrownBy(() -> plan.reviser(new PlanDIntervention.Cadre(type(), Optional.of(pti)), 3,
                    new PlanDIntervention.Contenu(JOUR.plusDays(1), "Rien", List.of(), v3.registres().entrees()),
                    auteur())).hasMessageContaining("Rien ne change");
        }

        @Test
        @DisplayName("CE-07 à CE-09 — une inscription ne se retire, ne se réécrit ni ne se rouvre")
        void continuite() {
            GabaritDePlan pti = pti();
            UUID premier = UUID.randomUUID();
            PlanDIntervention.Cadre cadre = new PlanDIntervention.Cadre(type(), Optional.of(pti));
            PlanDIntervention plan = ouvert(pti, List.of(constat(premier, 1)));
            assertThatThrownBy(() -> plan.reviser(cadre, 1, revision(List.of(constat(UUID.randomUUID(), 2))),
                    auteur())).hasMessageContaining("ne se retire ni ne se réécrit");
            assertThatThrownBy(() -> plan.reviser(cadre, 1, revision(List.of(inscription(premier, "constats", 1,
                    Map.of("probleme", "Autre texte")))), auteur())).hasMessageContaining("ne se retire ni ne se réécrit");
            EntreeDeRegistre resolu = new EntreeDeRegistre(premier, "constats", 1, VISA, constat(premier, 1).valeurs(),
                    Optional.of(VISA));
            plan.reviser(cadre, 1, revision(List.of(resolu)), auteur());
            assertThatThrownBy(() -> plan.reviser(cadre, 2, new PlanDIntervention.Contenu(JOUR, "Rouvert", List.of(),
                    List.of(constat(premier, 1))), auteur())).hasMessageContaining("une clôture est définitive");
        }

        @Test
        @DisplayName("un plan garde le gabarit qui l'a ouvert; un plan libre reste libre")
        void memeGabarit() {
            GabaritDePlan pti = pti();
            PlanDIntervention plan = ouvert(pti, List.of(constat(UUID.randomUUID(), 1)));
            assertThatThrownBy(() -> plan.reviser(type(), 1, revision(plan.derniere().registres().entrees()), auteur()))
                    .hasMessage("Le gabarit fourni n'est pas celui que ce plan suit.");
            GabaritDePlan seconde = GabaritDePlan.definir(UUID.randomUUID(), ICI, "pti",
                    new GabaritDePlan.Definition(pti.presentation(), pti.sections()), Optional.of(pti), SIGNATURE);
            assertThatThrownBy(() -> plan.reviser(new PlanDIntervention.Cadre(type(), Optional.of(seconde)), 1,
                    revision(plan.derniere().registres().entrees()), auteur()))
                    .hasMessage("Le gabarit fourni n'est pas celui que ce plan suit.");
            PlanDIntervention libre = PlanDIntervention.ouvrir(entete(), type(),
                    new PlanDIntervention.Contenu(JOUR, null, List.of(complet())), auteur());
            assertThatThrownBy(() -> libre.reviser(new PlanDIntervention.Cadre(type(), Optional.of(pti)), 1,
                    revision(List.of()), auteur())).hasMessage("Le gabarit fourni n'est pas celui que ce plan suit.");
        }

        @Test
        @DisplayName("un transfert de charge reconduit les inscriptions telles quelles")
        void transfert() {
            GabaritDePlan grille = gabarit(elements(false, texte("responsables", true)), notes());
            EntreeDeRegistre note = inscription(UUID.randomUUID(), "notes", 1, Map.of("note", "Préférences"));
            PlanDIntervention plan = PlanDIntervention.ouvrir(entete(),
                    new PlanDIntervention.Cadre(type(), Optional.of(grille)), contenu(List.of(complet()), List.of(note)),
                    auteur());
            VersionDuPlan confiee = plan.confier(new PlanDIntervention.Cadre(type(), Optional.of(grille)),
                    new PlanDIntervention.Passation("inf", Responsable.intervenant("inf.roy", "Marie Roy"), JOUR,
                            "Départ en congé"), auteur());
            assertThat(confiee.registres().entrees()).containsExactly(note);
            assertThat(confiee.elements().getFirst().responsables()).extracting(Responsable::reference)
                    .containsExactly("inf.roy");
        }
    }
}
