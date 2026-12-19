package ca.vinaitsolution.telesoin.infrastructure.donnees;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.donnees.EnTeteDuPaquet;
import ca.vinaitsolution.telesoin.domain.donnees.FichierDuPaquet;
import ca.vinaitsolution.telesoin.domain.journal.Empreinte;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.sql.Date;
import java.sql.Time;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * FONC-S03 / FONC-T07 — périmètre de l'export, forme des fichiers, empreintes et description du
 * paquet. Le cloisonnement réel des requêtes est prouvé sur PostgreSQL
 * ({@code DonneesDeLEtablissementSurPostgresTest}); ici, les règles qui les engendrent.
 */
@DisplayName("Paquet de données : périmètre, CSV, empreintes, manifeste (FONC-S03, FONC-T07)")
class PaquetDeDonneesInfrastructureTest {

    private static TableDuSchema table(String nom, String... colonnes) {
        return new TableDuSchema(nom, "Table " + nom, Arrays.stream(colonnes)
                .map(colonne -> new TableDuSchema.ColonneDuSchema(colonne, "character varying", true, "Colonne"))
                .toList());
    }

    private final PerimetreDeLExport perimetre = new PerimetreDeLExport();

    @Nested
    @DisplayName("Périmètre")
    class Perimetre {

        @Test
        @DisplayName("une table portant l'établissement est filtrée sur lui; une table fille suit son parent")
        void filtres() {
            List<PerimetreDeLExport.TableExportee> tables = perimetre.selectionner(List.of(
                    table("synthese_piste_element", "piste_id", "element"),
                    table("synthese_piste", "identifiant", "synthese_id"),
                    table("synthese_clinique", "identifiant", "etablissement"),
                    table("nouvelle_table", "id", "etablissement")));

            assertThat(tables).extracting(table -> table.table().nom())
                    .containsExactly("nouvelle_table", "synthese_clinique", "synthese_piste", "synthese_piste_element");
            assertThat(tables.get(0).requete())
                    .isEqualTo("select \"id\", \"etablissement\" from \"nouvelle_table\" where etablissement = :etablissement");
            assertThat(tables.get(3).filtre()).isEqualTo("\"piste_id\" in (select \"identifiant\" from \"synthese_piste\" "
                    + "where \"synthese_id\" in (select \"identifiant\" from \"synthese_clinique\" "
                    + "where etablissement = :etablissement))");
            assertThat(tables.get(3).portee()).isEqualTo(PerimetreDeLExport.DE_L_ETABLISSEMENT);
            assertThat(tables.get(3).fichier()).isEqualTo("donnees/synthese_piste_element.csv");
        }

        @Test
        @DisplayName("l'établissement lui-même, les référentiels communs et les définitions publiées ont leur sélection propre")
        void selectionsParticulieres() {
            List<PerimetreDeLExport.TableExportee> tables = perimetre.selectionner(List.of(
                    table("etablissement", "code", "nom"), table("sante_produit", "code"),
                    table("questionnaire_version", "id", "code"), table("questionnaire_question", "id",
                            "questionnaire_version_id")));

            assertThat(tables).extracting(PerimetreDeLExport.TableExportee::filtre).containsExactly(
                    "code = :etablissement",
                    "\"questionnaire_version_id\" in (select \"id\" from \"questionnaire_version\" where "
                            + "(etablissement = :etablissement or etablissement is null))",
                    "(etablissement = :etablissement or etablissement is null)",
                    "1 = 1");
            assertThat(tables).extracting(PerimetreDeLExport.TableExportee::portee).containsExactly(
                    PerimetreDeLExport.DE_L_ETABLISSEMENT, PerimetreDeLExport.PUBLIEE_OU_COMMUNE,
                    PerimetreDeLExport.PUBLIEE_OU_COMMUNE, PerimetreDeLExport.COMMUNE);
        }

        @Test
        @DisplayName("les secrets d'authentification sont laissés : tables entières et empreinte du mot de passe")
        void secretsLaisses() {
            List<PerimetreDeLExport.TableExportee> tables = perimetre.selectionner(List.of(
                    table("compte_utilisateur", "identifiant", "etablissement", "empreinte_mot_de_passe"),
                    table("second_facteur", "compte", "secret"), table("databasechangelog", "id")));

            assertThat(tables).singleElement().satisfies(table ->
                    assertThat(table.nomsDesColonnes()).containsExactly("identifiant", "etablissement"));
            assertThat(perimetre.exclusions()).extracting(PerimetreDeLExport.Exclusion::objet)
                    .contains("second_facteur", "code_de_secours", "question_de_recuperation",
                            "recuperation_par_questions", "compte_utilisateur.empreinte_mot_de_passe",
                            "modele_parametrage", "databasechangelog")
                    .isSorted();
            assertThat(perimetre.exclusions()).allSatisfy(exclusion -> assertThat(exclusion.motif()).isNotBlank());
        }

