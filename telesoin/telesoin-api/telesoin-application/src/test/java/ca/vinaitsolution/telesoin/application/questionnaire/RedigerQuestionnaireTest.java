package ca.vinaitsolution.telesoin.application.questionnaire;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.ReferentielsDEssai;
import ca.vinaitsolution.telesoin.domain.intervention.NoteIntervention;
import ca.vinaitsolution.telesoin.domain.questionnaire.Destination;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.questionnaire.BrouillonQuestionnaire;
import ca.vinaitsolution.telesoin.domain.questionnaire.Choix;
import ca.vinaitsolution.telesoin.domain.questionnaire.Licence;
import ca.vinaitsolution.telesoin.domain.questionnaire.Question;
import ca.vinaitsolution.telesoin.domain.questionnaire.SerieDeQuestions;
import ca.vinaitsolution.telesoin.domain.questionnaire.TypeQuestion;
import ca.vinaitsolution.telesoin.domain.questionnaire.VersionQuestionnaire;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Rédaction et publication d'un questionnaire clinique.
 *
 * <p>Une version publiée est référencée par les réponses déjà recueillies : republier ne réécrit
 * jamais le sens d'une réponse passée. C'est la garantie sans laquelle deux réponses « OUI » à
 * douze mois d'écart ne seraient plus comparables — et l'évaluation porterait sur des données
 * qu'on ne peut plus recueillir à nouveau.
 */
@DisplayName("Rédaction d'un questionnaire")
class RedigerQuestionnaireTest {

    private static final IdentifiantEtablissement CAPITALE =
            IdentifiantEtablissement.capitaleNationale();
    private static final IdentifiantEtablissement ABITIBI =
            IdentifiantEtablissement.abitibiTemiscamingue();
    private static final Instant MAINTENANT = Instant.parse("2027-11-15T12:00:00Z");

    private DepotsEnMemoire.RedactionQuestionnaires depot;
    private DepotsEnMemoire.Provenances provenances;
    private RedigerQuestionnaire rediger;
    private final ReferentielsDEssai referentiels = new ReferentielsDEssai();

    @BeforeEach
    void preparer() {
        depot = new DepotsEnMemoire.RedactionQuestionnaires();
        provenances = new DepotsEnMemoire.Provenances();
        rediger = new RedigerQuestionnaire(depot, provenances, referentiels.consultation(),
                Clock.fixed(MAINTENANT, ZoneOffset.UTC));
    }

    private ContexteAutorisation contexte(IdentifiantEtablissement etablissement, Role... roles) {
        return new ContexteAutorisation("pilote.clinique", etablissement, Set.of(),
                roles.length == 0 ? EnumSet.noneOf(Role.class) : EnumSet.copyOf(List.of(roles)));
    }

    private ContexteAutorisation pilote() {
        return contexte(CAPITALE, Role.ROLE_TS_PILOTAGE);
    }

    private static Question question(String code) {
        return new Question(code, "Toussez-vous davantage ?", null, TypeQuestion.OUI_NON,
                List.of(new Choix("OUI", "Oui"), new Choix("NON", "Non")), true, null);
    }

    private void creerUnBrouillon() {
        rediger.creer(pilote(), new RedigerQuestionnaire.CommandeCreation("MPOC-J",
                "Suivi quotidien MPOC"));
    }

    @Nested
    @DisplayName("Brouillon")
    class Brouillon {

        @Test
        @DisplayName("un brouillon se crée, se rédige et se relit")
        void redigerUnBrouillon() {
            creerUnBrouillon();

            rediger.enregistrer(pilote(), new RedigerQuestionnaire.CommandeRedaction("MPOC-J",
                    "Suivi quotidien révisé", List.of(question("TOUX"), question("ESSOUFFLEMENT"))));

            BrouillonQuestionnaire brouillon = rediger.consulter(pilote(), "MPOC-J");
            assertThat(brouillon.titre()).isEqualTo("Suivi quotidien révisé");
            assertThat(brouillon.questions()).extracting(Question::code)
                    .containsExactly("TOUX", "ESSOUFFLEMENT");
            assertThat(brouillon.modifiePar()).isEqualTo("pilote.clinique");
            assertThat(brouillon.modifieA()).isEqualTo(MAINTENANT);
        }

