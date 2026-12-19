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
import java.io.IOException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.StreamSupport;

/**
 * Étapes de « Le dossier exporté en FHIR R4, sans code inventé » (US-439, CE-01 à CE-07).
 */
public class EtapesDuDossierEnFhir {

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();
    private static final IdentifiantUsager RITA = new IdentifiantUsager(new UUID(4, 39));
    private static final Instant LE = Instant.parse("2026-11-05T14:00:00Z");

    private DossierExporte.Assemblage assemblage;
    private DossierExporte dossier;
    private PaquetDuDossier paquet;
    private PaquetDuDossier second;
    private JsonNode bundle;

    private static ElementDeChronologie element(String identifiant, RubriqueDuDossier rubrique, String titre) {
        return ElementDeChronologie.de(new ElementDeChronologie.Reference(identifiant, rubrique),
                new ElementDeChronologie.Contenu(titre, null),
                new ElementDeChronologie.Imputation("inf.essai", Optional.empty(), LE, LE));
    }

    @Etantdonné("un dossier exporté avec un problème de santé, une allergie, un médicament et une note")
    public void dossier() {
        assemblage = DossierExporte.assembler(new DossierExporte.EnTete(
                        new DossierExporte.UsagerExporte(RITA, "Tremblay", "Rita", LocalDate.of(1941, 3, 2)),
                        new IdentifiantEtablissement("SQ-CN"), "pilote.essai",
                        ZonedDateTime.of(2026, 11, 20, 9, 30, 0, 0, ZoneId.of("America/Toronto"))))
                .chronologieLue(Set.of(RubriqueDuDossier.PROBLEME_DE_SANTE, RubriqueDuDossier.ALLERGIE,
                        RubriqueDuDossier.MEDICATION), List.of(
                        element("p-1", RubriqueDuDossier.PROBLEME_DE_SANTE, "Maladie pulmonaire obstructive chronique"),
                        element("a-1", RubriqueDuDossier.ALLERGIE, "Pénicilline"),
                        element("r-1", RubriqueDuDossier.MEDICATION, "Début — Furosémide")))
                .chronologieLue(Set.of(RubriqueDuDossier.NOTE_D_INTERVENTION),
                        List.of(element("n-1", RubriqueDuDossier.NOTE_D_INTERVENTION, "Visite à domicile")));
    }

    @Etantdonné("les fiches de formulaire exclues de ce dossier pour {string}")
    public void exclure(String raison) {
        dossier = assemblage.exclure(Set.of(RubriqueDuDossier.FICHE_DE_FORMULAIRE), RaisonDExclusion.valueOf(raison))
                .dossier();
    }

    @Quand("le dossier est produit en FHIR R4")
    public void produire() throws IOException {
        paquet = new PaquetDuDossierFhir().produire(dossier);
        bundle = JSON.readTree(paquet.octets());
    }

    @Quand("le dossier est produit une seconde fois en FHIR R4")
    public void produireEncore() {
        second = new PaquetDuDossierFhir().produire(dossier);
    }

    private JsonNode ressource(String type) {
        return StreamSupport.stream(bundle.get("entry").spliterator(), false).map(entree -> entree.get("resource"))
                .filter(ressource -> ressource.get("resourceType").asString().equals(type)).findFirst().orElseThrow();
    }

    @Alors("le Bundle est de type {string} et commence par une {string}")
    public void document(String type, String premiere) {
        assertThat(bundle.get("type").asString()).isEqualTo(type);
        assertThat(bundle.get("entry").get(0).get("resource").get("resourceType").asString()).isEqualTo(premiere);
    }

    @Alors("le Bundle tient les règles minimales de FHIR R4")
    public void regles() {
        assertThat(ReglesMinimalesFhirR4.violations(bundle)).isEmpty();
    }

    @Alors("la ressource {string} porte le texte {string} sans code")
    public void texte(String type, String texte) {
        JsonNode code = ressource(type).has("code") ? ressource(type).get("code")
                : ressource(type).get("medicationCodeableConcept");
        assertThat(code.get("text").asString()).isEqualTo(texte);
        assertThat(code.has("coding")).isFalse();
    }

    @Alors("la ressource {string} a le statut {string}")
    public void statut(String type, String statut) {
        assertThat(ressource(type).get("status").asString()).isEqualTo(statut);
    }

    @Alors("la note est un {string} de type codé sous {string}")
    public void note(String type, String systeme) {
        JsonNode codage = ressource(type).get("type").get("coding").get(0);
        assertThat(codage.get("system").asString()).isEqualTo(systeme);
        assertThat(codage.get("code").asString()).isEqualTo("NOTE_D_INTERVENTION");
    }

    @Alors("la section {string} n'a aucune entrée et dit {string}")
    public void section(String code, String raison) {
        JsonNode section = StreamSupport.stream(ressource("Composition").get("section").spliterator(), false)
                .filter(candidate -> candidate.path("code").path("coding").path(0).path("code").asString().equals(code))
                .findFirst().orElseThrow();
        assertThat(section.has("entry")).isFalse();
        assertThat(section.get("emptyReason").get("coding").get(0).get("code").asString()).isEqualTo(raison);
    }

    @Alors("aucun codage ne se réclame de {string} ni de {string}")
    public void aucuneTerminologie(String premiere, String seconde) {
        assertThat(bundle.findValuesAsString("system")).isNotEmpty().doesNotContain(premiere, seconde);
    }

    @Alors("le fichier se nomme d'après l'identifiant au registre et le jour {string}, en {string}")
    public void nom(String jour, String extension) {
        assertThat(paquet.nomDeFichier()).isEqualTo("dossier-" + RITA.valeur() + "-" + jour + extension)
                .doesNotContain("Tremblay");
    }

    @Alors("l'empreinte du fichier est celle de ses octets")
    public void empreinte() {
        assertThat(paquet.empreinte()).isEqualTo(PaquetDuDossierZip.sha256(paquet.octets()));
    }

    @Alors("les deux fichiers ont les mêmes octets")
    public void memesOctets() {
        assertThat(second.octets()).isEqualTo(paquet.octets());
    }
}
