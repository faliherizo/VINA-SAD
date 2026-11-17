package ca.vinaitsolution.telesoin.domain.tenant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Invariantes du registre des locataires.
 *
 * <p>Deux propriétés s'y jouent, et aucune ne se rattrape après coup : le code est immuable — il est
 * recopié dans chaque ligne de chaque table — et un établissement se suspend, il ne se supprime pas.
 */
class EtablissementTest {

    private static final IdentifiantEtablissement CAPITALE = new IdentifiantEtablissement("SQ-CN");
    private static final Instant MAINTENANT = Instant.parse("2026-08-21T12:00:00Z");

    private static Etablissement inscrit() {
        return Etablissement.inscrire(CAPITALE, "Santé Québec — Capitale-Nationale",
                "exploitation", MAINTENANT);
    }

    @Nested
    @DisplayName("Ce qu'un établissement refuse d'être")
    class Invariantes {

        @Test
        @DisplayName("il porte un nom : un code seul ne se reconnaît pas dans une liste")
        void exigeUnNom() {
            assertThatThrownBy(() -> Etablissement.inscrire(CAPITALE, "  ", "exploitation", MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("porte un nom");
        }

        @Test
        @DisplayName("il porte qui l'a inscrit : ouvrir un locataire n'est pas un geste anonyme")
        void exigeSonAuteur() {
            assertThatThrownBy(() -> Etablissement.inscrire(CAPITALE, "Capitale", " ", MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("qui l'a inscrit");
        }

        @Test
        @DisplayName("il porte son identifiant et sa date d'inscription")
        void exigeLIdentifiantEtLaDate() {
            assertThatThrownBy(() -> Etablissement.inscrire(null, "Capitale", "exploitation", MAINTENANT))
                    .isInstanceOf(NullPointerException.class);
            assertThatThrownBy(() -> Etablissement.inscrire(CAPITALE, "Capitale", "exploitation", null))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("date d'inscription");
        }

        @Test
        @DisplayName("le nom et l'auteur sont débarrassés de leurs espaces de bord")
        void netToieLesBords() {
            Etablissement etablissement =
                    Etablissement.inscrire(CAPITALE, "  Capitale  ", "  exploitation  ", MAINTENANT);

            assertThat(etablissement.nom()).isEqualTo("Capitale");
            assertThat(etablissement.inscritPar()).isEqualTo("exploitation");
        }
    }

    @Nested
    @DisplayName("Cycle de vie")
    class CycleDeVie {

        @Test
        @DisplayName("un établissement naît actif")
        void naitActif() {
            assertThat(inscrit().actif()).isTrue();
        }

        @Test
        @DisplayName("il se suspend, et se réactive")
        void seSuspendEtSeReactive() {
            Etablissement suspendu = inscrit().suspendre();
            assertThat(suspendu.actif()).isFalse();
            assertThat(suspendu.reactiver().actif()).isTrue();
        }

        @Test
        @DisplayName("suspendre deux fois est un défaut de manœuvre, non une opération neutre")
        void refuseUneDoubleSuspension() {
            assertThatThrownBy(() -> inscrit().suspendre().suspendre())
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("déjà suspendu");
            assertThatThrownBy(() -> inscrit().reactiver())
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("déjà actif");
        }

        @Test
        @DisplayName("la suspension conserve le code, la date et l'auteur d'inscription")
        void conserveSonHistoire() {
            /*
             * Suspendre n'est pas supprimer : les dossiers d'un établissement qui quitte la
             * plateforme restent soumis à des délais de conservation. Effacer sa ligne les rendrait
             * orphelins sans les effacer eux.
             */
            Etablissement suspendu = inscrit().suspendre();

            assertThat(suspendu.identifiant()).isEqualTo(CAPITALE);
            assertThat(suspendu.inscritA()).isEqualTo(MAINTENANT);
            assertThat(suspendu.inscritPar()).isEqualTo("exploitation");
        }

        @Test
        @DisplayName("le nom change librement ; le code, jamais")
        void renommeSansToucherAuCode() {
            /*
             * Le code est recopié dans chaque ligne de chaque table : le renommer supposerait de
             * réécrire tout le dossier de tous les usagers. Le libellé, lui, ne sert qu'à
             * l'affichage — et un établissement fusionné change de nom sans changer d'identité.
             */
            Etablissement renomme = inscrit().renommer("Santé Québec — Capitale");

            assertThat(renomme.nom()).isEqualTo("Santé Québec — Capitale");
            assertThat(renomme.identifiant()).isEqualTo(CAPITALE);
        }

        @Test
        @DisplayName("un renommage vide est refusé comme à l'inscription")
        void refuseUnRenommageVide() {
            assertThatThrownBy(() -> inscrit().renommer(""))
                    .isInstanceOf(RegleMetierViolee.class);
        }
    }
}