        @Test
        @DisplayName("une table que rien ne classe fait refuser l'export, plutôt que d'être omise ou emportée sans filtre")
        void tableNonClassee() {
            List<TableDuSchema> schema = List.of(table("table_orpheline", "id"),
                    table("alerte_transition", "alerte_id"));

            assertThatThrownBy(() -> perimetre.selectionner(schema))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("alerte_transition, table_orpheline");
        }

        @Test
        @DisplayName("un nom est cité, guillemets doublés")
        void citation() {
            PerimetreDeLExport.TableExportee table = perimetre.selectionner(
                    List.of(table("nouvelle", "etablissement", "a\"b"))).get(0);

            assertThat(table.requete()).startsWith("select \"etablissement\", \"a\"\"b\" from \"nouvelle\"");
        }
    }

    @Nested
    @DisplayName("CSV")
    class Csv {

        @Test
        @DisplayName("RFC 4180 : virgule, guillemets doublés, CRLF; absence et chaîne vide distinctes")
        void ligne() {
            assertThat(RedactionCsv.ligne(Arrays.asList("simple", null, "", "a,b", "dit \"oui\"", "l1\nl2", "r\r")))
                    .isEqualTo("simple,,\"\",\"a,b\",\"dit \"\"oui\"\"\",\"l1\nl2\",\"r\r\"\r\n");
        }

        @Test
        @DisplayName("une formule est restituée telle quelle : le paquet est fidèle, non neutralisé")
        void formuleIntacte() {
            assertThat(RedactionCsv.champ("=SOMME(A1)")).isEqualTo("=SOMME(A1)");
        }

        @Test
        @DisplayName("valeurs : horodatage ISO, date, heure, décimal sans exposant, binaire en Base64")
        void textes() {
            assertThat(RedactionCsv.texte(null)).isNull();
            assertThat(RedactionCsv.texte(Timestamp.valueOf(LocalDateTime.of(2026, 11, 17, 15, 0, 1))))
                    .isEqualTo("2026-11-17T15:00:01");
            assertThat(RedactionCsv.texte(Date.valueOf(LocalDate.of(2026, 11, 17)))).isEqualTo("2026-11-17");
            assertThat(RedactionCsv.texte(Time.valueOf(LocalTime.of(8, 30)))).isEqualTo("08:30");
            assertThat(RedactionCsv.texte(new BigDecimal("1E+3"))).isEqualTo("1000");
            assertThat(RedactionCsv.texte(new byte[] {1, 2, 3})).isEqualTo("AQID");
            assertThat(RedactionCsv.texte(true)).isEqualTo("true");
        }
    }

    @Nested
    @DisplayName("JSON Lines (Devis 22.2, ADR-0038)")
    class JsonLignes {

        @Test
        @DisplayName("un objet par ligne, terminé par LF, clés dans l'ordre des colonnes, types préservés")
        void typesPreserves() throws IOException {
            List<String> colonnes = List.of("id", "actif", "rang", "total", "petit", "grand", "ratio", "simple",
                    "absent", "vide", "naissance", "recu_a", "photo", "uuid");
            List<Object> valeurs = Arrays.asList(7, true, 12_000_000_000L, new BigDecimal("1E+3"), (short) 2,
                    new java.math.BigInteger("123456789012345678901234567890"), 0.25d, 1.5f, null, "",
                    Date.valueOf(LocalDate.of(1950, 1, 2)), Timestamp.valueOf(LocalDateTime.of(2026, 11, 17, 15, 0, 1)),
                    new byte[] {1, 2, 3}, UUID.fromString("0f0f0f0f-0000-4000-8000-000000000001"));

            String ligne = RedactionJsonLignes.ligne(colonnes, valeurs);

            assertThat(ligne).endsWith("}\n").doesNotContain("\r");
            assertThat(ligne).startsWith("{\"id\":7,\"actif\":true,\"rang\":12000000000,\"total\":1000,\"petit\":2,"
                    + "\"grand\":123456789012345678901234567890,\"ratio\":0.25,\"simple\":1.5,\"absent\":null,"
                    + "\"vide\":\"\",\"naissance\":\"1950-01-02\",\"recu_a\":\"2026-11-17T15:00:01\",\"photo\":\"AQID\","
                    + "\"uuid\":\"0f0f0f0f-0000-4000-8000-000000000001\"}");
            JsonNode relu = JsonMapper.builderWithJackson2Defaults().build().readTree(ligne);
            assertThat(relu.get("total").isNumber()).isTrue();
            assertThat(relu.get("absent").isNull()).isTrue();
            assertThat(relu.get("actif").isBoolean()).isTrue();
        }