        @Test
        @DisplayName("deux brouillons ne partagent pas leur code")
        void codeUnique() {
            creerUnBrouillon();

            assertThatThrownBy(RedigerQuestionnaireTest.this::creerUnBrouillon)
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("porte déjà");
        }

        @Test
        @DisplayName("le même code peut exister dans un autre établissement")
        void codeCloisonne() {
            creerUnBrouillon();

            rediger.creer(contexte(ABITIBI, Role.ROLE_TS_PILOTAGE),
                    new RedigerQuestionnaire.CommandeCreation("MPOC-J", "Suivi Abitibi"));

            assertThat(rediger.consulter(pilote(), "MPOC-J").titre())
                    .isEqualTo("Suivi quotidien MPOC");
        }

        @Test
        @DisplayName("un brouillon inconnu, ou d'un autre établissement, est introuvable")
        void brouillonIntrouvable() {
            creerUnBrouillon();

            assertThatThrownBy(() -> rediger.consulter(pilote(), "INEXISTANT"))
                    .isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> rediger.consulter(
                    contexte(ABITIBI, Role.ROLE_TS_PILOTAGE), "MPOC-J"))
                    .isInstanceOf(RessourceIntrouvable.class);
        }

        @Test
        @DisplayName("la liste ne rend que les brouillons de son établissement")
        void lister() {
            creerUnBrouillon();
            rediger.creer(contexte(ABITIBI, Role.ROLE_TS_PILOTAGE),
                    new RedigerQuestionnaire.CommandeCreation("IC-J", "Suivi Abitibi"));

            assertThat(rediger.lister(pilote(), Pagination.premiere()).elements())
                    .extracting(BrouillonQuestionnaire::code).containsExactly("MPOC-J");
        }

        @Test
        @DisplayName("un brouillon jamais publié s'abandonne, et son code se réemploie (US-608)")
        void abandonnerUnBrouillonJamaisPublie() {
            creerUnBrouillon();

            rediger.abandonner(pilote(), "MPOC-J");

            assertThat(rediger.lister(pilote(), Pagination.premiere()).elements()).isEmpty();
            assertThatThrownBy(() -> rediger.consulter(pilote(), "MPOC-J"))
                    .isInstanceOf(RessourceIntrouvable.class);
            creerUnBrouillon();
            assertThat(rediger.consulter(pilote(), "MPOC-J").titre()).isEqualTo("Suivi quotidien MPOC");
        }

        @Test
        @DisplayName("le brouillon d'un questionnaire déjà publié ne s'abandonne pas : on en retire la version")
        void brouillonDUnQuestionnairePublie() {
            creerUnBrouillon();
            rediger.enregistrer(pilote(), new RedigerQuestionnaire.CommandeRedaction("MPOC-J",
                    "Suivi quotidien MPOC", List.of(question("TOUX"))));
            rediger.publier(pilote(), "MPOC-J");

            assertThatThrownBy(() -> rediger.abandonner(pilote(), "MPOC-J"))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("« Suivi quotidien MPOC » a déjà une version publiée");
            assertThat(rediger.consulter(pilote(), "MPOC-J")).isNotNull();
        }

