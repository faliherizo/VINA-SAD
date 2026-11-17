package ca.vinaitsolution.telesoin.application.assistance;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.assistance.DepotAide;
import ca.vinaitsolution.telesoin.domain.assistance.GuideDeLApplication;
import ca.vinaitsolution.telesoin.domain.assistance.QuestionDUsage;
import ca.vinaitsolution.telesoin.domain.assistance.ReponseDUsage;
import ca.vinaitsolution.telesoin.domain.assistance.SectionDAide;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Guide d'usage — ce que le cas d'utilisation laisse voir au guide.
 *
 * <p>Il n'a aucun dépôt clinique, et c'est la garantie plutôt qu'une simplification : il ne peut pas
 * divulguer ce qu'il n'a pas les moyens d'aller chercher. Ce qui se vérifie ici est l'autre moitié —
 * le mode d'emploi transmis est <strong>filtré sur ce que la personne peut réellement ouvrir</strong>.
 *
 * <p>Un mode d'emploi qui décrirait des écrans inaccessibles serait pire qu'incomplet : la personne
 * les chercherait, ne les trouverait pas, et conclurait à une panne — puisque l'aide affirme qu'ils
 * existent.
 */
class PoserUneQuestionDUsageTest {

    private static final Clock HORLOGE =
            Clock.fixed(Instant.parse("2026-08-25T12:00:00Z"), ZoneOffset.UTC);

    private static final SectionDAide POUR_LE_PILOTE = new SectionDAide("Publier un protocole",
            "Pilote clinique", List.of(Role.ROLE_TS_PILOTAGE), "Écran Protocoles.");
    private static final SectionDAide POUR_LE_MAGASIN = new SectionDAide("Mettre un appareil en "
            + "service", "Magasinier", List.of(Role.ROLE_TS_PARC), "Écran Parc.");
    private static final SectionDAide POUR_TOUS = new SectionDAide("Les appels sont-ils "
            + "enregistrés ?", "Tout le monde", List.of(), "Jamais.");

    /** Guide-espion : il ne répond rien d'intéressant, il retient ce qu'on lui a montré. */
    private static final class GuideEspion implements GuideDeLApplication {
        private QuestionDUsage recue;

        @Override
        public ReponseDUsage repondre(QuestionDUsage question) {
            this.recue = question;
            return ReponseDUsage.expliquee("Réponse", List.of("Publier un protocole"));
        }

        @Override
        public String signature() {
            return "Guide d'essai";
        }

        @Override
        public boolean transmetHorsDuParc() {
            return false;
        }
    }

    private static DepotAide modeDEmploi() {
        return () -> List.of(POUR_LE_PILOTE, POUR_LE_MAGASIN, POUR_TOUS);
    }

    private static ContexteAutorisation contexte(Role... roles) {
        return new ContexteAutorisation("une.personne",
                IdentifiantEtablissement.capitaleNationale(), Set.of(), Set.of(roles));
    }

    @Test
    @DisplayName("ne montre au guide que le mode d'emploi des écrans qu'on peut ouvrir")
    void filtre_le_mode_d_emploi_sur_les_habilitations() {
        GuideEspion guide = new GuideEspion();
        new PoserUneQuestionDUsage(guide, modeDEmploi(), HORLOGE)
                .executer(contexte(Role.ROLE_TS_PILOTAGE), "Comment publier un protocole ?");

        assertThat(guide.recue.modeDEmploi())
                .extracting(SectionDAide::titre)
                .containsExactly("Publier un protocole", "Les appels sont-ils enregistrés ?");
    }

    @Test
    @DisplayName("garde ce qui vaut pour tout le monde, même sans rôle correspondant")
    void conserve_les_sections_sans_role() {
        // Les questions courantes ne nomment aucun métier. Les écarter faute de rôle déclaré
        // priverait chacun de ce qui vaut pour tous.
        GuideEspion guide = new GuideEspion();
        new PoserUneQuestionDUsage(guide, modeDEmploi(), HORLOGE)
                .executer(contexte(Role.ROLE_TS_EXTRACTION), "Les appels sont-ils enregistrés ?");

        assertThat(guide.recue.modeDEmploi())
                .extracting(SectionDAide::titre)
                .containsExactly("Les appels sont-ils enregistrés ?");
    }

    @Test
    @DisplayName("nomme le métier de la personne, pour que le guide lui parle dans ses mots")
    void transmet_le_metier_du_demandeur() {
        GuideEspion guide = new GuideEspion();
        new PoserUneQuestionDUsage(guide, modeDEmploi(), HORLOGE)
                .executer(contexte(Role.ROLE_TS_PARC), "Comment récupérer un appareil ?");

        assertThat(guide.recue.metierDemandeur()).contains("magasinière");
    }

    @Test
    @DisplayName("chaque rôle donne au guide un métier lisible et distinct des autres")
    void chaque_role_a_son_metier() {
        java.util.Set<String> metiers = new java.util.HashSet<>();
        for (Role role : Role.values()) {
            GuideEspion guide = new GuideEspion();
            new PoserUneQuestionDUsage(guide, modeDEmploi(), HORLOGE)
                    .executer(contexte(role), "Comment fait-on ?");

            String metier = guide.recue.metierDemandeur();
            assertThat(metier).as(role.name()).isNotBlank().isNotEqualTo("une personne autorisée");
            metiers.add(metier);
        }
        assertThat(metiers).hasSize(Role.values().length);
    }

    @Test
    @DisplayName("nomme prudemment celui dont on ne connaît aucun rôle")
    void tolere_une_personne_sans_role() {
        // Une session sans rôle n'est pas censée exister, mais un guide qui échoue là-dessus
        // afficherait une panne pour une question de mode d'emploi.
        GuideEspion guide = new GuideEspion();
        new PoserUneQuestionDUsage(guide, modeDEmploi(), HORLOGE)
                .executer(contexte(), "Comment fait-on ?");

        assertThat(guide.recue.metierDemandeur()).isEqualTo("une personne autorisée");
    }

    @Test
    @DisplayName("rend la réponse, sa provenance et la signature de qui a répondu")
    void rend_ce_que_l_ecran_affiche() {
        var vue = new PoserUneQuestionDUsage(new GuideEspion(), modeDEmploi(), HORLOGE)
                .executer(contexte(Role.ROLE_TS_PILOTAGE), "Comment publier un protocole ?");

        assertThat(vue.texte()).isEqualTo("Réponse");
        assertThat(vue.sources()).containsExactly("Publier un protocole");
        assertThat(vue.issue()).isEqualTo("EXPLIQUEE");
        // La signature dit qui a répondu, et si quelque chose est sorti du parc.
        assertThat(vue.signature()).isEqualTo("Guide d'essai");
    }

    @Test
    @DisplayName("date la question à l'horloge injectée, jamais à celle du système")
    void date_la_question_a_l_horloge_injectee() {
        GuideEspion guide = new GuideEspion();
        new PoserUneQuestionDUsage(guide, modeDEmploi(), HORLOGE)
                .executer(contexte(Role.ROLE_TS_PILOTAGE), "Comment publier ?");

        assertThat(guide.recue.maintenant()).isEqualTo(Instant.parse("2026-08-25T12:00:00Z"));
    }
}
