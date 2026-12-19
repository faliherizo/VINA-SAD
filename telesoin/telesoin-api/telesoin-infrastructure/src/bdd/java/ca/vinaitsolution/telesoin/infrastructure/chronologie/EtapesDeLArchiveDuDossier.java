package ca.vinaitsolution.telesoin.infrastructure.chronologie;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.chronologie.DossierExporte;
import ca.vinaitsolution.telesoin.domain.chronologie.ElementDeChronologie;
import ca.vinaitsolution.telesoin.domain.chronologie.PaquetDuDossier;
import ca.vinaitsolution.telesoin.domain.chronologie.RaisonDExclusion;
import ca.vinaitsolution.telesoin.domain.chronologie.RubriqueDuDossier;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Étapes de « Archive du dossier exporté, vérifiable et honnête sur son format » (US-419, CE-01 à CE-05).
 */
public class EtapesDeLArchiveDuDossier {

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();
    private static final IdentifiantUsager RITA = new IdentifiantUsager(new UUID(4, 19));

    private DossierExporte dossier;
    private PaquetDuDossier paquet;
    private final Map<String, byte[]> fichiers = new LinkedHashMap<>();
    private JsonNode manifeste;

    @Etantdonné("un dossier exporté avec une note incluse et les fiches de formulaire exclues pour {string}")
    public void dossier(String raison) {
        Instant le = Instant.parse("2026-11-05T14:00:00Z");
        dossier = DossierExporte.assembler(new DossierExporte.EnTete(
                        new DossierExporte.UsagerExporte(RITA, "Tremblay", "Rita", LocalDate.of(1941, 3, 2)),
                        new IdentifiantEtablissement("SQ-CN"), "pilote.essai",
                        ZonedDateTime.of(2026, 11, 20, 9, 30, 0, 0, ZoneId.of("America/Toronto"))))
                .chronologieLue(Set.of(RubriqueDuDossier.NOTE_D_INTERVENTION), List.of(ElementDeChronologie.de(
                        new ElementDeChronologie.Reference("n-1", RubriqueDuDossier.NOTE_D_INTERVENTION),
                        new ElementDeChronologie.Contenu("Visite à domicile", "Pansement refait."),
                        new ElementDeChronologie.Imputation("inf.essai", Optional.empty(), le, le))))
                .exclure(Set.of(RubriqueDuDossier.FICHE_DE_FORMULAIRE), RaisonDExclusion.valueOf(raison))
                .dossier();
    }

    @Quand("l'archive du dossier est produite")
    public void produire() throws IOException {
        paquet = new PaquetDuDossierZip().produire(dossier);
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(paquet.octets()))) {
            for (ZipEntry entree = zip.getNextEntry(); entree != null; entree = zip.getNextEntry()) {
                fichiers.put(entree.getName(), zip.readAllBytes());
            }
        }
        manifeste = JSON.readTree(fichiers.get(PaquetDuDossierZip.MANIFESTE));
    }

    @Alors("l'archive contient {string}")
    public void contient(String noms) {
        assertThat(fichiers.keySet()).containsExactly(noms.split(",\\s*"));
    }

    @Alors("chaque empreinte du manifeste est celle du fichier reçu")
    public void empreintes() {
        assertThat(manifeste.get("fichiers")).isNotEmpty();
        for (JsonNode fichier : manifeste.get("fichiers")) {
            assertThat(fichier.get("sha256").asString())
                    .isEqualTo(PaquetDuDossierZip.sha256(fichiers.get(fichier.get("nom").asString())));
        }
    }

    @Alors("l'empreinte de l'archive est celle de ses octets")
    public void empreinteDeLArchive() {
        assertThat(paquet.empreinte()).isEqualTo(PaquetDuDossierZip.sha256(paquet.octets()));
    }

    @Alors("le manifeste exclut {string} pour {string}")
    public void exclut(String code, String raison) {
        assertThat(manifeste.get("rubriquesExclues")).filteredOn(exclue -> exclue.get("code").asString().equals(code))
                .extracting(exclue -> exclue.get("raison").asString()).containsExactly(raison);
    }

    @Alors("le manifeste dit le format d'archivage {string}")
    public void format(String debut) {
        assertThat(manifeste.get("formatDArchivage").asString()).startsWith(debut);
    }

    @Alors("le manifeste décrit le document lisible comme {string}")
    public void documentLisible(String profil) {
        assertThat(manifeste.get("formatDArchivage").asString()).contains("Le document lisible est un " + profil);
    }

    @Alors("le manifeste ne prétend pas à {string}")
    public void aucunePretention(String format) {
        assertThat(manifeste.toString()).doesNotContain(format);
    }

    @Alors("le nom de l'archive est l'identifiant au registre suivi du jour {string}")
    public void nom(String jour) {
        assertThat(paquet.nomDeFichier()).isEqualTo("dossier-" + RITA.valeur() + "-" + jour + ".zip")
                .doesNotContain("Tremblay");
    }
}
