package ca.vinaitsolution.telesoin.domain.identite;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.identite.QuestionsDeRecuperation.Redaction;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Questions de récupération : ce qu'elles gagent, et ce qu'elles ne déverrouillent pas.
 *
 * <p>Ces essais fixent surtout des <strong>limites</strong>. Le mécanisme est faible par nature —
 * une connaissance partagée se devine ou se trouve —, et ce qui le rend admissible n'est pas sa
 * force mais son emploi : il gage une demande que l'administration achève. Les règles ci-dessous
 * sont ce qui l'empêche de devenir autre chose.
 */
class QuestionsDeRecuperationTest {

    private static final String COMPTE = "inf.tremblay";
    private static final Instant MAINTENANT = Instant.parse("2026-08-27T12:00:00Z");

    private static final EmpreinteMotDePasse EMPREINTES = new EmpreinteMotDePasse() {
        @Override
        public String calculer(String enClair) {
            return "empreinte:" + enClair;
        }

        @Override
        public boolean correspond(String enClair, String empreinte) {
            return empreinte != null && empreinte.equals("empreinte:" + enClair);
        }
    };

    private static final List<Redaction> TROIS = List.of(
            new Redaction("Le nom de mon premier chien ?", "Filou"),
            new Redaction("Ma rue d'enfance ?", "Saint-Élie"),
            new Redaction("Mon plat préféré ?", "tourtière"));

    private static QuestionsDeRecuperation definies() {
        return QuestionsDeRecuperation.definir(COMPTE, TROIS, EMPREINTES);
    }

    @Test
    @DisplayName("la réponse n'est jamais conservée, seulement son empreinte")
    void ne_conserve_que_l_empreinte() {
        // Conservées en clair, ces réponses seraient lisibles par qui accède à la base — et elles
        // sont souvent réutilisées ailleurs.
        QuestionsDeRecuperation questions = definies();

        assertThat(questions.questions())
                .allSatisfy(q -> assertThat(q.empreinteDeLaReponse()).startsWith("empreinte:"));
        assertThat(questions.questions().toString()).doesNotContain("Filou");
    }

    @Test
    void ne_montre_que_les_enonces() {
        // C'est tout ce qu'on présente à qui demande une récupération : la question, jamais un
        // indice sur la réponse.
        assertThat(definies().enonces()).containsExactly("Le nom de mon premier chien ?",
                "Ma rue d'enfance ?", "Mon plat préféré ?");
    }

