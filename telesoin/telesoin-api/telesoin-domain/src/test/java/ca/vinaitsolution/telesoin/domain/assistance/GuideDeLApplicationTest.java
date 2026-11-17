package ca.vinaitsolution.telesoin.domain.assistance;

import ca.vinaitsolution.telesoin.domain.documentation.SectionDAide;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Ce que le guide d'usage peut recevoir, et ce qu'on accepte qu'il rende.
 *
 * <p>Ces invariants ne sont pas des précautions de style : ils sont la seule chose qui empêche un
 * guide — local ou confié à un modèle — de faire dire au mode d'emploi ce qu'il ne dit pas. Ils
 * vivent dans le domaine parce qu'ils doivent tenir quelle que soit l'implantation, y compris celle
 * qu'on écrira dans six mois sans relire ce fichier.
 */
class GuideDeLApplicationTest {

    private static final Instant MAINTENANT = Instant.parse("2026-08-25T12:00:00Z");

    @Nested
    @DisplayName("Section du mode d'emploi")
    class Section {

        @Test
        void porte_un_titre_et_un_contenu() {
            SectionDAide section = new SectionDAide("Escalader une alerte", "Intervenante",
                    List.of(Role.ROLE_TS_INTERVENANT), "Le bouton Escalader demande un motif.");

            assertThat(section.titre()).isEqualTo("Escalader une alerte");
            assertThat(section.contenu()).contains("motif");
        }

