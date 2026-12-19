package ca.vinaitsolution.telesoin.persistance;

import ca.vinaitsolution.telesoin.domain.sante.AdministrationDeMedicament;
import ca.vinaitsolution.telesoin.domain.sante.DepotAdministrationsDeMedicament;
import ca.vinaitsolution.telesoin.domain.sante.IssueDAdministration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ca.vinaitsolution.telesoin.domain.alerte.Alerte;
import ca.vinaitsolution.telesoin.domain.alerte.DepotAlertes;
import ca.vinaitsolution.telesoin.domain.alerte.NiveauAlerte;
import ca.vinaitsolution.telesoin.domain.alerte.SignalementAlerte;
import ca.vinaitsolution.telesoin.domain.cles.CleEnveloppee;
import ca.vinaitsolution.telesoin.domain.cles.ServiceDeCles;
import ca.vinaitsolution.telesoin.domain.interpretation.DepotSyntheses;
import ca.vinaitsolution.telesoin.domain.interpretation.NiveauDePreoccupation;
import ca.vinaitsolution.telesoin.domain.interpretation.Observation;
import ca.vinaitsolution.telesoin.domain.interpretation.SyntheseClinique;
import ca.vinaitsolution.telesoin.domain.mesure.DepotMesures;
import ca.vinaitsolution.telesoin.domain.mesure.Mesure;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.protocole.Parametre;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.sante.Consultation;
import ca.vinaitsolution.telesoin.domain.sante.DepotConsultations;
import ca.vinaitsolution.telesoin.infrastructure.chronologie.ReglesMinimalesFhirR4;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.Optional;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.IntStream;
import java.util.stream.StreamSupport;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.AbstractMockHttpServletRequestBuilder;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * US-507 — critères 3.8 et 22.2 (ADR-0130), de bout en bout sur la vraie base et l'entrepôt Azure Blob (Azurite) : un
 * dossier aux volets de santé <strong>au-delà des anciens plafonds</strong> (250 mesures, 45 alertes, 45 consultations,
 * 15 synthèses; l'écran en montre 60, 30, 30 et 10) et aux <strong>pièces jointes réelles</strong> déposées par l'API
 * — l'une retirée —, exporté par le pilotage dans les deux formats. Rien n'est tronqué; chaque pièce versée est livrée
 * à l'identique, son empreinte au manifeste; la retirée est décrite sans contenu; la trace au journal compte les
 * pièces livrées.
 */
@AutoConfigureMockMvc
@DisplayName("Export complet du dossier, volumes et pièces jointes réelles, sur PostgreSQL et Azurite (US-507)")
class ExportCompletDuDossierSurPostgresTest extends SurPostgresReel {

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();
    private static final String PILOTE = "essai.export.complet";
    private static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 16, 'J', 'F', 'I', 'F'};
    @SuppressWarnings("resource")
    private static final GenericContainer<?> AZURITE = new GenericContainer<>(
            DockerImageName.parse("mcr.microsoft.com/azure-storage/azurite:3.33.0"))
            .withCommand("azurite-blob", "--blobHost", "0.0.0.0", "--skipApiVersionCheck", "--loose")
            .withExposedPorts(10000);

    @DynamicPropertySource
    static void entrepot(DynamicPropertyRegistry proprietes) {
        AZURITE.start();
        proprietes.add("telesoin.documents.entrepot",
                () -> "http://" + AZURITE.getHost() + ":" + AZURITE.getMappedPort(10000) + "/devstoreaccount1");
        proprietes.add("telesoin.documents.bac-a-sable", () -> "true");
    }

    /** Un service de clés qui n'enveloppe pas : l'enveloppe est éprouvée ailleurs, sur son bac à sable. */
    @TestConfiguration
    static class ClesDEssai {
        @Bean
        @Primary
        ServiceDeCles serviceDeClesDEssai() {
            return new ServiceDeCles() {
                @Override
                public CleEnveloppee envelopper(IdentifiantEtablissement etablissement, byte[] cleDeDonnees) {
                    return new CleEnveloppee("essai/" + etablissement.code(), cleDeDonnees);
                }

                @Override
                public byte[] desenvelopper(IdentifiantEtablissement etablissement, CleEnveloppee cle) {
                    return cle.octets();
                }

                @Override
                public String pivoter(IdentifiantEtablissement etablissement) {
                    return "essai/" + etablissement.code();
                }

                @Override
                public void detruire(IdentifiantEtablissement etablissement) {
                    // Rien à détruire : aucune clé n'est créée.
                }
            };
        }
    }

    @Autowired private MockMvc mvc;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private DepotMesures mesures;
    @Autowired private DepotAlertes alertes;
    @Autowired private DepotConsultations consultations;
    @Autowired private DepotSyntheses syntheses;
    @Autowired private DepotAdministrationsDeMedicament administrations;

    private static AbstractMockHttpServletRequestBuilder<?> comme(AbstractMockHttpServletRequestBuilder<?> requete,
                                                       IdentifiantEtablissement ici, String qui, String role) {
        return requete.header("X-Telesoin-Utilisateur", qui).header("X-Telesoin-Etablissement", ici.code())
                .header("X-Telesoin-Roles", role);
    }

    private JsonNode lire(AbstractMockHttpServletRequestBuilder<?> requete) throws Exception {
        MockHttpServletResponse reponse = mvc.perform(requete).andReturn().getResponse();
        String corps = reponse.getContentAsString(StandardCharsets.UTF_8);
        assertThat(reponse.getStatus()).as(corps).isBetween(200, 299);
        return JSON.readTree(corps);
    }

    private UUID valeur(IdentifiantEtablissement ici, String referentiel, String code) throws Exception {
        for (JsonNode valeur : lire(comme(get("/api/referentiels/" + referentiel), ici, "inf.essai",
                "ROLE_TS_INTERVENANT"))) {
            if (valeur.get("code").asString().equals(code)) {
                return UUID.fromString(valeur.get("id").asString());
            }
        }
        throw new AssertionError("valeur absente des semences : " + referentiel + "/" + code);
    }

    private String deposer(IdentifiantEtablissement ici, String usager, UUID categorie, String nom, String type,
                           byte[] contenu) throws Exception {
        return lire(comme(multipart("/api/dossier-sante/usagers/" + usager + "/pieces-jointes")
                .file(new MockMultipartFile("fichier", nom, type, contenu)).param("categorie", categorie.toString())
                .param("titre", "Pièce " + nom), ici, "inf.essai", "ROLE_TS_INTERVENANT")).get("identifiant").asString();
    }

    /** Un PDF reconnu à son contenu, de la taille voulue : une vraie pièce, non un octet symbolique. */
    private static byte[] pdf(int taille) {
        byte[] octets = new byte[taille];
        ThreadLocalRandom.current().nextBytes(octets);
        byte[] entete = "%PDF-1.7\n".getBytes(StandardCharsets.US_ASCII);
        System.arraycopy(entete, 0, octets, 0, entete.length);
        return octets;
    }

    private void peuplerLaSante(IdentifiantEtablissement ici, IdentifiantUsager usager) throws Exception {
        Instant maintenant = Instant.now();
        for (int rang = 0; rang < 250; rang++) {
            mesures.enregistrer(Mesure.automatique(usager, ici, Parametre.SATURATION_OXYGENE, new BigDecimal("95"),
                    maintenant.minus(Duration.ofMinutes(rang + 1L)), maintenant, "OXY-1"));
        }
        for (int rang = 0; rang < 45; rang++) {
            alertes.enregistrer(Alerte.generer(new SignalementAlerte(usager, ici, "SPO2-BAS", "Saturation basse",
                    NiveauAlerte.URGENTE, Parametre.SATURATION_OXYGENE, new BigDecimal("87"), null, 1, null, null),
                    maintenant.minus(Duration.ofHours(rang + 1L))));
        }
        IdentifiantValeur type = new IdentifiantValeur(valeur(ici, Consultation.REFERENTIEL_DU_TYPE,
                "VISITE_A_DOMICILE"));
        for (int rang = 0; rang < 45; rang++) {
            consultations.enregistrer(Consultation.consigner(new Consultation.Ouverture(usager, ici, type,
                    "Suivi " + rang, maintenant.minus(Duration.ofDays(rang + 1L)), "inf.essai", null, null, null),
                    maintenant));
        }
        administrations.consigner(new AdministrationDeMedicament(UUID.randomUUID(),
                new AdministrationDeMedicament.Visee(usager, ici, UUID.randomUUID()),
                new AdministrationDeMedicament.Geste(IssueDAdministration.DONNEE, Optional.empty(),
                        Optional.of(maintenant.minus(Duration.ofHours(2))), Optional.of("1 comprimé de 50 mg"),
                        new IdentifiantValeur(valeur(ici, "voie-d-administration", "ORALE")), Optional.empty()),
                new AdministrationDeMedicament.Consignation("inf.essai", maintenant), Optional.empty(),
                Optional.empty()));
        for (int rang = 0; rang < 15; rang++) {
            syntheses.enregistrer(new SyntheseClinique(UUID.randomUUID(), usager, ici,
                    SyntheseClinique.Declencheur.DEMANDE_PROFESSIONNELLE, maintenant.minus(Duration.ofDays(rang)),
                    maintenant.minus(Duration.ofDays(rang + 3L)), maintenant.minus(Duration.ofDays(rang)), 4,
                    NiveauDePreoccupation.A_SURVEILLER, "Saturation en baisse.", "Vos mesures sont à surveiller.",
                    List.of(new Observation("Saturation", "Baisse de 3 points", "4 mesures")), List.of(), List.of(),
                    "local-" + rang, null));
        }
    }

    private static Map<String, byte[]> archive(byte[] octets) throws Exception {
        Map<String, byte[]> fichiers = new LinkedHashMap<>();
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(octets), StandardCharsets.UTF_8)) {
            for (ZipEntry entree = zip.getNextEntry(); entree != null; entree = zip.getNextEntry()) {
                fichiers.put(entree.getName(), zip.readAllBytes());
            }
        }
        return fichiers;
    }

    private static String sha256(byte[] octets) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(octets));
    }

    private static int elements(Map<String, byte[]> fichiers, String rubrique) throws Exception {
        return JSON.readTree(fichiers.get("rubriques/" + rubrique + ".json")).get("elements").size();
    }

    @Test
    @DisplayName("3.8, 22.2 — rien n'est tronqué; les pièces versées sont livrées à l'identique, dans les deux formats")
    void exportComplet() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        String louise = lire(comme(post("/api/registre-usagers"), ici, "essai.inscription", "ROLE_TS_INSCRIPTION")
                .contentType(MediaType.APPLICATION_JSON).content(JSON.writeValueAsString(Map.of("nam", nam(),
                        "nom", "Tremblay", "prenom", "Louise", "dateDeNaissance", "1948-03-12"))))
                .get("identifiant").asString();
        IdentifiantUsager usager = new IdentifiantUsager(UUID.fromString(louise));
        // Addenda 1, Q18 (ADR-0178) : un partenaire nommé au plan de Louise, son accès, une lecture, les retraits;
        // avant les libellés, que ses valeurs de référentiel reçoivent comme les autres.
        PartenairesDEssai.peupler(jdbc, ici, usager.valeur(), "export");
        jdbc.update("insert into libelle_referentiel (valeur_id, langue, libelle) select v.id, 'fr-CA', v.code "
                + "from valeur_referentiel v where v.etablissement = ? and not exists (select 1 from "
                + "libelle_referentiel l where l.valeur_id = v.id and l.langue = 'fr-CA')", ici.code());
        peuplerLaSante(ici, usager);
        byte[] resume = pdf(600 * 1024);
        byte[] autre = pdf(40 * 1024);
        UUID documents = valeur(ici, "categorie-de-piece-jointe", "DOCUMENT_CLINIQUE");
        String pieceResume = deposer(ici, louise, documents, "resume.pdf", "application/pdf", resume);
        String pieceAutre = deposer(ici, louise, documents, "autre.pdf", "application/pdf", autre);
        String photo = deposer(ici, louise, valeur(ici, "categorie-de-piece-jointe", "PHOTO_CLINIQUE"), "plaie.jpg",
                "image/jpeg", JPEG);
        lire(comme(post("/api/dossier-sante/usagers/" + louise + "/pieces-jointes/" + pieceAutre + "/retrait"), ici,
                "inf.essai", "ROLE_TS_INTERVENANT").contentType(MediaType.APPLICATION_JSON)
                .content("{\"motif\":\"Mauvais usager\"}"));

        MockHttpServletResponse zip = mvc.perform(comme(get("/api/registre-usagers/" + louise + "/dossier/export"),
                ici, PILOTE, "ROLE_TS_PILOTAGE")).andExpect(status().isOk()).andReturn().getResponse();
        byte[] octets = zip.getContentAsByteArray();
        assertThat(zip.getHeader("X-Telesoin-Empreinte-Sha256")).isEqualTo(sha256(octets));
        assertThat(zip.getHeader("Content-Length")).isEqualTo(String.valueOf(octets.length));
        Map<String, byte[]> fichiers = archive(octets);

        assertThat(elements(fichiers, "mesure")).as("plafond d'écran 60, page de 200").isEqualTo(250);
        assertThat(elements(fichiers, "alerte")).isEqualTo(45);
        assertThat(elements(fichiers, "consultation")).isEqualTo(45);
        assertThat(elements(fichiers, "aide_a_l_interpretation")).isEqualTo(15);
        // Addenda 1, Q40 (ADR-0176) : l'administration consignée part avec la rubrique « Médication ».
        assertThat(JSON.readTree(fichiers.get("rubriques/medication.json")).toString())
                .contains("Administration donnée", "1 comprimé de 50 mg");
        // Addenda 1, Q18 (ADR-0178) : les partenaires du plan, leurs accès et leurs lectures partent avec la rubrique
        // des plans d'intervention.
        assertThat(JSON.readTree(fichiers.get("rubriques/plan_d_intervention.json")).toString()).contains(
                "Partenaire nommé au plan : partenaire-export — role-export",
                "Accès au plan retiré à partenaire-export — motif : retrait-acces-export",
                "Plan lu au portail par partenaire-export (lecteur-export), version 1");
        assertThat(fichiers.get("pieces-jointes/" + pieceResume + "-resume.pdf")).isEqualTo(resume);
        assertThat(fichiers.get("pieces-jointes/" + photo + "-plaie.jpg")).isEqualTo(JPEG);
        assertThat(fichiers.keySet()).noneMatch(nom -> nom.contains(pieceAutre));
        JsonNode manifeste = JSON.readTree(fichiers.get("manifeste.json"));
        for (JsonNode fichier : manifeste.get("fichiers")) {
            assertThat(fichier.get("sha256").asString()).as(fichier.get("nom").asString())
                    .isEqualTo(sha256(fichiers.get(fichier.get("nom").asString())));
        }
        assertThat(manifeste.get("rubriquesIncluses").findValuesAsString("code")).contains("PIECES_JOINTES");
        assertThat(manifeste.get("rubriquesExclues").findValuesAsString("code")).doesNotContain("PIECES_JOINTES");
        JsonNode pieces = JSON.readTree(fichiers.get("rubriques/pieces_jointes.json")).get("pieces");
        assertThat(pieces).hasSize(3);
        assertThat(StreamSupport.stream(pieces.spliterator(), false)
                .filter(piece -> piece.get("identifiant").asString().equals(pieceAutre)).findFirst().orElseThrow()
                .get("motifDuRetrait").asString()).isEqualTo("Mauvais usager");

        MockHttpServletResponse fhir = mvc.perform(comme(get("/api/registre-usagers/" + louise + "/dossier/export")
                .param("format", "FHIR_R4"), ici, PILOTE, "ROLE_TS_PILOTAGE")).andExpect(status().isOk()).andReturn()
                .getResponse();
        byte[] bundle = fhir.getContentAsByteArray();
        assertThat(ReglesMinimalesFhirR4.violations(bundle)).isEmpty();
        List<JsonNode> documentsFhir = new ArrayList<>();
        JSON.readTree(bundle).get("entry").forEach(entree -> {
            JsonNode ressource = entree.get("resource");
            if (ressource.path("type").path("coding").path(0).path("code").asString().equals("PIECES_JOINTES")) {
                documentsFhir.add(ressource);
            }
        });
        assertThat(documentsFhir).hasSize(3);
        assertThat(documentsFhir).filteredOn(document -> document.get("status").asString().equals("current"))
                .extracting(document -> Base64.getDecoder().decode(document.get("content").get(0)
                        .get("attachment").get("data").asString())).containsExactlyInAnyOrder(resume, JPEG);
        assertThat(documentsFhir).filteredOn(document -> document.get("status").asString().equals("entered-in-error"))
                .singleElement().satisfies(document -> assertThat(document.get("content").get(0).get("attachment")
                        .has("data")).isFalse());
        JsonNode bundleLu = JSON.readTree(bundle);
        assertThat(StreamSupport.stream(bundleLu.get("entry").spliterator(), false).filter(entree -> entree
                .get("resource").path("type").path("coding").path(0).path("code").asString().equals("MESURE")).count())
                .isEqualTo(250);

        assertThat(jdbc.queryForList("select precision_de_l_acte from journal_utilisation where etablissement = ? "
                + "and auteur = ? and acte = 'EXPORTER_LE_DOSSIER_D_UN_USAGER' and reussi", String.class, ici.code(),
                PILOTE)).hasSize(2).allMatch(precision -> precision.endsWith("pièces jointes livrées : 2"));
    }

    /** Un NAM valide et propre à l'essai : la base refuse deux usagers au même NAM. */
    private static String nam() {
        String debut = "EXPC%02d%02d%02d".formatted(ThreadLocalRandom.current().nextInt(50, 100),
                ThreadLocalRandom.current().nextInt(1, 13), ThreadLocalRandom.current().nextInt(1, 29));
        return IntStream.rangeClosed(0, 99).mapToObj(fin -> debut + "%02d".formatted(fin))
                .filter(NumeroAssuranceMaladie::estValide).findFirst().orElseThrow();
    }
}