    @Test
    @DisplayName("exige au moins trois questions : une seule bonne réponse ne gage rien")
    void exige_un_nombre_minimal() {
        assertThatThrownBy(() -> QuestionsDeRecuperation.definir(COMPTE, TROIS.subList(0, 2),
                EMPREINTES))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("entre 3 et 5");
        assertThatThrownBy(() -> QuestionsDeRecuperation.definir(COMPTE, List.of(), EMPREINTES))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> QuestionsDeRecuperation.definir(COMPTE, null, EMPREINTES))
                .isInstanceOf(RegleMetierViolee.class);
    }

    @Test
    void refuse_plus_de_cinq_questions() {
        List<Redaction> six = List.of(TROIS.get(0), TROIS.get(1), TROIS.get(2),
                new Redaction("Q4 ?", "quatre"), new Redaction("Q5 ?", "cinq"),
                new Redaction("Q6 ?", "six"));

        assertThatThrownBy(() -> QuestionsDeRecuperation.definir(COMPTE, six, EMPREINTES))
                .isInstanceOf(RegleMetierViolee.class);
    }

    @Test
    void refuse_une_reponse_trop_courte() {
        // « Oui » ou « 12 » se devinent en quelques essais, et le verrou n'y suffirait pas.
        List<Redaction> courte = List.of(TROIS.get(0), TROIS.get(1),
                new Redaction("Mon chiffre ?", "7"));

        assertThatThrownBy(() -> QuestionsDeRecuperation.definir(COMPTE, courte, EMPREINTES))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("se devine");
    }

    @Test
    void refuse_deux_fois_la_meme_question() {
        // On croirait avoir trois gages là où l'on en a deux.
        List<Redaction> repetee = List.of(TROIS.get(0), TROIS.get(0), TROIS.get(2));

        assertThatThrownBy(() -> QuestionsDeRecuperation.definir(COMPTE, repetee, EMPREINTES))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("identiques");
    }

    @Test
    void refuse_une_question_sans_enonce_ou_sans_compte() {
        List<Redaction> sansEnonce = List.of(TROIS.get(0), TROIS.get(1),
                new Redaction("  ", "quelque chose"));

        assertThatThrownBy(() -> QuestionsDeRecuperation.definir(COMPTE, sansEnonce, EMPREINTES))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("énoncé");
        assertThatThrownBy(() -> QuestionsDeRecuperation.definir("  ", TROIS, EMPREINTES))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("compte");
    }

    @Test
    @DisplayName("la casse et les accents ne font pas échouer une réponse juste")
    void tolere_la_casse_et_les_accents() {
        /*
         * « Saint-Élie » et « saint elie » désignent le même village. Exiger la forme exacte ferait
         * échouer des réponses justes, et l'on réessaierait avec des variantes — ce qui consomme
         * les tentatives que le verrou compte.
         */
        QuestionsDeRecuperation questions = definies();

        assertThat(questions.concordent(List.of("FILOU", "saint elie", " Tourtière "), EMPREINTES,
                MAINTENANT)).isTrue();
    }

    @Test
    @DisplayName("toutes les réponses doivent concorder, non une majorité")
    void exige_toutes_les_reponses() {
        // Accepter deux sur trois reviendrait à retirer une question à qui cherche à deviner.
        QuestionsDeRecuperation questions = definies();

        assertThat(questions.concordent(List.of("Filou", "Saint-Élie", "pâté chinois"), EMPREINTES,
                MAINTENANT)).isFalse();
    }

    @Test
    void refuse_un_nombre_de_reponses_qui_ne_correspond_pas() {
        QuestionsDeRecuperation questions = definies();

        assertThat(questions.concordent(List.of("Filou"), EMPREINTES, MAINTENANT)).isFalse();
        assertThat(questions.concordent(null, EMPREINTES, MAINTENANT)).isFalse();
    }

    @Test
    @DisplayName("verrouille après cinq tentatives, et renvoie vers l'administration")
    void verrouille_et_oriente() {
        QuestionsDeRecuperation questions = definies();
        for (int essai = 0; essai < QuestionsDeRecuperation.ECHECS_AVANT_VERROUILLAGE; essai++) {
            questions.concordent(List.of("x", "y", "z"), EMPREINTES, MAINTENANT);
        }

        assertThat(questions.estVerrouilleA(MAINTENANT)).isTrue();
        assertThatThrownBy(() -> questions.concordent(List.of("Filou", "Saint-Élie", "tourtière"),
                EMPREINTES, MAINTENANT))
                .isInstanceOf(RegleMetierViolee.class)
                .hasMessageContaining("votre administration");
    }

    @Test
    void le_verrou_se_leve_de_lui_meme() {
        QuestionsDeRecuperation questions = definies();
        for (int essai = 0; essai < QuestionsDeRecuperation.ECHECS_AVANT_VERROUILLAGE; essai++) {
            questions.concordent(List.of("x", "y", "z"), EMPREINTES, MAINTENANT);
        }

        Instant apres = MAINTENANT.plus(QuestionsDeRecuperation.DUREE_DE_VERROUILLAGE)
                .plusSeconds(1);

        assertThat(questions.estVerrouilleA(apres)).isFalse();
        assertThat(questions.concordent(List.of("Filou", "Saint-Élie", "tourtière"), EMPREINTES,
                apres)).isTrue();
    }

    @Test
    void une_reussite_efface_les_tentatives_accumulees() {
        QuestionsDeRecuperation questions = definies();
        questions.concordent(List.of("x", "y", "z"), EMPREINTES, MAINTENANT);

        questions.concordent(List.of("Filou", "Saint-Élie", "tourtière"), EMPREINTES, MAINTENANT);

        assertThat(questions.echecsConsecutifs()).isZero();
        assertThat(questions.verrouilleJusqua()).isNull();
    }

    @Test
    void se_reconstitue_avec_son_verrou() {
        QuestionsDeRecuperation questions = definies();
        for (int essai = 0; essai < QuestionsDeRecuperation.ECHECS_AVANT_VERROUILLAGE; essai++) {
            questions.concordent(List.of("x", "y", "z"), EMPREINTES, MAINTENANT);
        }

        QuestionsDeRecuperation relues = QuestionsDeRecuperation.reconstituer(COMPTE,
                questions.questions(), questions.echecsConsecutifs(), questions.verrouilleJusqua());

        // Le verrou survit au redémarrage : sinon il suffirait d'attendre un déploiement.
        assertThat(relues.estVerrouilleA(MAINTENANT)).isTrue();
        assertThat(relues.identifiantCompte()).isEqualTo(COMPTE);
    }

    @Test
    void se_reconstitue_sans_question_enregistree() {
        QuestionsDeRecuperation relues = QuestionsDeRecuperation.reconstituer(COMPTE, null, 0, null);

        assertThat(relues.questions()).isEmpty();
        assertThat(relues.enonces()).isEmpty();
    }

    @Test
    @DisplayName("les deux formes d'absence sont gardées, pour chaque champ")
    void garde_le_nul_comme_la_chaine_vide() {
        /*
         * « null » vient d'un appel, la chaîne vide d'un formulaire. N'éprouver qu'une des deux
         * laisse l'autre sans garde — et c'est presque toujours celle qui survient en production,
         * puisqu'elle vient du code plutôt que de l'écran.
         */
        assertThatThrownBy(() -> new QuestionsDeRecuperation.Question(null, "empreinte:x"))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("énoncé");
        assertThatThrownBy(() -> new QuestionsDeRecuperation.Question("Q ?", null))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("ne gage rien");
        assertThatThrownBy(() -> new QuestionsDeRecuperation.Question("Q ?", "  "))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("ne gage rien");
        assertThatThrownBy(() -> QuestionsDeRecuperation.definir(null, TROIS, EMPREINTES))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("compte");
    }

    @Test
    void tolere_un_enonce_absent_a_la_redaction() {
        // Un énoncé nul arrive d'un appel mal formé ; il doit être refusé comme une chaîne vide,
        // non provoquer une rupture qui masquerait la vraie cause.
        List<Redaction> sansEnonce = List.of(TROIS.get(0), TROIS.get(1),
                new Redaction(null, "quelque chose"));

        assertThatThrownBy(() -> QuestionsDeRecuperation.definir(COMPTE, sansEnonce, EMPREINTES))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("énoncé");
    }

    @Test
    void une_reponse_absente_ne_concorde_pas_et_ne_rompt_pas() {
        // Un champ laissé vide arrive au serveur comme une valeur nulle : il doit compter comme
        // une réponse fausse, non faire échouer la demande sur une exception technique.
        QuestionsDeRecuperation questions = definies();

        assertThat(questions.concordent(java.util.Arrays.asList(null, "Saint-Élie", "tourtière"),
                EMPREINTES, MAINTENANT)).isFalse();
    }

    @Test
    void ne_se_laisse_pas_modifier_apres_construction() {
        assertThatThrownBy(() -> definies().questions().clear())
                .isInstanceOf(UnsupportedOperationException.class);
    }
}