        @Test
        void refuse_une_section_sans_titre() {
            // Une section sans titre ne peut pas être citée en source, et une réponse qui ne cite
            // rien n'est pas vérifiable.
            assertThatThrownBy(() -> new SectionDAide(" ", "Intervenante", List.of(), "texte"))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("titre");
            assertThatThrownBy(() -> new SectionDAide(null, "Intervenante", List.of(), "texte"))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        void refuse_une_section_vide() {
            assertThatThrownBy(() -> new SectionDAide("Titre", "Qui", List.of(), " "))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("n'aide personne");
            assertThatThrownBy(() -> new SectionDAide("Titre", "Qui", List.of(), null))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        void s_adresse_a_tout_le_monde_lorsqu_elle_ne_nomme_aucun_role() {
            // C'est le cas des questions courantes. Les écarter faute de rôle déclaré priverait
            // chacun de ce qui vaut pour tous.
            SectionDAide pourTous = new SectionDAide("Les appels sont-ils enregistrés ?", "Tous",
                    List.of(), "Jamais.");

            assertThat(pourTous.concerne(Role.ROLE_TS_PARC)).isTrue();
            assertThat(pourTous.concerne(Role.ROLE_TS_USAGER)).isTrue();
        }

        @Test
        void ne_concerne_que_les_metiers_qu_elle_nomme() {
            SectionDAide pourLePilote = new SectionDAide("Publier un protocole", "Pilote",
                    List.of(Role.ROLE_TS_PILOTAGE), "Écran Protocoles.");

            assertThat(pourLePilote.concerne(Role.ROLE_TS_PILOTAGE)).isTrue();
            assertThat(pourLePilote.concerne(Role.ROLE_TS_PARC)).isFalse();
        }

        @Test
        void tolere_une_liste_de_roles_absente_sans_rompre() {
            assertThat(new SectionDAide("Titre", "Qui", null, "texte").roles()).isEmpty();
        }

        @Test
        void ne_se_laisse_pas_modifier_apres_construction() {
            // Une section dont la liste de rôles resterait modifiable laisserait un appelant
            // élargir l'audience d'un mode d'emploi après coup, sans que rien ne le trace.
            List<Role> mutable = new ArrayList<>(List.of(Role.ROLE_TS_PILOTAGE));
            SectionDAide section = new SectionDAide("Titre", "Qui", mutable, "texte");

            mutable.add(Role.ROLE_TS_PARC);

            assertThat(section.roles()).containsExactly(Role.ROLE_TS_PILOTAGE);
        }
    }

    @Nested
    @DisplayName("Question sur l'usage")
    class Question {

        private QuestionDUsage question(String texte) {
            return new QuestionDUsage(texte, "une intervenante", List.of(), MAINTENANT);
        }

        @Test
        void retient_la_question_elaguee() {
            assertThat(question("  Comment escalader ?  ").question())
                    .isEqualTo("Comment escalader ?");
        }

        @Test
        void refuse_une_question_vide() {
            assertThatThrownBy(() -> question(" "))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("obligatoire");
            assertThatThrownBy(() -> question(null)).isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        void refuse_une_question_demesuree() {
            // Au-delà, ce n'est plus une question sur l'outil : c'est un récit, et il appelle une
            // personne plutôt qu'un guide.
            assertThatThrownBy(() -> question("a".repeat(QuestionDUsage.LONGUEUR_MAXIMALE + 1)))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("dépasse");
            assertThat(question("a".repeat(QuestionDUsage.LONGUEUR_MAXIMALE)).question())
                    .hasSize(QuestionDUsage.LONGUEUR_MAXIMALE);
        }

        @Test
        void exige_l_instant_de_la_question() {
            assertThatThrownBy(
                    () -> new QuestionDUsage("Comment ?", "une intervenante", List.of(), null))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("instant");
        }

        @Test
        void tolere_un_mode_d_emploi_absent_sans_rompre() {
            // Un mode d'emploi vide doit conduire le guide à dire qu'il ne trouve pas, non à
            // échouer : l'écran afficherait alors une panne pour une absence de contenu.
            assertThat(new QuestionDUsage("Comment ?", "une intervenante", null, MAINTENANT)
                    .modeDEmploi()).isEmpty();
        }

        @Test
        void n_a_aucun_champ_ou_loger_un_dossier() {
            /*
             * Ce n'est pas une consigne mais une propriété de la structure, et c'est ce qui permet
             * d'ouvrir ce guide à l'équipe soignante. Le vérifier par réflexion tient la promesse
             * exécutable : ajouter un champ « usager » ferait échouer cet essai avant que qui que
             * ce soit n'ait à s'en apercevoir.
             */
            assertThat(QuestionDUsage.class.getRecordComponents())
                    .extracting(composant -> composant.getName())
                    .containsExactlyInAnyOrder("question", "metierDemandeur", "modeDEmploi",
                            "maintenant");
        }
    }

    @Nested
    @DisplayName("Réponse du guide")
    class Reponse {

        @Test
        void une_explication_cite_ses_sources() {
            ReponseDUsage reponse = ReponseDUsage.expliquee("Le bouton Escalader.",
                    List.of("Suivre sa cohorte"));

            assertThat(reponse.issue()).isEqualTo(ReponseDUsage.Issue.EXPLIQUEE);
            assertThat(reponse.sources()).containsExactly("Suivre sa cohorte");
        }

        @Test
        void une_explication_sans_source_est_refusee_a_la_construction() {
            /*
             * Il n'existe aucun état du programme où le guide puisse rendre une explication sans
             * provenance. Le refuser en aval aurait laissé la possibilité d'un chemin qui l'oublie ;
             * le refuser ici la retire.
             */
            assertThatThrownBy(() -> ReponseDUsage.expliquee("Le bouton Escalader.", List.of()))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("tirée d'ailleurs");
            assertThatThrownBy(() -> new ReponseDUsage("texte", null,
                    ReponseDUsage.Issue.EXPLIQUEE))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        void ne_pas_trouver_ne_cite_rien_et_c_est_normal() {
            ReponseDUsage reponse = ReponseDUsage.introuvable("Le mode d'emploi ne dit rien.");

            assertThat(reponse.issue()).isEqualTo(ReponseDUsage.Issue.INTROUVABLE);
            assertThat(reponse.sources()).isEmpty();
        }

        @Test
        void refuser_une_question_de_soin_ne_cite_rien_non_plus() {
            // Un refus n'explique pas : citer une section donnerait à croire que le mode d'emploi
            // traite la question, alors qu'il la décline.
            ReponseDUsage reponse = ReponseDUsage.horsSujetClinique("Cela revient au jugement "
                    + "clinique.");

            assertThat(reponse.issue()).isEqualTo(ReponseDUsage.Issue.HORS_SUJET_CLINIQUE);
            assertThat(reponse.sources()).isEmpty();
        }

        @Test
        void refuse_une_reponse_vide() {
            assertThatThrownBy(() -> ReponseDUsage.introuvable(" "))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("n'est pas une réponse");
            assertThatThrownBy(() -> ReponseDUsage.introuvable(null))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        void ne_se_laisse_pas_modifier_apres_construction() {
            List<String> mutable = new ArrayList<>(List.of("Suivre sa cohorte"));
            ReponseDUsage reponse = ReponseDUsage.expliquee("texte", mutable);

            mutable.add("Section inventée");

            assertThat(reponse.sources()).containsExactly("Suivre sa cohorte");
        }
    }

    @Nested
    @DisplayName("Indisponibilité")
    class Indisponibilite {

        @Test
        void porte_son_motif_et_sa_cause() {
            // L'écran n'affiche pas ce message, mais le journal le garde : sans cause, une panne
            // de guide se diagnostique en devinant.
            Exception cause = new IllegalStateException("quota");
            GuideIndisponible avecCause = new GuideIndisponible("Le guide n'a pas répondu.", cause);

            assertThat(avecCause).hasMessage("Le guide n'a pas répondu.").hasCause(cause);
            assertThat(new GuideIndisponible("Sans cause.")).hasMessage("Sans cause.").hasNoCause();
        }
    }
}
