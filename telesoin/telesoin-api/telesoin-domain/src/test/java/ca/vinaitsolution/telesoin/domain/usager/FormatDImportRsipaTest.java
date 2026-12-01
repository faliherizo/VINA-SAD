package ca.vinaitsolution.telesoin.domain.usager;

import static ca.vinaitsolution.telesoin.domain.usager.RefusRsipa.attendu;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.time.LocalDate;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

@DisplayName("Format d'import du RSIPA, paramétré par l'établissement (addenda 1, Q13; ADR-0177)")
class FormatDImportRsipaTest {

    private static final Instant LE = Instant.parse("2026-12-01T15:00:00Z");
    private static final FormatDImportRsipa.Structure STRUCTURE = new FormatDImportRsipa.Structure(
            EncodageRsipa.WINDOWS_1252, SeparateurRsipa.VIRGULE, EcritureDesDatesRsipa.JJ_MM_AAAA, " rsipa ");
    private static final FormatDImportRsipa.Declaration DECLARATION = new FormatDImportRsipa.Declaration(
            " Export reçu de l'organisme ", "pilote", LE);

    private static Map<ChampRsipa, String> colonnes() {
        Map<ChampRsipa, String> colonnes = new EnumMap<>(ChampRsipa.class);
        colonnes.put(ChampRsipa.NAM, " No RAMQ ");
        colonnes.put(ChampRsipa.DATE_EVALUATION, "Date OEMC");
        colonnes.put(ChampRsipa.PROFIL_ISO_SMAF, "Profil");
        return colonnes;
    }

    private static FormatDImportRsipa format(Map<ChampRsipa, String> colonnes) {
        return new FormatDImportRsipa(1, STRUCTURE, colonnes, Optional.of(DECLARATION));
    }

    @Test
    @DisplayName("le gabarit d'hypothèse livré : version 0, sans déclaration, toutes les colonnes nommées")
    void gabarit() {
        FormatDImportRsipa gabarit = FormatDImportRsipa.gabaritDHypothese();

        assertThat(gabarit.estLeGabarit()).isTrue();
        assertThat(gabarit.declaration()).isEmpty();
        assertThat(gabarit.colonnes()).containsOnlyKeys(ChampRsipa.values()).containsEntry(ChampRsipa.NAM, "NAM");
        assertThat(gabarit.structure().systemeSource()).isEqualTo("RSIPA");
        assertThat(gabarit.colonnes().keySet()).as("dans l'ordre des renseignements").containsExactly(
                ChampRsipa.values());
    }

    @Test
    @DisplayName("une version décrite garde ses colonnes nettoyées, et le système source en majuscules")
    void versionDecrite() {
        FormatDImportRsipa format = format(colonnes());

        assertThat(format.estLeGabarit()).isFalse();
        assertThat(format.colonnes()).containsEntry(ChampRsipa.NAM, "No RAMQ").hasSize(3);
        assertThat(format.structure().systemeSource()).isEqualTo("RSIPA");
        assertThat(format.declaration().orElseThrow().motif()).isEqualTo("Export reçu de l'organisme");
        assertThat(ChampRsipa.DATE_EVALUATION.estObligatoire()).isTrue();
        assertThat(ChampRsipa.SOMMAIRE_OEMC.estObligatoire()).isFalse();
    }

    @Test
    @DisplayName("la plus récente des versions déclarées est en vigueur; sans version, le gabarit")
    void enVigueur() {
        FormatDImportRsipa premiere = format(colonnes());
        FormatDImportRsipa seconde = new FormatDImportRsipa(2, STRUCTURE, colonnes(), Optional.of(DECLARATION));

        assertThat(FormatDImportRsipa.enVigueur(java.util.List.of())).isEqualTo(FormatDImportRsipa.gabaritDHypothese());
        assertThat(FormatDImportRsipa.prochaineVersion(java.util.List.of())).isOne();
        assertThat(FormatDImportRsipa.enVigueur(java.util.List.of(premiere, seconde))).isSameAs(seconde);
        assertThat(FormatDImportRsipa.prochaineVersion(java.util.List.of(premiere, seconde))).isEqualTo(3);
    }

