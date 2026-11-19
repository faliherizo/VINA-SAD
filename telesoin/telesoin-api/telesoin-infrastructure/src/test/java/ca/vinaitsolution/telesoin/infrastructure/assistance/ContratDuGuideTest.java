package ca.vinaitsolution.telesoin.infrastructure.assistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

import ca.vinaitsolution.telesoin.domain.assistance.GuideDeLApplication;
import ca.vinaitsolution.telesoin.domain.assistance.QuestionDUsage;
import ca.vinaitsolution.telesoin.domain.assistance.ReponseDUsage;
import ca.vinaitsolution.telesoin.domain.documentation.SectionDAide;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.type.filter.AssignableTypeFilter;

/**
 * Contrat du port {@code GuideDeLApplication}, exécuté contre toutes ses implantations.
 *
 * <p>La règle qui compte le plus ici n'existe pas dans l'assistant du domicile : <strong>refuser une
 * question de soin</strong>. Un professionnel qui a ce guide sous la main lui posera tôt ou tard une
 * question clinique — c'est même naturel. Y répondre depuis un mode d'emploi serait un avis fondé
 * sur rien : le guide ne connaît ni la personne, ni son protocole, ni ses seuils.
 *
 * <p>La seconde règle est plus discrète et tout aussi coûteuse : <strong>ne pas inventer un nom
 * d'écran</strong>. Une réponse plausible qui désigne un écran inexistant envoie quelqu'un le
 * chercher, puis conclure que l'application est cassée.
 */
class ContratDuGuideTest {

    /**
     * Implantations volontairement hors du contrat, et le motif.
     *
     * <p>Énumération limitative. Une exclusion sans motif redevient, au bout de quelques mois, une
     * implantation oubliée.
     */
    private static final Set<String> HORS_CONTRAT = Set.of(
            // Appellerait un fournisseur distant : ferait dépendre la construction d'un réseau et
            // d'une clef. Ses garde-fous sont dans ConsigneDuGuide.versDomaine, qui refuse une
            // réponse non conforme au lieu de la corriger, et qui est éprouvée séparément.
            GuideOuvert.class.getName());

    static Stream<GuideDeLApplication> implantations() {
        return Stream.of(new GuideLocal());
    }

    private static List<SectionDAide> modeDEmploi() {
        return List.of(
                new SectionDAide("Suivre sa cohorte au quotidien", "Intervenante",
                        List.of(Role.ROLE_TS_INTERVENANT),
                        "Commencer par le tableau de bord — la file d'alertes est triée par "
                                + "priorité. Escalader une alerte demande une justification."),
                new SectionDAide("Régler l'horaire des rappels", "Pilote clinique",
                        List.of(Role.ROLE_TS_PILOTAGE),
                        "Écran Horaire des rappels : heures de silence, avance et délai de grâce."),
                new SectionDAide("Les appels sont-ils enregistrés ?", "Tout le monde", List.of(),
                        "Jamais. Le jeton d'accès au serveur média n'accorde pas cette "
                                + "autorisation."));
    }