        @Test
        @DisplayName("un saut de ligne dans une valeur est échappé : un enregistrement reste une ligne")
        void sautDeLigneEchappe() {
            assertThat(RedactionJsonLignes.ligne(List.of("texte"), Arrays.asList("l1\nl2\r\"dit\"")))
                    .isEqualTo("{\"texte\":\"l1\\nl2\\r\\\"dit\\\"\"}\n");
        }

        @Test
        @DisplayName("le format CSV écrit l'en-tête et les valeurs textuelles; JSON Lines, aucun en-tête")
        void formats() {
            assertThat(ProducteurDePaquetZip.Format.CSV.entete(List.of("a", "b"))).isEqualTo("a,b\r\n");
            assertThat(ProducteurDePaquetZip.Format.CSV.ligne(List.of("a", "b"), Arrays.asList(1, null)))
                    .isEqualTo("1,\r\n");
            assertThat(ProducteurDePaquetZip.Format.JSON_LIGNES.entete(List.of("a"))).isEmpty();
            assertThat(ProducteurDePaquetZip.Format.JSON_LIGNES.ligne(List.of("a"), Arrays.asList((Object) null)))
                    .isEqualTo("{\"a\":null}\n");
        }

        @Test
        @DisplayName("une ligne impossible à écrire est une erreur dite")
        void ligneImpossible() {
            Object illisible = new Object() {
                @SuppressWarnings("unused")
                public String getValeur() {
                    throw new IllegalArgumentException("illisible");
                }
            };

            assertThatThrownBy(() -> RedactionJsonLignes.texte(illisible))
                    .isInstanceOf(IllegalStateException.class).hasMessageContaining("Ligne JSON");
        }

        @Test
        @DisplayName("chaque table exportée a son fichier JSON Lines à côté de son CSV")
        void fichier() {
            assertThat(perimetre.selectionner(List.of(table("usager", "identifiant", "etablissement")))
                    .getFirst().fichierJsonLignes()).isEqualTo("donnees-jsonl/usager.jsonl");
        }
    }

    @Nested
    @DisplayName("Empreinte en flux")
    class EmpreinteEnFluxTest {

        @Test
        @DisplayName("l'empreinte et la taille sont celles des octets passés, octet à octet ou par blocs")
        void empreinte() throws Exception {
            ByteArrayOutputStream destination = new ByteArrayOutputStream();
            EmpreinteEnFlux flux = new EmpreinteEnFlux(destination);
            flux.write('a');
            flux.write("bc".getBytes(StandardCharsets.UTF_8));
            flux.close();

            assertThat(destination.toString(StandardCharsets.UTF_8)).isEqualTo("abc");
            assertThat(flux.octets()).isEqualTo(3);
            assertThat(flux.empreinte().valeur()).isEqualTo(
                    HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest("abc".getBytes())));
        }

        @Test
        @DisplayName("fermer le flux d'un fichier ne ferme pas l'archive")
        void fermetureSansEffetSurLaDestination() throws Exception {
            boolean[] fermee = {false};
            OutputStream destination = new ByteArrayOutputStream() {
                @Override
                public void close() {
                    fermee[0] = true;
                }
            };
            new EmpreinteEnFlux(destination).close();

            assertThat(fermee[0]).isFalse();
        }

