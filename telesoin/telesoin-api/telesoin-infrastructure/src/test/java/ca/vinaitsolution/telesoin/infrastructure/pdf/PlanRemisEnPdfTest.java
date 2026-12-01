package ca.vinaitsolution.telesoin.infrastructure.pdf;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.plan.RedactionDuPlanRemis;
import ca.vinaitsolution.telesoin.application.plateforme.TraductionDesLibelles;
import ca.vinaitsolution.telesoin.domain.libelle.LangueDeLibelle;
import ca.vinaitsolution.telesoin.domain.plan.SituationDeLaVersion;
import ca.vinaitsolution.telesoin.infrastructure.plateforme.TraductionParRessources;
import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.parser.PdfTextExtractor;
import java.io.IOException;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Le plan remis à l'usager (addenda 1, Q19; ADR-0179) : ce que le document dit, en français et en anglais, avec les
 * libellés livrés dans {@code i18n/libelles*.properties}. Sa conformité PDF/A-2b est éprouvée par veraPDF à part
 * ({@link PlanRemisEnPdfAVeraPdfTest}).
 */
@DisplayName("Plan remis à l'usager en PDF — contenu et langues (ADR-0179)")
class PlanRemisEnPdfTest {

    private static final LangueDeLibelle ANGLAIS = new LangueDeLibelle("en");
    private static final LangueDeLibelle ESPAGNOL = new LangueDeLibelle("es");
    private static final PlanRemisEnPdf REDACTION = new PlanRemisEnPdf(new TraductionParRessources(),
            List.of(LangueDeLibelle.FRANCAIS, ANGLAIS, ESPAGNOL));

    private static String texte(RedactionDuPlanRemis.Document document) throws IOException {
        PdfReader lecteur = new PdfReader(document.contenu());
        StringBuilder texte = new StringBuilder();
        for (int page = 1; page <= lecteur.getNumberOfPages(); page++) {
            texte.append(new PdfTextExtractor(lecteur).getTextFromPage(page)).append('\n');
        }
        return texte.toString().replaceAll("\\s+", " ");
    }

    @Test
    @DisplayName("seules les langues du catalogue où le document est rédigé sont offertes")
    void langues() {
        assertThat(REDACTION.langues()).containsExactlyInAnyOrder(LangueDeLibelle.FRANCAIS, ANGLAIS);
    }

    @Test
    @DisplayName("en français : le destinataire, le plan, la version en vigueur, chaque élément et la remise")
    void francais() throws IOException {
        RedactionDuPlanRemis.Document document = REDACTION.rediger(PlansRemisDEssai.plan(LangueDeLibelle.FRANCAIS,
                SituationDeLaVersion.EN_VIGUEUR, PlansRemisDEssai.deuxElements()));

        assertThat(document.typeDeContenu()).isEqualTo("application/pdf");
        assertThat(texte(document)).contains("Plan d'intervention remis à l'usager",
                "Plan thérapeutique infirmier (PTI) — PTI de M. Gagnon", "Remis à Paul Gagnon, né(e) le 1 janvier 1940",
                "Établissement : SQ-CN", "Version 2, en vigueur à partir du 11 mars 2027",
                "C'est la version en vigueur le jour de la remise.", "Raison de cette version : Bilan de la semaine",
                "Élément 1", "Problématique : Plaie au talon → pression", "Objectif : Cicatrisation complète",
                "Moyens : Pansement aux deux jours", "Responsables : Julie Tremblay", "Échéance : 15 avril 2027",
                "Résultat attendu : Plaie refermée", "État : en cours", "Élément 2", "État : cessé",
                "Motif de la cessation : Hébergement en CHSLD", "par inf.tremblay", "America/Toronto");
        assertThat(texte(document)).doesNotContain("Responsables : ,", "Résultat atteint");
    }

    @Test
    @DisplayName("en anglais : les libellés et les dates en anglais, les textes saisis tels qu'ils ont été écrits")
    void anglais() throws IOException {
        String texte = texte(REDACTION.rediger(PlansRemisDEssai.plan(ANGLAIS, SituationDeLaVersion.REMPLACEE,
                PlansRemisDEssai.deuxElements())));

        assertThat(texte).contains("Intervention plan handed to the user", "born on January 1, 1940",
                "Version 2, in effect from March 11, 2027", "Caution: a more recent version of this plan is in effect",
                "Goal: Cicatrisation complète", "Status: ongoing", "Status: stopped");
    }

    @Test
    @DisplayName("une version à venir et sans élément le dit; une clé que la langue ne rédige pas retombe sur le français")
    void aVenirSansElementEtRepli() throws IOException {
        TraductionParRessources ressources = new TraductionParRessources();
        TraductionDesLibelles titreSeul = new TraductionDesLibelles() {
            @Override
            public Optional<String> traduire(String cle) {
                return ressources.traduire(cle);
            }

            @Override
            public Optional<String> traduire(String cle, LangueDeLibelle langue) {
                return cle.endsWith(".titre") ? Optional.of("Plan de intervención") : Optional.empty();
            }
        };
        String texte = texte(new PlanRemisEnPdf(titreSeul, Set.of(ESPAGNOL)).rediger(PlansRemisDEssai.plan(ESPAGNOL,
                SituationDeLaVersion.A_VENIR, List.of())));

        assertThat(texte).contains("Plan de intervención", "Cette version n'est pas encore en vigueur",
                "Ce plan ne porte aucun élément.");
    }

    @Test
    @DisplayName("un libellé que nulle langue ne livre est une erreur de livraison, dite par sa clé")
    void libelleNonLivre() {
        PlanRemisEnPdf sansLibelles = new PlanRemisEnPdf(cle -> Optional.empty(), Set.of());
        assertThatThrownBy(() -> sansLibelles.rediger(PlansRemisDEssai.plan(LangueDeLibelle.FRANCAIS,
                SituationDeLaVersion.EN_VIGUEUR, List.of())))
                .isInstanceOf(IllegalStateException.class).hasMessage("Libellé non livré : document.plan-remis.titre");
    }
}
