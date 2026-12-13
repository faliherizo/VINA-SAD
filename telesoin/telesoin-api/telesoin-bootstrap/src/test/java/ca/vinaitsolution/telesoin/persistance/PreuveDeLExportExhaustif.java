package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.donnees.ContenuDuPaquet;
import ca.vinaitsolution.telesoin.domain.donnees.EnTeteDuPaquet;
import ca.vinaitsolution.telesoin.domain.donnees.FichierDuPaquet;
import ca.vinaitsolution.telesoin.domain.donnees.ProducteurDePaquet;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.journal.DepotJournal;
import ca.vinaitsolution.telesoin.domain.journal.EntreeJournal;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.CloisonnementDeLaBase;
import ca.vinaitsolution.telesoin.infrastructure.donnees.PerimetreDeLExport;
import ca.vinaitsolution.telesoin.infrastructure.donnees.SchemaDeLaBase;
import ca.vinaitsolution.telesoin.infrastructure.donnees.TableDuSchema;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * ADR-0258 — l'export de réversibilité est exhaustif, sur le SGBD servi : il part du catalogue de la base, non du
 * métamodèle JPA, et n'omet donc aucune table, mappée ou non.
 *
 * <p>La preuve, pour un établissement de la démonstration, en lisant le catalogue par {@link SchemaDeLaBase} :
 * <ul>
 *   <li>chaque table du schéma est soit exportée, soit exclue avec son motif, remis dans le manifeste;</li>
 *   <li>chaque table exportée a son fichier CSV et son fichier JSON Lines dans l'archive, aux mêmes nombres de
 *       lignes;</li>
 *   <li>aucune table qui porte une colonne {@code etablissement} n'est exclue, et chacune emporte exactement les
 *       lignes de l'établissement que compte la base, comptées hors cloisonnement, sans passer par l'export.</li>
 * </ul>
 *
 * <p>L'établissement a déjà un journal, comme tout établissement en exploitation : la tête de sa chaîne d'empreintes
 * existe avant l'export, que l'export lit puis que chaque dossier FHIR verrouille pour s'y sceller. Sans elle, la preuve
 * passait sur SQL Server seul et s'y bloquait derrière les essais qui l'avaient amorcée (ADR-0258, conséquences).
 */
final class PreuveDeLExportExhaustif {

    /* La démonstration remplit bien plus de tables que cela : en deçà, la preuve ne porterait sur rien. */
    private static final int TABLES_PEUPLEES_AU_MOINS = 20;
    private static final String ETABLISSEMENT = "etablissement";

    /*
     * Garde-fou : un export bloqué fait échouer l'essai en quelques minutes au lieu d'épuiser l'étape de la chaîne
     * (25 minutes). Le délai court sur un fil séparé : un fil bloqué dans une lecture JDBC ne répond pas à
     * l'interruption, et la garde sur le même fil attendrait la fin de l'attente qu'elle doit couper. Mesuré : 10 à
     * 17 secondes par SGBD en poste chargé (2026-12-13); deux minutes laissent la marge d'un exécuteur de la chaîne.
     */
    static final long SECONDES_AU_PLUS = 120;

    private PreuveDeLExportExhaustif() {
    }

    /** Les collaborateurs de la preuve, tirés du contexte de l'essai. */
    record Collaborateurs(ProducteurDePaquet producteur, SchemaDeLaBase schema, JdbcTemplate jdbc,
                          CloisonnementDeLaBase cloisonnement, DepotJournal journal) {
    }

