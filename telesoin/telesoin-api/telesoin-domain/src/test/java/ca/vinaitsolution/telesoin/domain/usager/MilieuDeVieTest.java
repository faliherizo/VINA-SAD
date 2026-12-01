package ca.vinaitsolution.telesoin.domain.usager;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.SemenceDeValeur;
import ca.vinaitsolution.telesoin.domain.usager.HistoriqueDesMilieuxDeVie.Periode;
import ca.vinaitsolution.telesoin.domain.usager.MilieuxDeVieEnVigueur.LieuDeVie;
import ca.vinaitsolution.telesoin.domain.usager.RessourcesDesMilieuxDeVie.RessourceDuMilieuDeVie;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

@DisplayName("Milieu de vie au dossier (addenda 1, Q15; ADR-0172)")
class MilieuDeVieTest {

    private static final IdentifiantEtablissement ICI = new IdentifiantEtablissement("SQ-GIM");
    private static final IdentifiantUsager LOUISE = new IdentifiantUsager(UUID.randomUUID());
    private static final IdentifiantValeur DOMICILE = new IdentifiantValeur(UUID.randomUUID());
    private static final IdentifiantValeur RPA = new IdentifiantValeur(UUID.randomUUID());
    private static final Instant LE = Instant.parse("2026-11-01T14:00:00Z");
    private static final LocalDate JANVIER = LocalDate.of(2026, 1, 5);
    private static final LocalDate NOVEMBRE = LocalDate.of(2026, 11, 2);

    private static MilieuDeVie milieu(IdentifiantValeur type, LocalDate depuis, Instant declare) {
        return new MilieuDeVie(UUID.randomUUID(), LOUISE, ICI, new MilieuDeVie.Lieu(type, Optional.empty(),
                Optional.empty(), "12, rue des Érables"), depuis, new MilieuDeVie.Declaration("inf.tremblay", declare));
    }

    @Nested
    @DisplayName("Déclaration")
    class Declaration {

        @Test
        @DisplayName("le lieu se nettoie : adresse et précision sans blancs, précision vide absente")
        void nettoyage() {
            UUID ressource = UUID.randomUUID();
            MilieuDeVie.Lieu lieu = new MilieuDeVie.Lieu(RPA, Optional.of(ressource), Optional.of("  ch. 12 "),
                    "  300, boulevard de Gaspé ");
            assertThat(lieu.adresse()).isEqualTo("300, boulevard de Gaspé");
            assertThat(lieu.precision()).contains("ch. 12");
            assertThat(lieu.ressource()).contains(ressource);
            MilieuDeVie.Lieu sansRien = new MilieuDeVie.Lieu(DOMICILE, null, null, "12, rue des Érables");
            assertThat(sansRien.ressource()).isEmpty();
            assertThat(sansRien.precision()).isEmpty();
            assertThat(new MilieuDeVie.Lieu(DOMICILE, Optional.empty(), Optional.of("   "), "x").precision()).isEmpty();
        }

        @Test
        @DisplayName("un lieu a un type et une adresse bornée; la précision est bornée")
        void lieuRefuse() {
            assertThatThrownBy(() -> new MilieuDeVie.Lieu(null, Optional.empty(), Optional.empty(), "x"))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("précise son type");
            assertThatThrownBy(() -> new MilieuDeVie.Lieu(DOMICILE, Optional.empty(), Optional.empty(), null))
                    .hasMessage("Un milieu de vie a une adresse : celle où l'on intervient.");
            assertThatThrownBy(() -> new MilieuDeVie.Lieu(DOMICILE, Optional.empty(), Optional.empty(), " "))
                    .hasMessage("Un milieu de vie a une adresse : celle où l'on intervient.");
            assertThatThrownBy(() -> new MilieuDeVie.Lieu(DOMICILE, Optional.empty(), Optional.empty(), "a".repeat(301)))
                    .hasMessage("L'adresse du milieu de vie tient en 300 caractères.");
            assertThat(new MilieuDeVie.Lieu(DOMICILE, Optional.empty(), Optional.of("p".repeat(200)), "a".repeat(300))
                    .precision()).hasValueSatisfying(precision -> assertThat(precision).hasSize(200));
            assertThatThrownBy(() -> new MilieuDeVie.Lieu(DOMICILE, Optional.empty(), Optional.of("p".repeat(201)), "a"))
                    .hasMessage("La précision du milieu de vie tient en 200 caractères.");
        }