        @Test
        @DisplayName("abandonner exige de configurer les questionnaires, dans son établissement")
        void abandonnerCloisonneEtReserve() {
            creerUnBrouillon();

            assertThatThrownBy(() -> rediger.abandonner(contexte(CAPITALE, Role.ROLE_TS_INTERVENANT), "MPOC-J"))
                    .isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> rediger.abandonner(contexte(ABITIBI, Role.ROLE_TS_PILOTAGE), "MPOC-J"))
                    .isInstanceOf(RessourceIntrouvable.class);
            assertThat(rediger.consulter(pilote(), "MPOC-J")).isNotNull();
        }
    }

    @Nested
    @DisplayName("Séries proposées")
    class Series {

        @Test
        @DisplayName("les séries prêtes à l'emploi sont offertes comme point de départ")
        void offrirLesSeries() {
            /*
             * Devant un éditeur vide, un pilote recopie le questionnaire papier du service — avec
             * ses ambiguïtés — et deux établissements produisent deux instruments que l'évaluation
             * ne pourra pas comparer.
             */
            assertThat(rediger.series(pilote()))
                    .containsExactly(SerieDeQuestions.values());
        }

        @Test
        @DisplayName("une série s'insère à la suite des questions déjà présentes")
        void insererUneSerie() {
            creerUnBrouillon();
            rediger.enregistrer(pilote(), new RedigerQuestionnaire.CommandeRedaction("MPOC-J",
                    "Suivi", List.of(question("PROPRE"))));

            int ajoutees = rediger.insererUneSerie(pilote(), "MPOC-J", "MPOC-SYMPTOMES");

            assertThat(ajoutees).isEqualTo(SerieDeQuestions.MPOC_SYMPTOMES.questions().size());

            /*
             * Relu, et sur la liste entière : « commence par PROPRE » était vrai aussi lorsque
             * rien n'avait été inséré. Le compte rendu annonçait alors six questions ajoutées à un
             * brouillon qui n'en portait qu'une, et le pilote ne s'en apercevait qu'en rouvrant.
             */
            assertThat(rediger.consulter(pilote(), "MPOC-J").questions())
                    .extracting(Question::code)
                    .startsWith("PROPRE")
                    .containsAll(SerieDeQuestions.MPOC_SYMPTOMES.questions().stream()
                            .map(Question::code).toList())
                    .hasSize(1 + SerieDeQuestions.MPOC_SYMPTOMES.questions().size());
        }

        @Test
        @DisplayName("une question dont le code entre en collision est écartée, non renommée")
        void collisionDeCodes() {
            /*
             * Un code réattribué en silence produirait deux questions différentes portant la même
             * identité dans les extractions — et l'analyse les compterait ensemble.
             */
            creerUnBrouillon();
            String premierCode = SerieDeQuestions.MPOC_SYMPTOMES.questions().getFirst().code();
            rediger.enregistrer(pilote(), new RedigerQuestionnaire.CommandeRedaction("MPOC-J",
                    "Suivi", List.of(question(premierCode))));

            int ajoutees = rediger.insererUneSerie(pilote(), "MPOC-J", "MPOC-SYMPTOMES");

            assertThat(ajoutees)
                    .isEqualTo(SerieDeQuestions.MPOC_SYMPTOMES.questions().size() - 1);
            assertThat(rediger.consulter(pilote(), "MPOC-J").questions())
                    .extracting(Question::code).doesNotHaveDuplicates();
        }

        @Test
        @DisplayName("ADR-0180 : « Risques à domicile » et « Équipements remis » se publient pour l'intervenante, non pour "
                + "l'usager, dont le mobile ne rend ni date ni choix multiple")
        void seriesDeLIntervenante() {
            for (SerieDeQuestions serie : List.of(SerieDeQuestions.RISQUES_A_DOMICILE,
                    SerieDeQuestions.EQUIPEMENTS_REMIS)) {
                String code = rediger.creer(pilote(), new RedigerQuestionnaire.CommandeCreation(serie.codeSuggere(),
                        serie.titre()));
                assertThat(rediger.insererUneSerie(pilote(), code, serie.codeSuggere()))
                        .isEqualTo(serie.questions().size());

                assertThatThrownBy(() -> rediger.publier(pilote(), code)).isInstanceOf(RegleMetierViolee.class)
                        .hasMessageContaining("destinez-le à l'intervenant");
                rediger.destiner(pilote(), code, Destination.INTERVENANT);
                rediger.publier(pilote(), code);

                assertThat(rediger.consulter(pilote(), code).questions()).extracting(Question::code)
                        .containsExactlyElementsOf(serie.questions().stream().map(Question::code).toList());
            }
        }

        @Test
        @DisplayName("une série inconnue est introuvable, non silencieusement ignorée")
        void serieInconnue() {
            creerUnBrouillon();

            assertThatThrownBy(() -> rediger.insererUneSerie(pilote(), "MPOC-J", "INEXISTANTE"))
                    .isInstanceOf(RessourceIntrouvable.class);
        }
    }

    @Nested
    @DisplayName("Publication")
    class Publication {

        @Test
        @DisplayName("la première publication porte le numéro un, la suivante le numéro deux")
        void numerotation() {
            creerUnBrouillon();
            rediger.enregistrer(pilote(), new RedigerQuestionnaire.CommandeRedaction("MPOC-J",
                    "Suivi", List.of(question("TOUX"))));

            assertThat(rediger.publier(pilote(), "MPOC-J")).isEqualTo(1);
            assertThat(rediger.publier(pilote(), "MPOC-J")).isEqualTo(2);
        }

        @Test
        @DisplayName("republier n'écrase pas la version précédente")
        void lesVersionsSAccumulent() {
            /*
             * Une réponse déjà donnée reste attachée à la version qui lui a été présentée. Écraser
             * la précédente rendrait deux réponses « OUI » incomparables sans que rien ne le dise.
             */
            creerUnBrouillon();
            rediger.enregistrer(pilote(), new RedigerQuestionnaire.CommandeRedaction("MPOC-J",
                    "Première formulation", List.of(question("TOUX"))));
            rediger.publier(pilote(), "MPOC-J");

            rediger.enregistrer(pilote(), new RedigerQuestionnaire.CommandeRedaction("MPOC-J",
                    "Formulation révisée", List.of(question("TOUX"), question("FIEVRE"))));
            rediger.publier(pilote(), "MPOC-J");

            List<VersionQuestionnaire> versions = depot.versions(pilote(), "MPOC-J");
            assertThat(versions).hasSize(2);
            assertThat(versions.getFirst().titre()).isEqualTo("Première formulation");
            assertThat(versions.getFirst().questions()).hasSize(1);
            assertThat(versions.getLast().questions()).hasSize(2);
        }

        @Test
        @DisplayName("un questionnaire sans question n'est pas publiable")
        void publicationDUnQuestionnaireVide() {
            // Publié vide, il apparaîtrait à l'usager comme une tâche du jour qu'il ne pourrait ni
            // remplir ni écarter.
            creerUnBrouillon();

            assertThatThrownBy(() -> rediger.publier(pilote(), "MPOC-J"))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("au moins une question");
        }
    }

    @Nested
    @DisplayName("Habilitations")
    class Habilitations {

        @Test
        @DisplayName("seul le pilotage rédige et publie")
        void ecriture() {
            ContexteAutorisation intervenante = contexte(CAPITALE, Role.ROLE_TS_INTERVENANT);

            assertThatThrownBy(() -> rediger.creer(intervenante,
                    new RedigerQuestionnaire.CommandeCreation("MPOC-J", "Suivi")))
                    .isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> rediger.enregistrer(intervenante,
                    new RedigerQuestionnaire.CommandeRedaction("MPOC-J", "S", List.of())))
                    .isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> rediger.publier(intervenante, "MPOC-J"))
                    .isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> rediger.insererUneSerie(intervenante, "MPOC-J", "MPOC-SYMPTOMES"))
                    .isInstanceOf(AccesRefuse.class);
        }

        @Test
        @DisplayName("l'intervenante lit les questionnaires qu'on présente à ses usagers")
        void lecture() {
            /*
             * Sans cette lecture, elle verrait des réponses sans savoir quelle question a été
             * posée — et interpréterait un « oui » dont elle ignore le libellé.
             */
            creerUnBrouillon();
            ContexteAutorisation intervenante = contexte(CAPITALE, Role.ROLE_TS_INTERVENANT);

            assertThat(rediger.consulter(intervenante, "MPOC-J")).isNotNull();
            assertThat(rediger.lister(intervenante, Pagination.premiere()).elements()).hasSize(1);
            assertThat(rediger.series(intervenante)).isNotEmpty();
        }

        @Test
        @DisplayName("les versions publiées se relisent avec les mêmes titres que la rédaction")
        void versionsPubliees() {
            creerUnBrouillon();
            rediger.enregistrer(pilote(), new RedigerQuestionnaire.CommandeRedaction("MPOC-J",
                    "Suivi", List.of(question("TOUX"))));
            rediger.publier(pilote(), "MPOC-J");

            assertThat(rediger.versions(pilote(), "MPOC-J")).hasSize(1);
            assertThat(rediger.versions(contexte(CAPITALE, Role.ROLE_TS_INTERVENANT), "MPOC-J"))
                    .as("l'intervenante doit savoir quelle version a été présentée")
                    .hasSize(1);
            assertThatThrownBy(() -> rediger.versions(contexte(CAPITALE), "MPOC-J"))
                    .isInstanceOf(AccesRefuse.class);
        }

        @Test
        @DisplayName("sans aucun rôle, rien n'est lisible")
        void sansRole() {
            creerUnBrouillon();
            ContexteAutorisation sansDroit = contexte(CAPITALE);

            assertThatThrownBy(() -> rediger.consulter(sansDroit, "MPOC-J"))
                    .isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> rediger.lister(sansDroit, Pagination.premiere()))
                    .isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> rediger.series(sansDroit)).isInstanceOf(AccesRefuse.class);
        }
    }

    @Nested
    @DisplayName("Provenance et droits d'usage")
    class Provenance {

        private void redigerUnBrouillonComplet() {
            creerUnBrouillon();
            rediger.enregistrer(pilote(), new RedigerQuestionnaire.CommandeRedaction("MPOC-J",
                    "Suivi", List.of(question("TOUX"))));
        }

        @Test
        @DisplayName("un instrument sous licence sans droit acquis ne se publie pas")
        void publicationBloqueeSansDroit() {
            /*
             * C'est l'obstacle que la section 10.3 vise réellement. Publier engagerait
             * l'établissement sur un instrument qu'il n'a pas le droit de présenter — et la
             * question ne se poserait plus qu'au moment d'un audit.
             */
            redigerUnBrouillonComplet();
            rediger.declarerLaProvenance(pilote(), new RedigerQuestionnaire.CommandeProvenance(
                    "MPOC-J", Licence.SOUS_LICENCE, "Pfizer Inc.", "Kroenke, 2001"));

            assertThatThrownBy(() -> rediger.publier(pilote(), "MPOC-J"))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("droit de présenter");
        }

        @Test
        @DisplayName("le droit confirmé lève le blocage, et la confirmation reste imputée")
        void publicationApresConfirmation() {
            redigerUnBrouillonComplet();
            rediger.declarerLaProvenance(pilote(), new RedigerQuestionnaire.CommandeProvenance(
                    "MPOC-J", Licence.SOUS_LICENCE, "Pfizer Inc.", null));

            RedigerQuestionnaire.VueProvenance confirmee =
                    rediger.confirmerLeDroitDUsage(pilote(), "MPOC-J");

            assertThat(confirmee.droitDUsageConfirme()).isTrue();
            assertThat(confirmee.confirmePar()).isEqualTo("pilote.clinique");
            assertThat(confirmee.confirmeA()).isEqualTo(MAINTENANT);
            assertThat(confirmee.publiable()).isTrue();
            assertThat(rediger.publier(pilote(), "MPOC-J")).isEqualTo(1);
        }

        @Test
        @DisplayName("retirer le droit rebloque la publication : une licence expire")
        void retraitDuDroit() {
            redigerUnBrouillonComplet();
            rediger.declarerLaProvenance(pilote(), new RedigerQuestionnaire.CommandeProvenance(
                    "MPOC-J", Licence.SOUS_LICENCE, "Pfizer Inc.", null));
            rediger.confirmerLeDroitDUsage(pilote(), "MPOC-J");

            // La vue rendue dit immédiatement que l'instrument n'est plus publiable : l'écran
            // l'affiche sans relire, et un retrait qui paraîtrait sans effet ferait publier par
            // erreur un instrument dont le droit vient d'expirer.
            RedigerQuestionnaire.VueProvenance retiree =
                    rediger.retirerLeDroitDUsage(pilote(), "MPOC-J");

            assertThat(retiree.publiable()).isFalse();
            assertThat(retiree.confirmePar()).isNull();

            assertThatThrownBy(() -> rediger.publier(pilote(), "MPOC-J"))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("redéclarer la source ne perd pas un droit déjà acquis")
        void redeclarerConserveLeDroit() {
            // Corriger une coquille dans le nom du détenteur ne doit pas retirer silencieusement
            // le droit d'usage, ni obliger à refaire la vérification.
            redigerUnBrouillonComplet();
            rediger.declarerLaProvenance(pilote(), new RedigerQuestionnaire.CommandeProvenance(
                    "MPOC-J", Licence.SOUS_LICENCE, "Pfizer", null));
            rediger.confirmerLeDroitDUsage(pilote(), "MPOC-J");

            RedigerQuestionnaire.VueProvenance apres = rediger.declarerLaProvenance(pilote(),
                    new RedigerQuestionnaire.CommandeProvenance("MPOC-J", Licence.SOUS_LICENCE,
                            "Pfizer Inc.", null));

            assertThat(apres.source()).isEqualTo("Pfizer Inc.");
            assertThat(apres.droitDUsageConfirme()).isTrue();
        }

        @Test
        @DisplayName("un questionnaire sans provenance déclarée se publie : rien n'engage encore")
        void sansProvenanceDeclaree() {
            /*
             * Bloquer ici arrêterait la mise en service de tout questionnaire dont l'origine n'a
             * pas encore été documentée — c'est-à-dire de presque tous, au début.
             */
            redigerUnBrouillonComplet();

            assertThat(rediger.publier(pilote(), "MPOC-J")).isEqualTo(1);
        }

        @Test
        @DisplayName("un instrument libre ou à établir se publie sans confirmation")
        void regimesQuiNEngagentPas() {
            redigerUnBrouillonComplet();
            rediger.declarerLaProvenance(pilote(), new RedigerQuestionnaire.CommandeProvenance(
                    "MPOC-J", Licence.A_ETABLIR, null, null));

            assertThat(rediger.publier(pilote(), "MPOC-J")).isEqualTo(1);
            assertThat(rediger.provenances(pilote())).singleElement().satisfies(vue -> {
                assertThat(vue.licence()).isEqualTo(Licence.A_ETABLIR.name());
                assertThat(vue.libelleLicence()).isNotBlank();
                assertThat(vue.publiable()).isTrue();
            });
        }

        @Test
        @DisplayName("confirmer un droit non déclaré renvoie à la déclaration")
        void confirmationSansDeclaration() {
            redigerUnBrouillonComplet();

            assertThatThrownBy(() -> rediger.confirmerLeDroitDUsage(pilote(), "MPOC-J"))
                    .isInstanceOf(RessourceIntrouvable.class)
                    .hasMessageContaining("déclarez-la");
            assertThatThrownBy(() -> rediger.retirerLeDroitDUsage(pilote(), "MPOC-J"))
                    .isInstanceOf(RessourceIntrouvable.class);
        }

        @Test
        @DisplayName("la provenance est cloisonnée, et lisible par l'intervenante qui la présente")
        void cloisonnementEtLecture() {
            redigerUnBrouillonComplet();
            rediger.declarerLaProvenance(pilote(), new RedigerQuestionnaire.CommandeProvenance(
                    "MPOC-J", Licence.LIBRE, null, null));

            assertThat(rediger.provenances(contexte(CAPITALE, Role.ROLE_TS_INTERVENANT)))
                    .as("savoir s'il s'agit d'une échelle validée change la lecture des réponses")
                    .hasSize(1);
            assertThat(rediger.provenances(contexte(ABITIBI, Role.ROLE_TS_PILOTAGE))).isEmpty();
            assertThatThrownBy(() -> rediger.declarerLaProvenance(
                    contexte(CAPITALE, Role.ROLE_TS_INTERVENANT),
                    new RedigerQuestionnaire.CommandeProvenance("MPOC-J", Licence.LIBRE, null, null)))
                    .isInstanceOf(AccesRefuse.class);
        }
    }

    @Nested
    @DisplayName("Formulaires dynamiques (DYN-07)")
    class FormulairesDynamiques {

        @Test
        @DisplayName("la destination choisie passe à la version publiée; la précédente garde la sienne")
        void destination() {
            String code = rediger.creer(pilote(), new RedigerQuestionnaire.CommandeCreation("GRILLE-CHUTE", "Grille"));
            rediger.enregistrer(pilote(), new RedigerQuestionnaire.CommandeRedaction(code, "Grille",
                    List.of(Question.ouiNon("CHUTE", "Chute récente?", true))));
            rediger.publier(pilote(), code);

            rediger.destiner(pilote(), code, Destination.INTERVENANT);
            rediger.publier(pilote(), code);

            assertThat(rediger.consulter(pilote(), code).destination()).isEqualTo(Destination.INTERVENANT);
            assertThat(rediger.versions(pilote(), code)).extracting(VersionQuestionnaire::destination)
                    .containsExactly(Destination.USAGER, Destination.INTERVENANT);
            assertThatThrownBy(() -> rediger.destiner(contexte(CAPITALE, Role.ROLE_TS_INTERVENANT), code,
                    Destination.USAGER)).isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> rediger.destiner(pilote(), code, null)).isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("un champ tiré d'un référentiel copie ses valeurs actives, codes stables compris")
        void champReferentiel() {
            String code = rediger.creer(pilote(), new RedigerQuestionnaire.CommandeCreation("EVAL-1", "Évaluation"));
            RedigerQuestionnaire.ChampReferentiel champ = new RedigerQuestionnaire.ChampReferentiel(
                    "MODALITE", "Modalité du contact", NoteIntervention.REFERENTIEL_DU_TYPE, true);

            assertThat(rediger.referentielsUtilisables(pilote())).contains(NoteIntervention.REFERENTIEL_DU_TYPE);
            assertThat(rediger.insererUnReferentiel(pilote(), code, champ)).isEqualTo(2);

            Question modalite = rediger.consulter(pilote(), code).questions().getFirst();
            assertThat(modalite.type()).isEqualTo(TypeQuestion.CHOIX_UNIQUE);
            assertThat(modalite.obligatoire()).isTrue();
            assertThat(modalite.choix()).containsExactly(new Choix("APPEL_TELEPHONIQUE", "Appel téléphonique"),
                    new Choix("ENSEIGNEMENT", "Enseignement"));
            assertThatThrownBy(() -> rediger.insererUnReferentiel(pilote(), code, champ))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("MODALITE");
        }

        @Test
        @DisplayName("une valeur désactivée n'est plus proposée au prochain champ; la version publiée garde la sienne")
        void publicationFigee() {
            String code = rediger.creer(pilote(), new RedigerQuestionnaire.CommandeCreation("EVAL-2", "Évaluation"));
            rediger.insererUnReferentiel(pilote(), code, new RedigerQuestionnaire.ChampReferentiel(
                    "MODALITE", "Modalité", NoteIntervention.REFERENTIEL_DU_TYPE, false));
            rediger.insererUnReferentiel(pilote(), code, new RedigerQuestionnaire.ChampReferentiel(
                    "AUTRE", "Autre", NoteIntervention.REFERENTIEL_DU_TYPE, false));
            rediger.publier(pilote(), code);

            referentiels.desactiver(CAPITALE, referentiels.typeDIntervention(CAPITALE, "ENSEIGNEMENT"));

            assertThat(rediger.versions(pilote(), code).getFirst().questions().getFirst().choix()).hasSize(2);
            assertThatThrownBy(() -> rediger.insererUnReferentiel(pilote(), code,
                    new RedigerQuestionnaire.ChampReferentiel("TROISIEME", "Trois",
                            NoteIntervention.REFERENTIEL_DU_TYPE, false)))
                    .as("une seule valeur active : un choix unique en exige deux")
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> rediger.insererUnReferentiel(contexte(CAPITALE, Role.ROLE_TS_INTERVENANT),
                    code, new RedigerQuestionnaire.ChampReferentiel("X", "X", NoteIntervention.REFERENTIEL_DU_TYPE,
                            false))).isInstanceOf(AccesRefuse.class);
        }
    }
}
