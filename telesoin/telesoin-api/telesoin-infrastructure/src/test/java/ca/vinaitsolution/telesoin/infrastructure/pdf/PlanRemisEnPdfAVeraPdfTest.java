package ca.vinaitsolution.telesoin.infrastructure.pdf;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.libelle.LangueDeLibelle;
import ca.vinaitsolution.telesoin.domain.plan.SituationDeLaVersion;
import ca.vinaitsolution.telesoin.essais.EssaiDIntegration;
import ca.vinaitsolution.telesoin.infrastructure.plateforme.TraductionParRessources;
import java.util.List;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Le plan remis à l'usager (ADR-0179) est soumis à veraPDF, le validateur de référence de la PDF Association, sous le
 * profil PDF/A-2b, comme le document lisible du dossier (ADR-0099) : zéro non-conformité exigée.
 */
@EssaiDIntegration
@DisplayName("Plan remis à l'usager validé PDF/A-2b par veraPDF (ADR-0179)")
class PlanRemisEnPdfAVeraPdfTest {

    private static ValidateurVeraPdf verapdf;

    @BeforeAll
    static void demarrer() {
        verapdf = new ValidateurVeraPdf();
    }

    @AfterAll
    static void arreter() {
        verapdf.close();
    }

    @Test
    @DisplayName("en français et en anglais, avec ses éléments, le document est conforme")
    void conforme() throws Exception {
        PlanRemisEnPdf redaction = new PlanRemisEnPdf(new TraductionParRessources(),
                List.of(LangueDeLibelle.FRANCAIS, new LangueDeLibelle("en")));
        for (LangueDeLibelle langue : redaction.langues()) {
            ValidateurVeraPdf.Rapport rapport = verapdf.valider(redaction.rediger(PlansRemisDEssai.plan(langue,
                    SituationDeLaVersion.EN_VIGUEUR, PlansRemisDEssai.deuxElements())).contenu(), "2b");

            assertThat(rapport.nonConformites()).as("règles enfreintes en " + langue).isEmpty();
            assertThat(rapport.conforme()).isTrue();
            assertThat(rapport.reglesVerifiees()).isGreaterThan(100);
        }
    }
}