        @Test
        @DisplayName("une déclaration nomme son auteur, borné, et son instant")
        void declarationRefusee() {
            assertThat(new MilieuDeVie.Declaration("a".repeat(128), LE).par()).hasSize(128);
            for (String par : new String[] {null, " ", "a".repeat(129)}) {
                assertThatThrownBy(() -> new MilieuDeVie.Declaration(par, LE))
                        .hasMessage("Une déclaration de milieu de vie nomme son auteur et son instant.");
            }
            assertThatThrownBy(() -> new MilieuDeVie.Declaration("inf.tremblay", null))
                    .hasMessage("Une déclaration de milieu de vie nomme son auteur et son instant.");
        }

        @Test
        @DisplayName("un milieu nomme son usager, son établissement, son lieu, sa déclaration et son premier jour")
        void milieuRefuse() {
            MilieuDeVie.Lieu lieu = new MilieuDeVie.Lieu(DOMICILE, Optional.empty(), Optional.empty(), "x");
            MilieuDeVie.Declaration declaration = new MilieuDeVie.Declaration("inf.tremblay", LE);
            String attendu = "Un milieu de vie nomme son usager, son établissement, son lieu et sa déclaration.";
            assertThatThrownBy(() -> new MilieuDeVie(null, LOUISE, ICI, lieu, JANVIER, declaration)).hasMessage(attendu);
            assertThatThrownBy(() -> new MilieuDeVie(UUID.randomUUID(), null, ICI, lieu, JANVIER, declaration))
                    .hasMessage(attendu);
            assertThatThrownBy(() -> new MilieuDeVie(UUID.randomUUID(), LOUISE, null, lieu, JANVIER, declaration))
                    .hasMessage(attendu);
            assertThatThrownBy(() -> new MilieuDeVie(UUID.randomUUID(), LOUISE, ICI, null, JANVIER, declaration))
                    .hasMessage(attendu);
            assertThatThrownBy(() -> new MilieuDeVie(UUID.randomUUID(), LOUISE, ICI, lieu, JANVIER, null))
                    .hasMessage(attendu);
            assertThatThrownBy(() -> new MilieuDeVie(UUID.randomUUID(), LOUISE, ICI, lieu, null, declaration))
                    .hasMessage("Un milieu de vie dit depuis quel jour l'usager y vit.");
        }
    }

    @Nested
    @DisplayName("Historique en périodes")
    class Historique {

        @Test
        @DisplayName("chaque milieu vaut depuis son jour jusqu'à la veille du suivant, le plus récent d'abord")
        void periodes() {
            MilieuDeVie domicile = milieu(DOMICILE, JANVIER, LE);
            MilieuDeVie rpa = milieu(RPA, NOVEMBRE, LE.minusSeconds(3600));
            HistoriqueDesMilieuxDeVie historique = HistoriqueDesMilieuxDeVie.de(List.of(rpa, domicile));

            assertThat(historique.periodes()).containsExactly(new Periode(rpa, Optional.empty(), false),
                    new Periode(domicile, Optional.of(NOVEMBRE.minusDays(1)), false));
            assertThat(historique.enVigueurLe(JANVIER.minusDays(1))).isEmpty();
            assertThat(historique.enVigueurLe(JANVIER)).contains(domicile);
            assertThat(historique.enVigueurLe(NOVEMBRE.minusDays(1))).contains(domicile);
            assertThat(historique.enVigueurLe(NOVEMBRE)).contains(rpa);
            assertThat(historique.enVigueurLe(NOVEMBRE.plusYears(5))).contains(rpa);
            Periode close = historique.periodes().get(1);
            assertThat(close.vautLe(JANVIER)).isTrue();
            assertThat(close.vautLe(NOVEMBRE)).as("après sa fin, la période close ne vaut plus").isFalse();
        }