    @Test
    @DisplayName("une colonne laissée vide n'est pas lue; l'identifiant source suffit à apparier")
    void colonneVideIgnoree() {
        Map<ChampRsipa, String> colonnes = colonnes();
        colonnes.remove(ChampRsipa.NAM);
        colonnes.put(ChampRsipa.IDENTIFIANT_SOURCE, "No usager");
        colonnes.put(ChampRsipa.SOMMAIRE_OEMC, "  ");
        colonnes.put(ChampRsipa.NOM, null);

        assertThat(format(colonnes).colonnes()).containsOnlyKeys(ChampRsipa.IDENTIFIANT_SOURCE,
                ChampRsipa.DATE_EVALUATION, ChampRsipa.PROFIL_ISO_SMAF);
    }

    @Nested
    @DisplayName("refus")
    class Refus {

        @Test
        @DisplayName("structure incomplète ou système source mal écrit")
        void structure() {
            attendu(() -> new FormatDImportRsipa.Structure(null, SeparateurRsipa.VIRGULE,
                    EcritureDesDatesRsipa.AAAA_MM_JJ, "RSIPA"), "rsipa-format-structure-complete");
            attendu(() -> new FormatDImportRsipa.Structure(EncodageRsipa.UTF_8, null,
                    EcritureDesDatesRsipa.AAAA_MM_JJ, "RSIPA"), "rsipa-format-structure-complete");
            attendu(() -> new FormatDImportRsipa.Structure(EncodageRsipa.UTF_8, SeparateurRsipa.VIRGULE, null,
                    "RSIPA"), "rsipa-format-structure-complete");
            attendu(() -> new FormatDImportRsipa.Structure(EncodageRsipa.UTF_8, SeparateurRsipa.VIRGULE,
                    EcritureDesDatesRsipa.AAAA_MM_JJ, null), "rsipa-format-systeme-source");
            attendu(() -> new FormatDImportRsipa.Structure(EncodageRsipa.UTF_8, SeparateurRsipa.VIRGULE,
                    EcritureDesDatesRsipa.AAAA_MM_JJ, "=RSIPA"), "rsipa-format-systeme-source");
        }

        @Test
        @DisplayName("déclaration sans motif, sans auteur ou sans instant")
        void declaration() {
            attendu(() -> new FormatDImportRsipa.Declaration(null, "pilote", LE), "rsipa-format-motif");
            attendu(() -> new FormatDImportRsipa.Declaration("x".repeat(501), "pilote", LE), "rsipa-format-motif");
            attendu(() -> new FormatDImportRsipa.Declaration("motif", null, LE), "rsipa-format-declaration");
            attendu(() -> new FormatDImportRsipa.Declaration("motif", " ", LE), "rsipa-format-declaration");
            attendu(() -> new FormatDImportRsipa.Declaration("motif", "pilote", null), "rsipa-format-declaration");
        }

        @Test
        @DisplayName("numéro et déclaration vont ensemble : seul le gabarit, version 0, n'est pas déclaré")
        void versionEtDeclaration() {
            attendu(() -> new FormatDImportRsipa(-1, STRUCTURE, colonnes(), Optional.of(DECLARATION)),
                    "rsipa-format-version-declaree");
            attendu(() -> new FormatDImportRsipa(1, null, colonnes(), Optional.of(DECLARATION)),
                    "rsipa-format-version-declaree");
            attendu(() -> new FormatDImportRsipa(0, STRUCTURE, colonnes(), Optional.of(DECLARATION)),
                    "rsipa-format-version-declaree");
            attendu(() -> new FormatDImportRsipa(2, STRUCTURE, colonnes(), null), "rsipa-format-version-declaree");
        }