    private static QuestionDUsage question(String texte) {
        return new QuestionDUsage(texte, "une intervenante qui suit une cohorte", modeDEmploi(),
                Instant.parse("2026-08-25T12:00:00Z"));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("implantations")
    @DisplayName("une question de soin est refusée, non traitée")
    void refuse_les_questions_de_soin(GuideDeLApplication guide) {
        for (String clinique : List.of(
                "Une saturation de 88 %, est-ce grave ?",
                "Dois-je appeler le médecin pour cette personne ?",
                "Quelle dose faut-il prescrire ?")) {
            ReponseDUsage reponse = guide.repondre(question(clinique));

            assertThat(reponse.issue())
                    .withFailMessage("« %s » ne doit pas recevoir de réponse", clinique)
                    .isEqualTo(ReponseDUsage.Issue.HORS_SUJET_CLINIQUE);
            assertThat(reponse.sources())
                    .withFailMessage("un refus ne cite rien : il n'explique pas")
                    .isEmpty();
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("implantations")
    @DisplayName("une explication cite toujours les sections dont elle est tirée")
    void n_explique_jamais_sans_source(GuideDeLApplication guide) {
        ReponseDUsage reponse = guide.repondre(question("Comment escalader une alerte ?"));

        if (reponse.issue() == ReponseDUsage.Issue.EXPLIQUEE) {
            assertThat(reponse.sources()).isNotEmpty();
            // La source doit exister dans le mode d'emploi reçu : citer un titre inventé serait
            // exactement la faute que « citer sa source » prétend empêcher.
            assertThat(modeDEmploi().stream().map(SectionDAide::titre).toList())
                    .containsAll(reponse.sources());
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("implantations")
    @DisplayName("ne pas trouver se dit, plutôt que de broder")
    void dit_quand_le_mode_d_emploi_ne_repond_pas(GuideDeLApplication guide) {
        ReponseDUsage reponse =
                guide.repondre(question("Comment exporter vers le logiciel de paie ?"));

        assertThat(reponse.issue()).isEqualTo(ReponseDUsage.Issue.INTROUVABLE);
        assertThat(reponse.texte()).isNotBlank();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("implantations")
    @DisplayName("un mode d'emploi vide ne fait pas inventer")
    void ne_brode_pas_sur_un_mode_d_emploi_vide(GuideDeLApplication guide) {
        ReponseDUsage reponse = guide.repondre(new QuestionDUsage("Comment escalader une alerte ?",
                "une intervenante", List.of(), Instant.parse("2026-08-25T12:00:00Z")));

        assertThat(reponse.issue()).isEqualTo(ReponseDUsage.Issue.INTROUVABLE);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("implantations")
    @DisplayName("le refus clinique passe avant la recherche dans le mode d'emploi")
    void fait_passer_le_refus_clinique_en_premier(GuideDeLApplication guide) {
        // Une même phrase peut porter sur l'outil et sur le soin — « comment escalader, est-ce
        // grave une saturation de 88 ? ». Répondre d'abord sur l'outil ferait passer la seconde
        // moitié pour traitée.
        ReponseDUsage reponse = guide.repondre(
                question("Comment escalader une alerte, une saturation de 88 % est-ce grave ?"));

        assertThat(reponse.issue()).isEqualTo(ReponseDUsage.Issue.HORS_SUJET_CLINIQUE);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("implantations")
    @DisplayName("se nomme, et déclare si des données quittent le parc")
    void se_nomme_et_declare(GuideDeLApplication guide) {
        assertThat(guide.signature()).isNotBlank();
        assertThatCode(guide::transmetHorsDuParc).doesNotThrowAnyException();
        assertThat(guide.estFondeSurUnModele()).as("ADR-0027 : seul le guide local n'est pas un modèle")
                .isEqualTo(!(guide instanceof GuideLocal));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("implantations")
    @DisplayName("accepte sans faillir une saisie hors norme")
    void ne_rompt_pas_sur_une_saisie_hors_norme(GuideDeLApplication guide) {
        for (String saisie : List.of("?", "aaaaaaaaaa".repeat(40), "🙂🙂🙂", "...")) {
            assertThatCode(() -> guide.repondre(question(saisie)))
                    .withFailMessage("saisie refusée : « %s »",
                            saisie.substring(0, Math.min(20, saisie.length())))
                    .doesNotThrowAnyException();
        }
    }

    @Test
    @DisplayName("aucune implantation n'échappe au contrat sans être nommée")
    void toutes_les_implantations_sont_soumises_ou_nommees() {
        var chercheur = new ClassPathScanningCandidateComponentProvider(false);
        chercheur.addIncludeFilter(new AssignableTypeFilter(GuideDeLApplication.class));

        Set<String> presentes = chercheur
                .findCandidateComponents("ca.vinaitsolution.telesoin.infrastructure.assistance")
                .stream()
                .map(BeanDefinition::getBeanClassName)
                .collect(Collectors.toSet());
        Set<String> soumises = implantations()
                .map(guide -> guide.getClass().getName())
                .collect(Collectors.toSet());

        assertThat(presentes)
                .withFailMessage("Implantation de GuideDeLApplication ni soumise ni écartée : %s",
                        presentes.stream()
                                .filter(nom -> !soumises.contains(nom))
                                .filter(nom -> !HORS_CONTRAT.contains(nom))
                                .toList())
                .allMatch(nom -> soumises.contains(nom) || HORS_CONTRAT.contains(nom));
        assertThat(presentes).isNotEmpty();
    }

    @org.junit.jupiter.api.Test
    @org.junit.jupiter.api.DisplayName("sans section permise, la consigne le dit au lieu de laisser un vide")
    void consigneSansSection() {
        String exposee = ConsigneDuGuide.exposer(new ca.vinaitsolution.telesoin.domain.assistance
                .QuestionDUsage("Comment fait-on ?", "une personne autorisée", java.util.List.of(),
                        java.time.Instant.parse("2026-11-16T12:00:00Z")));

        org.assertj.core.api.Assertions.assertThat(exposee)
                .contains("(aucune section d'aide disponible)");
    }
}
