package ca.vinaitsolution.telesoin.infrastructure.chronologie;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.chronologie.DossierExporte;
import ca.vinaitsolution.telesoin.domain.chronologie.FormatDuDossierExporte;
import ca.vinaitsolution.telesoin.domain.chronologie.PaquetDuDossier;
import ca.vinaitsolution.telesoin.domain.chronologie.ProducteurDuPaquetDuDossier;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * Contrat du port {@link ProducteurDuPaquetDuDossier} (ADR-0054, ADR-0088), exécuté contre chaque réalisation :
 * l'archive ZIP comme le Bundle FHIR R4 rendent un fichier non vide, nommé par l'identifiant au registre et le jour
 * de l'export, sans nom ni NAM, avec l'empreinte SHA-256 de ses octets. (Le PDF de l'archive se date à sa
 * production : seul le Bundle FHIR promet les mêmes octets pour le même dossier, PaquetDuDossierFhirTest.)
 */
@DisplayName("Contrat des producteurs de l'export du dossier")
class ProducteursDuDossierContratTest {

    static Stream<ProducteurDuPaquetDuDossier> producteurs() {
        return Stream.of(new PaquetDuDossierZip(), new PaquetDuDossierFhir());
    }

    @ParameterizedTest
    @MethodSource("producteurs")
    @DisplayName("fichier non vide, nommé sans nom ni NAM, avec l'empreinte de ses octets")
    void contrat(ProducteurDuPaquetDuDossier producteur) {
        DossierExporte dossier = PaquetDuDossierFhirTest.peuple();

        PaquetDuDossier paquet = producteur.produire(dossier);

        assertThat(paquet.octets()).isNotEmpty();
        assertThat(paquet.empreinte()).isEqualTo(PaquetDuDossierZip.sha256(paquet.octets()));
        assertThat(paquet.nomDeFichier()).startsWith("dossier-" + dossier.entete().usager().identifiant().valeur()
                + "-2026-11-20.").doesNotContain("Tremblay").doesNotContain("Rita");
    }

    @Test
    @DisplayName("chaque format a une réalisation, et une seule")
    void unProducteurParFormat() {
        List<FormatDuDossierExporte> formats = producteurs().map(ProducteurDuPaquetDuDossier::format).toList();
        assertThat(formats).containsExactlyInAnyOrder(FormatDuDossierExporte.values());
        assertThat(Arrays.asList(FormatDuDossierExporte.values())).hasSameSizeAs(formats);
    }
}