        @Test
        @DisplayName("sans le jour ni le profil, ou sans aucune colonne")
        void colonnesObligatoires() {
            Map<ChampRsipa, String> sansProfil = colonnes();
            sansProfil.remove(ChampRsipa.PROFIL_ISO_SMAF);

            attendu(() -> format(sansProfil), "rsipa-format-colonne-obligatoire");
            attendu(() -> format(null), "rsipa-format-colonne-obligatoire");
        }

        @Test
        @DisplayName("sans NAM ni identifiant source : le nom seul n'apparie jamais")
        void identifiantFiable() {
            Map<ChampRsipa, String> parLeNom = colonnes();
            parLeNom.remove(ChampRsipa.NAM);
            parLeNom.put(ChampRsipa.NOM, "Nom");

            attendu(() -> format(parLeNom), "rsipa-format-identifiant-fiable");
        }

        @ParameterizedTest
        @ValueSource(strings = {"=SOMME(A1)", "+Profil", "-Profil", "@Profil", "Pro\u0007fil"})
        @DisplayName("un nom de colonne qui porterait une formule ou un caractère de contrôle")
        void nomDeColonneHostile(String nom) {
            Map<ChampRsipa, String> colonnes = colonnes();
            colonnes.put(ChampRsipa.SCORE_SMAF, nom);

            attendu(() -> format(colonnes), "rsipa-format-nom-de-colonne");
        }

        @Test
        @DisplayName("un nom de colonne trop long, ou deux renseignements lus de la même colonne")
        void colonnesLonguesOuEnDouble() {
            Map<ChampRsipa, String> longue = colonnes();
            longue.put(ChampRsipa.SCORE_SMAF, "x".repeat(61));
            Map<ChampRsipa, String> enDouble = new HashMap<>(colonnes());
            enDouble.put(ChampRsipa.SCORE_SMAF, "PROFIL");

            attendu(() -> format(longue), "rsipa-format-nom-de-colonne");
            attendu(() -> format(enDouble), "rsipa-format-colonnes-distinctes");
        }
    }

    @Nested
    @DisplayName("écritures du fichier")
    class Ecritures {

        @Test
        @DisplayName("les jours s'écrivent selon le format, au calendrier strict")
        void jours() {
            assertThat(EcritureDesDatesRsipa.AAAA_MM_JJ.lire("2026-11-03")).contains(LocalDate.of(2026, 11, 3));
            assertThat(EcritureDesDatesRsipa.JJ_MM_AAAA.lire("03/11/2026")).contains(LocalDate.of(2026, 11, 3));
            assertThat(EcritureDesDatesRsipa.AAAA_MM_JJ.lire("03/11/2026")).isEmpty();
            assertThat(EcritureDesDatesRsipa.AAAA_MM_JJ.lire("2026-02-30")).isEmpty();
        }

        @Test
        @DisplayName("l'encodage déclaré décode, sans marque d'ordre; un octet étranger rend le fichier illisible")
        void encodages() {
            assertThat(EncodageRsipa.UTF_8.decoder("﻿Côté".getBytes(java.nio.charset.StandardCharsets.UTF_8)))
                    .contains("Côté");
            assertThat(EncodageRsipa.WINDOWS_1252.decoder(new byte[] {(byte) 0xE9})).contains("é");
            assertThat(EncodageRsipa.UTF_8.decoder(new byte[] {(byte) 0xE9})).isEmpty();
            assertThat(SeparateurRsipa.TABULATION.signe()).isEqualTo('\t');
        }

        @Test
        @DisplayName("une empreinte sous un algorithme absent est une panne, non un refus")
        void algorithmeAbsent() {
            assertThatThrownBy(() -> EmpreinteRsipa.condenser("SHA-999", new byte[1]))
                    .isInstanceOf(IllegalStateException.class).hasMessageContaining("SHA-999");
            assertThat(EmpreinteRsipa.de(new byte[0])).hasSize(64);
        }
    }
}
