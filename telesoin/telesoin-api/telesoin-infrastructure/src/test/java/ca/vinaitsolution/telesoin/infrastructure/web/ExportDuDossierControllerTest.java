package ca.vinaitsolution.telesoin.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.chronologie.ConsulterLeDossierChronologique;
import ca.vinaitsolution.telesoin.application.chronologie.DossierProduit;
import ca.vinaitsolution.telesoin.application.chronologie.ExporterLeDossier;
import ca.vinaitsolution.telesoin.domain.chronologie.DossierExporte;
import ca.vinaitsolution.telesoin.domain.chronologie.FormatDuDossierExporte;
import ca.vinaitsolution.telesoin.domain.chronologie.PaquetDuDossier;
import ca.vinaitsolution.telesoin.domain.chronologie.ProducteurDuPaquetDuDossier;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;

/**
 * Critère 3.8 (ADR-0054) — la réponse de l'export : l'archive en pièce jointe, jamais mise en cache, son
 * empreinte en en-tête. Le parcours complet, droits et journal compris, est éprouvé sur PostgreSQL
 * ({@code ExportDuDossierSurPostgresTest}).
 */
@DisplayName("Export du dossier — réponse HTTP")
class ExportDuDossierControllerTest {

    private static final UUID USAGER = new UUID(4, 19);
    private static final String EMPREINTE = "ab".repeat(32);

    private final ContexteAutorisation pilote = new ContexteAutorisation("pilote.essai",
            new IdentifiantEtablissement("SQ-CN"), Set.of(), EnumSet.of(Role.ROLE_TS_PILOTAGE));
    private final IdentifiantUsager[] recu = new IdentifiantUsager[1];
    private final FormatDuDossierExporte[] formatRecu = new FormatDuDossierExporte[1];

    /** Chaque format a son producteur : le constructeur l'exige, l'essai ne s'en sert pas. */
    private static List<ProducteurDuPaquetDuDossier> producteurs() {
        return Arrays.stream(FormatDuDossierExporte.values()).<ProducteurDuPaquetDuDossier>map(
                format -> new ProducteurDuPaquetDuDossier() {
                    @Override
                    public FormatDuDossierExporte format() {
                        return format;
                    }

                    @Override
                    public PaquetDuDossier produire(DossierExporte dossier) {
                        throw new UnsupportedOperationException();
                    }
                }).toList();
    }

    private ResponseEntity<byte[]> reponse(FormatDuDossierExporte format, String nom, byte[] octets) {
        ExporterLeDossier exporter = new ExporterLeDossier(
                new ConsulterLeDossierChronologique.Sources(List.of(), List.of()), null, producteurs()) {
            @Override
            public DossierProduit exporter(ContexteAutorisation contexte, IdentifiantUsager usager,
                                           FormatDuDossierExporte demande) {
                assertThat(contexte).isSameAs(pilote);
                recu[0] = usager;
                formatRecu[0] = demande;
                return new DossierProduit(demande, new PaquetDuDossier(nom, octets, EMPREINTE));
            }
        };
        FournisseurContexte fournisseur = new FournisseurContexte(null) {
            @Override
            public ContexteAutorisation depuis(HttpServletRequest requete) {
                return pilote;
            }
        };
        return new ExportDuDossierController(exporter, fournisseur).exporter(new MockHttpServletRequest(), USAGER,
                format);
    }

    @Test
    @DisplayName("archive en pièce jointe sous son nom, sans cache, empreinte en en-tête; contexte et usager transmis")
    void reponse() {
        ResponseEntity<byte[]> reponse = reponse(FormatDuDossierExporte.ARCHIVE,
                "dossier-" + USAGER + "-2026-11-20.zip", new byte[] {'P', 'K'});

        assertThat(recu[0]).isEqualTo(new IdentifiantUsager(USAGER));
        assertThat(formatRecu[0]).isEqualTo(FormatDuDossierExporte.ARCHIVE);
        assertThat(reponse.getStatusCode().value()).isEqualTo(200);
        assertThat(reponse.getHeaders().getContentType()).hasToString("application/zip");
        assertThat(reponse.getHeaders().getFirst(HttpHeaders.CONTENT_DISPOSITION))
                .isEqualTo("attachment; filename=\"dossier-" + USAGER + "-2026-11-20.zip\"");
        assertThat(reponse.getHeaders().getCacheControl()).isEqualTo("no-store");
        assertThat(reponse.getHeaders().getFirst(ExportDuDossierController.EMPREINTE)).isEqualTo(EMPREINTE);
        assertThat(reponse.getBody()).containsExactly('P', 'K');
    }

    @Test
    @DisplayName("FHIR R4 : le Bundle en pièce jointe, annoncé application/fhir+json, empreinte en en-tête")
    void fhir() {
        ResponseEntity<byte[]> reponse = reponse(FormatDuDossierExporte.FHIR_R4,
                "dossier-" + USAGER + "-2026-11-20.fhir.json", new byte[] {'{', '}'});

        assertThat(formatRecu[0]).isEqualTo(FormatDuDossierExporte.FHIR_R4);
        assertThat(reponse.getHeaders().getContentType()).hasToString("application/fhir+json");
        assertThat(reponse.getHeaders().getFirst(HttpHeaders.CONTENT_DISPOSITION))
                .isEqualTo("attachment; filename=\"dossier-" + USAGER + "-2026-11-20.fhir.json\"");
        assertThat(reponse.getHeaders().getFirst(ExportDuDossierController.EMPREINTE)).isEqualTo(EMPREINTE);
    }
}