        @Test
        @DisplayName("un algorithme absent est une installation défectueuse, dite comme telle")
        void algorithmeAbsent() {
            OutputStream destination = new ByteArrayOutputStream();
            assertThatThrownBy(() -> new EmpreinteEnFlux(destination, "SHA-INEXISTANT"))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("SHA-INEXISTANT");
        }
    }

    @Nested
    @DisplayName("Dictionnaire et manifeste")
    class Description {

        private final List<PerimetreDeLExport.TableExportee> tables = perimetre.selectionner(List.of(
                table("usager", "identifiant", "etablissement", "nam")));

        @Test
        @DisplayName("le dictionnaire décrit chaque table et colonne exportée, et ce qui est laissé")
        void dictionnaire() throws IOException {
            JsonNode dictionnaire = JsonMapper.builderWithJackson2Defaults().build().readTree(
                    DescriptionDuPaquet.dictionnaireJson(tables, perimetre.exclusions()));

            assertThat(dictionnaire.get("format").asString()).isEqualTo(DescriptionDuPaquet.FORMAT);
            JsonNode usager = dictionnaire.get("tables").get(0);
            assertThat(usager.get("fichier").asString()).isEqualTo("donnees/usager.csv");
            assertThat(usager.get("fichierJsonLignes").asString()).isEqualTo("donnees-jsonl/usager.jsonl");
            assertThat(usager.get("signification").asString()).isEqualTo("Table usager");
            assertThat(usager.get("colonnes")).hasSize(3);
            assertThat(usager.get("colonnes").get(2).get("nom").asString()).isEqualTo("nam");
            assertThat(dictionnaire.get("exclusions").size()).isEqualTo(perimetre.exclusions().size());

            DescriptionDuPaquet.ContenuTexte csv = DescriptionDuPaquet.dictionnaireCsv(tables);
            assertThat(csv.lignes()).isEqualTo(3);
            assertThat(new String(csv.octets(), StandardCharsets.UTF_8))
                    .startsWith("table,fichier,fichier_json_lignes,portee,signification_table,colonne,type,obligatoire,"
                            + "signification_colonne\r\n")
                    .contains("usager,donnees/usager.csv,donnees-jsonl/usager.jsonl,établissement,Table usager,nam,"
                            + "character varying,true,Colonne\r\n");
        }

        @Test
        @DisplayName("une description impossible à écrire est une erreur dite, jamais un fichier tronqué")
        void descriptionImpossible() {
            Object illisible = new Object() {
                @SuppressWarnings("unused")
                public String getValeur() {
                    throw new IllegalArgumentException("illisible");
                }
            };

            assertThatThrownBy(() -> DescriptionDuPaquet.json(illisible))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("Description du paquet");
        }

        @Test
        @DisplayName("une écriture qui cède en cours de table interrompt l'export par une erreur")
        void ecritureQuiCede() {
            java.io.Writer rompu = new java.io.Writer() {
                @Override
                public void write(char[] tampon, int debut, int longueur) throws IOException {
                    throw new IOException("connexion rompue");
                }

                @Override
                public void flush() {
                }

                @Override
                public void close() {
                }
            };
            java.sql.ResultSet ligne = (java.sql.ResultSet) java.lang.reflect.Proxy.newProxyInstance(
                    getClass().getClassLoader(), new Class<?>[] {java.sql.ResultSet.class},
                    (mandataire, methode, arguments) -> "valeur");
            ProducteurDePaquetZip.LignesEcrites lignes = new ProducteurDePaquetZip.LignesEcrites(rompu, List.of("nom"),
                    ProducteurDePaquetZip.Format.JSON_LIGNES);

            assertThatThrownBy(() -> lignes.processRow(ligne)).isInstanceOf(java.io.UncheckedIOException.class);
        }

        @Test
        @DisplayName("le manifeste nomme le paquet, l'établissement, la version et chaque fichier avec son empreinte")
        void manifeste() throws IOException {
            EnTeteDuPaquet entete = new EnTeteDuPaquet(UUID.fromString("0f0f0f0f-0000-4000-8000-000000000001"),
                    new IdentifiantEtablissement("SQ-CN"), Instant.parse("2026-11-17T15:00:00Z"), "admin.cn");
            List<FichierDuPaquet> fichiers = List.of(
                    new FichierDuPaquet("donnees/usager.csv", 2, 90, new Empreinte("c".repeat(64))));

            JsonNode manifeste = JsonMapper.builderWithJackson2Defaults().build().readTree(DescriptionDuPaquet.manifeste(entete,
                    "045-donnees-de-l-etablissement", fichiers, perimetre.exclusions()));

            assertThat(manifeste.get("paquet").asString()).isEqualTo("0f0f0f0f-0000-4000-8000-000000000001");
            assertThat(manifeste.get("etablissement").asString()).isEqualTo("SQ-CN");
            assertThat(manifeste.get("produitA").asString()).isEqualTo("2026-11-17T15:00:00Z");
            assertThat(manifeste.get("produitPar").asString()).isEqualTo("admin.cn");
            assertThat(manifeste.get("versionDuSchema").asString()).isEqualTo("045-donnees-de-l-etablissement");
            assertThat(manifeste.get("algorithmeDEmpreinte").asString()).isEqualTo("SHA-256");
            assertThat(manifeste.get("conventions").asString()).contains("RFC 4180", "UTC");
            assertThat(manifeste.get("conventionsJsonLignes").asString()).contains("JSON Lines", "ISO 8601", "null");
            assertThat(manifeste.get("format").asString()).isEqualTo("telesoin-paquet-de-donnees/2");
            assertThat(manifeste.get("fichiers").get(0).get("sha256").asString()).isEqualTo("c".repeat(64));
            assertThat(manifeste.get("fichiers").get(0).get("lignes").asLong()).isEqualTo(2);
            assertThat(manifeste.get("fichiers").get(0).get("octets").asLong()).isEqualTo(90);
        }
    }
}
