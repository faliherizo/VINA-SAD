package ca.vinaitsolution.telesoin.domain.protocole;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.questionnaire.Choix;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Ce qu'une version publiée refuse d'être.
 *
 * <p>Une version publiée est <strong>immuable et référencée par des épisodes de suivi</strong> :
 * elle ne se corrige pas, on en publie une suivante. Ses invariantes ne se rattrapent donc jamais
 * après coup — d'où l'intérêt de les éprouver une à une, plutôt que de constater à l'usage qu'une
 * version sans paramètre a été figée et que trois cents usagers y sont rattachés.
 */
class InvariantesPubliablesTest {

    private static final IdentifiantEtablissement CAPITALE = new IdentifiantEtablissement("SQ-CN");
    private static final Instant MAINTENANT = Instant.parse("2026-08-21T12:00:00Z");

    private static ParametreSuivi parametre() {
        return new ParametreSuivi(
                ca.vinaitsolution.telesoin.domain.protocole.Parametre.SATURATION_OXYGENE,
                Duration.ofHours(24), Duration.ofHours(6), Seuil.auMoins(92));
    }

    private static VersionPubliee version(int numero, List<ParametreSuivi> parametres,
                                          String auteur, Instant publieeA) {
        return new VersionPubliee("MPOC", numero, CAPITALE, "MPOC — suivi à domicile",
                parametres, List.of(), List.of(), publieeA, auteur);
    }

    @Nested
    @DisplayName("Version publiée")
    class Publication {

        @Test
        @DisplayName("elle suit au moins un paramètre : sans quoi elle n'observe rien")
        void exigeUnParametre() {
            assertThatThrownBy(() -> version(1, List.of(), "dr.gagnon", MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("au moins un paramètre");
            assertThatThrownBy(() -> version(1, null, "dr.gagnon", MAINTENANT))
                    .as("une liste absente vaut une liste vide, et se refuse pareillement")
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("elle nomme son auteur : la traçabilité l'exige")
        void exigeUnAuteur() {
            assertThatThrownBy(() -> version(1, List.of(parametre()), null, MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("traçabilité");
            assertThatThrownBy(() -> version(1, List.of(parametre()), "   ", MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("elle porte sa date de publication et son établissement")
        void exigeDateEtEtablissement() {
            assertThatThrownBy(() -> version(1, List.of(parametre()), "dr.gagnon", null))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("date de publication");
            assertThatThrownBy(() -> new VersionPubliee("MPOC", 1, null, "MPOC",
                    List.of(parametre()), List.of(), List.of(), MAINTENANT, "dr.gagnon"))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("établissement");
        }

        @Test
        @DisplayName("le numéro de version commence à 1")
        void exigeUnNumeroPlausible() {
            assertThatThrownBy(() -> version(0, List.of(parametre()), "dr.gagnon", MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("commence à 1");
            assertThat(version(1, List.of(parametre()), "dr.gagnon", MAINTENANT).numeroVersion())
                    .isEqualTo(1);
        }

        @Test
        @DisplayName("elle porte un code")
        void exigeUnCode() {
            assertThatThrownBy(() -> new VersionPubliee(" ", 1, CAPITALE, "MPOC",
                    List.of(parametre()), List.of(), List.of(), MAINTENANT, "dr.gagnon"))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("code du protocole");
        }

        @Test
        @DisplayName("ses listes sont recopiées : la version figée ne suit pas son brouillon")
        void recopieSesListes() {
            /*
             * C'est ce qui rend la version réellement immuable. Sans copie, modifier la liste
             * passée au constructeur modifierait après coup une version que des épisodes de suivi
             * référencent déjà — une correction rétroactive et silencieuse.
             */
            List<ParametreSuivi> mutable = new java.util.ArrayList<>(List.of(parametre()));
            VersionPubliee publiee = version(1, mutable, "dr.gagnon", MAINTENANT);

            mutable.clear();

            assertThat(publiee.parametres()).hasSize(1);
            assertThatThrownBy(() -> publiee.parametres().clear())
                    .isInstanceOf(UnsupportedOperationException.class);
        }
    }

    @Nested
    @DisplayName("Option de réponse")
    class OptionDeReponse {

        @Test
        @DisplayName("son code est normalisé plutôt que refusé pour un détail de saisie")
        void normaliseLeCode() {
            /*
             * Majuscules et traits bas sont appliqués, non exigés : refuser « oui non » pour une
             * espace ferait buter le pilote clinique sur une contrainte de machine là où la
             * plateforme sait très bien la satisfaire elle-même.
             */
            assertThat(new Choix("oui non", "Oui").code()).isEqualTo("OUI_NON");
            assertThat(new Choix("  oui  ", "Oui").code()).isEqualTo("OUI");
        }

        @Test
        @DisplayName("mais un caractère qu'aucune normalisation ne sauve est refusé")
        void refuseUnCodeInmachinable() {
            /*
             * Le code voyage vers un dossier clinique tiers : un accent ou une ponctuation s'y
             * transporte mal, et la normalisation ne peut pas deviner ce qu'on voulait écrire.
             */
            assertThatThrownBy(() -> new Choix("élan", "Élan"))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("majuscules");
            assertThatThrownBy(() -> new Choix("oui!", "Oui"))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new Choix(" ", "Oui"))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("obligatoire");
        }

        @Test
        @DisplayName("son libellé est ce que la personne lit : il ne peut pas manquer")
        void exigeUnLibelle() {
            assertThatThrownBy(() -> new Choix("OUI", "  "))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("libellé");
        }
    }
}
