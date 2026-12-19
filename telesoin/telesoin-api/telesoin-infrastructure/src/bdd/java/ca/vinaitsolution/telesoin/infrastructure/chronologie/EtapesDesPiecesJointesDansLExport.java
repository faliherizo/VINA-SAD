package ca.vinaitsolution.telesoin.infrastructure.chronologie;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.chronologie.DossierExporte;
import ca.vinaitsolution.telesoin.domain.chronologie.PaquetDuDossier;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Et;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;

/** Étapes de « Pièces jointes dans l'archive et le Bundle FHIR R4 du dossier exporté » (US-507, CE-01 à CE-04). */
public class EtapesDesPiecesJointesDansLExport {

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();

    private final List<UUID> lues = new ArrayList<>();
    private DossierExporte dossier;
    private PaquetDuDossier paquet;
    private Map<String, byte[]> fichiers;
    private JsonNode bundle;
    private Path temporaire;

    @Etantdonné("un dossier exporté avec une photo versée et un résumé retiré pour {string}")
    public void dossier(String motif) {
        dossier = PaquetDuDossierZipTest.avecPieces(lues);
        assertThat(PaquetDuDossierZipTest.RETIREE.retrait().orElseThrow().motif()).isEqualTo(motif);
    }

    @Quand("l'archive du dossier avec ses pièces est produite")
    public void archive() throws IOException {
        Set<Path> avant = temporaires();
        paquet = new PaquetDuDossierZip().produire(dossier);
        Set<Path> nouveaux = temporaires();
        nouveaux.removeAll(avant);
        temporaire = nouveaux.stream().findFirst().orElseThrow();
        fichiers = PaquetDuDossierZipTest.lire(paquet.octets());
    }

    @Quand("le Bundle FHIR R4 du dossier avec ses pièces est produit")
    public void fhir() throws IOException {
        PaquetDuDossier produit = new PaquetDuDossierFhir().produire(dossier);
        bundle = JSON.readTree(produit.octets());
        produit.liberer();
    }

    @Alors("l'archive livre la photo à l'identique sous {string}")
    public void livree(String dossierDesPieces) {
        assertThat(fichiers.get(dossierDesPieces + PaquetDuDossierZipTest.PHOTO.identifiant() + "-plaie.png"))
                .isEqualTo(PaquetDuDossierZipTest.PNG);
    }

    @Et("le manifeste donne l'empreinte de la photo")
    public void empreinte() throws IOException {
        JsonNode manifeste = JSON.readTree(fichiers.get("manifeste.json"));
        assertThat(StreamSupport.stream(manifeste.get("fichiers").spliterator(), false)
                .filter(fichier -> fichier.get("nom").asString().endsWith("-plaie.png"))
                .map(fichier -> fichier.get("sha256").asString())).containsExactly(
                PaquetDuDossierZip.sha256(PaquetDuDossierZipTest.PNG));
    }

    @Et("la description des pièces en compte {int}")
    public void description(int nombre) throws IOException {
        assertThat(JSON.readTree(fichiers.get("rubriques/pieces_jointes.json")).get("pieces")).hasSize(nombre);
    }

    @Alors("aucun fichier de l'archive ne porte la pièce retirée")
    public void aucunFichier() {
        assertThat(fichiers.keySet()).noneMatch(nom -> nom.contains(
                PaquetDuDossierZipTest.RETIREE.identifiant().toString()));
    }

    @Et("la description de la pièce retirée dit {string}")
    public void motif(String motif) throws IOException {
        JsonNode pieces = JSON.readTree(fichiers.get("rubriques/pieces_jointes.json")).get("pieces");
        assertThat(StreamSupport.stream(pieces.spliterator(), false).filter(piece -> piece.get("retiree").asBoolean())
                .map(piece -> piece.get("motifDuRetrait").asString())).containsExactly(motif);
    }

    @Et("seul le contenu de la photo a été lu")
    public void seulLaPhoto() {
        assertThat(lues).containsOnly(PaquetDuDossierZipTest.PHOTO.identifiant());
    }

    @Alors("la photo est un DocumentReference {string} qui porte son contenu, sa taille et son SHA-1")
    public void photo(String statut) {
        JsonNode joint = piece(statut).get("content").get(0).get("attachment");
        assertThat(Base64.getDecoder().decode(joint.get("data").asString())).isEqualTo(PaquetDuDossierZipTest.PNG);
        assertThat(joint.get("size").asInt()).isEqualTo(PaquetDuDossierZipTest.PNG.length);
        assertThat(joint.get("hash").asString()).isEqualTo(Base64.getEncoder().encodeToString(
                PaquetDuDossierZip.condensat("SHA-1").digest(PaquetDuDossierZipTest.PNG)));
    }

    @Et("le résumé est un DocumentReference {string} sans données")
    public void resume(String statut) {
        assertThat(piece(statut).get("content").get(0).get("attachment").has("data")).isFalse();
    }

    @Et("le Bundle avec ses pièces tient les règles minimales de FHIR R4")
    public void regles() {
        assertThat(ReglesMinimalesFhirR4.violations(bundle)).isEmpty();
    }

    @Alors("le fichier temporaire de l'archive n'est pas lisible en clair")
    public void chiffre() throws IOException {
        byte[] surDisque = Files.readAllBytes(temporaire);
        byte[] clair = paquet.octets();
        assertThat(surDisque).hasSameSizeAs(clair).isNotEqualTo(clair);
        assertThat(Arrays.copyOf(surDisque, 4)).isNotEqualTo(Arrays.copyOf(clair, 4));
    }

    @Et("il est effacé une fois l'archive libérée")
    public void efface() {
        paquet.liberer();
        assertThat(temporaire).doesNotExist();
    }

    private JsonNode piece(String statut) {
        return StreamSupport.stream(bundle.get("entry").spliterator(), false).map(entree -> entree.get("resource"))
                .filter(ressource -> ressource.path("type").path("coding").path(0).path("code").asString()
                        .equals("PIECES_JOINTES"))
                .filter(ressource -> ressource.get("status").asString().equals(statut)).findFirst().orElseThrow();
    }

    private static Set<Path> temporaires() throws IOException {
        try (Stream<Path> chemins = Files.list(Path.of(System.getProperty("java.io.tmpdir")))) {
            return chemins.filter(chemin -> chemin.getFileName().toString().startsWith("telesoin-dossier-"))
                    .collect(Collectors.toCollection(HashSet::new));
        }
    }
}