        @Test
        @DisplayName("deux déclarations du même jour : la plus récente corrige l'autre, qui ne vaut jamais")
        void correction() {
            MilieuDeVie rpa = milieu(RPA, NOVEMBRE, LE);
            MilieuDeVie corrige = milieu(DOMICILE, NOVEMBRE, LE.plusSeconds(60));
            HistoriqueDesMilieuxDeVie historique = HistoriqueDesMilieuxDeVie.de(List.of(corrige, rpa));

            assertThat(historique.periodes()).containsExactly(new Periode(corrige, Optional.empty(), false),
                    new Periode(rpa, Optional.empty(), true));
            assertThat(historique.enVigueurLe(NOVEMBRE)).contains(corrige);
            assertThat(historique.periodes().get(1).vautLe(NOVEMBRE)).isFalse();
        }

        @Test
        @DisplayName("sans déclaration, aucun milieu; à instant égal, l'identifiant départage")
        void vide() {
            assertThat(HistoriqueDesMilieuxDeVie.de(List.of()).periodes()).isEmpty();
            assertThat(HistoriqueDesMilieuxDeVie.de(List.of()).enVigueurLe(NOVEMBRE)).isEmpty();
            MilieuDeVie un = milieu(RPA, NOVEMBRE, LE);
            MilieuDeVie deux = milieu(DOMICILE, NOVEMBRE, LE);
            MilieuDeVie dernier = un.identifiant().compareTo(deux.identifiant()) > 0 ? un : deux;
            assertThat(HistoriqueDesMilieuxDeVie.de(List.of(un, deux)).enVigueurLe(NOVEMBRE)).contains(dernier);
        }
    }

    @Nested
    @DisplayName("Ports et liste de l'établissement")
    class Ports {

        @Test
        @DisplayName("les milieux de départ : domicile, RPA, RI, RTF, CHSLD, autre, au module usager")
        void semence() {
            assertThat(ReferentielsDeLaFiche.milieuDeVie().cle()).isEqualTo(ReferentielsDeLaFiche.MILIEU_DE_VIE);
            assertThat(ReferentielsDeLaFiche.milieuDeVie().module().valeur()).isEqualTo("usager");
            assertThat(ReferentielsDeLaFiche.milieuDeVie().semence()).extracting(SemenceDeValeur::code)
                    .containsExactly("DOMICILE", "RPA", "RI", "RTF", "CHSLD", "AUTRE");
            assertThat(ReferentielsDeLaFiche.milieuDeVie().semence())
                    .allSatisfy(valeur -> assertThat(valeur.libelles().anglais()).isNotBlank());
        }

        @Test
        @DisplayName("une ressource a un identifiant et un nom; son adresse est facultative")
        void ressource() {
            UUID id = UUID.randomUUID();
            assertThat(new RessourceDuMilieuDeVie(id, "Résidence des Pins", null).adresse()).isEmpty();
            assertThat(new RessourceDuMilieuDeVie(id, "Résidence des Pins", Optional.of("1, rue A")).adresse())
                    .contains("1, rue A");
            String attendu = "Une ressource d'hébergement a un identifiant et un nom.";
            assertThatThrownBy(() -> new RessourceDuMilieuDeVie(null, "x", Optional.empty())).hasMessage(attendu);
            assertThatThrownBy(() -> new RessourceDuMilieuDeVie(id, null, Optional.empty())).hasMessage(attendu);
            assertThatThrownBy(() -> new RessourceDuMilieuDeVie(id, " ", Optional.empty())).hasMessage(attendu);
        }

        @Test
        @DisplayName("un lieu de vie se dit par son milieu, son adresse et son premier jour")
        void lieuDeVie() {
            assertThat(new LieuDeVie("RPA", "1, rue A", NOVEMBRE).adresse()).isEqualTo("1, rue A");
            String attendu = "Un lieu de vie se dit par son milieu, son adresse et le jour depuis lequel il vaut.";
            assertThatThrownBy(() -> new LieuDeVie(null, "a", NOVEMBRE)).hasMessage(attendu);
            assertThatThrownBy(() -> new LieuDeVie("m", null, NOVEMBRE)).hasMessage(attendu);
            assertThatThrownBy(() -> new LieuDeVie("m", "a", null)).hasMessage(attendu);
        }
    }
}