    static void verifier(Collaborateurs avec) {
        ProducteurDePaquet producteur = avec.producteur();
        SchemaDeLaBase schema = avec.schema();
        JdbcTemplate jdbc = avec.jdbc();
        CloisonnementDeLaBase cloisonnement = avec.cloisonnement();
        IdentifiantEtablissement ici = IdentifiantEtablissement.capitaleNationale();
        avec.journal().consigner(EntreeJournal.de(ici, "admin.exhaustivite", Set.of(),
                ActeJournalise.EXPORTER_LES_DONNEES, null, Instant.now(), 0, true));
        List<TableDuSchema> catalogue = schema.tables();
        List<PerimetreDeLExport.TableExportee> exportees = new PerimetreDeLExport().selectionner(catalogue);
        Map<String, Long> attendues = lignesDeLEtablissement(exportees, jdbc, ici);
        ByteArrayOutputStream archive = new ByteArrayOutputStream();
        ContenuDuPaquet contenu = cloisonnement.restreindreA(ici, () -> producteur.produire(
                new EnTeteDuPaquet(UUID.randomUUID(), ici, Instant.now(), "admin.exhaustivite"), archive));
        Map<String, Long> lignes = contenu.fichiers().stream()
                .collect(Collectors.toMap(FichierDuPaquet::nom, FichierDuPaquet::lignes));
        Set<String> entrees = entrees(archive.toByteArray());

        Set<String> exporteesParNom = exportees.stream().map(table -> table.table().nom())
                .collect(Collectors.toCollection(TreeSet::new));
        Set<String> exclues = new PerimetreDeLExport().exclusions().stream()
                .map(exclusion -> exclusion.objet().toLowerCase(Locale.ROOT)).collect(Collectors.toSet());
        assertThat(catalogue).as("chaque table du catalogue est exportée ou exclue avec son motif")
                .allSatisfy(table -> assertThat(exporteesParNom.contains(table.nom())
                        || exclues.contains(table.nom().toLowerCase(Locale.ROOT))).as(table.nom()).isTrue());

        for (PerimetreDeLExport.TableExportee table : exportees) {
            assertThat(entrees).as(table.table().nom()).contains(table.fichier(), table.fichierJsonLignes());
            assertThat(lignes.get(table.fichierJsonLignes())).as(table.table().nom())
                    .isEqualTo(lignes.get(table.fichier()));
        }

        assertThat(attendues.keySet()).as("tables portant l'établissement, toutes exportées")
                .containsExactlyInAnyOrderElementsOf(catalogue.stream().filter(table -> table.aLaColonne(ETABLISSEMENT))
                        .map(TableDuSchema::nom).toList());
        Map<String, Long> exportes = attendues.keySet().stream().collect(Collectors.toMap(Function.identity(),
                table -> lignes.get("donnees/" + table + ".csv"), (a, b) -> a, TreeMap::new));
        assertThat(exportes).as("lignes exportées, table par table").isEqualTo(attendues);
        assertThat(attendues.values().stream().filter(nombre -> nombre > 0).count())
                .isGreaterThanOrEqualTo(TABLES_PEUPLEES_AU_MOINS);
    }

    /*
     * Compté avant l'export, sous le fil de l'essai préparé comme une migration : hors cloisonnement, sans l'export. Le
     * paquet est une photographie prise à son début : ce que l'export écrit lui-même (la consultation de chaque dossier
     * au journal d'utilisation) n'y figure pas. Une table publiée ou commune emporte aussi les lignes sans établissement.
     */
    private static Map<String, Long> lignesDeLEtablissement(List<PerimetreDeLExport.TableExportee> exportees,
                                                            JdbcTemplate jdbc, IdentifiantEtablissement ici) {
        Map<String, Long> nombres = new TreeMap<>();
        exportees.stream().filter(table -> table.table().aLaColonne(ETABLISSEMENT)).forEach(table -> {
            String communes = table.portee().contains("commune") ? " or etablissement is null" : "";
            nombres.put(table.table().nom(), jdbc.queryForObject("select count(*) from \"" + table.table().nom()
                    + "\" where etablissement = ?" + communes, Long.class, ici.code()));
        });
        return nombres;
    }

    private static Set<String> entrees(byte[] archive) {
        Set<String> noms = new TreeSet<>();
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(archive), StandardCharsets.UTF_8)) {
            for (ZipEntry entree = zip.getNextEntry(); entree != null; entree = zip.getNextEntry()) {
                noms.add(entree.getName());
            }
        } catch (IOException illisible) {
            throw new UncheckedIOException(illisible);
        }
        return noms;
    }
}
