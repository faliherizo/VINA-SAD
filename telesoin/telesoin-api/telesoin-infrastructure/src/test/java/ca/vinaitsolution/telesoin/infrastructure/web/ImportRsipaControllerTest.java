package ca.vinaitsolution.telesoin.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import ca.vinaitsolution.telesoin.application.usager.ConsulterLesEvaluationsRsipa;
import ca.vinaitsolution.telesoin.application.usager.GererLeFormatRsipa;
import ca.vinaitsolution.telesoin.application.usager.ImporterLesEvaluationsRsipa;
import ca.vinaitsolution.telesoin.application.usager.RapportDImportRsipa;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Les points d'entrée de l'import du RSIPA transmettent chaque geste au cas d'utilisation, dans le contexte (ADR-0177). */
@DisplayName("Points d'entrée de l'import du RSIPA (addenda 1, Q13; ADR-0177)")
class ImportRsipaControllerTest {

    private final GererLeFormatRsipa format = mock(GererLeFormatRsipa.class);
    private final ImporterLesEvaluationsRsipa importer = mock(ImporterLesEvaluationsRsipa.class);
    private final ConsulterLesEvaluationsRsipa evaluations = mock(ConsulterLesEvaluationsRsipa.class);
    private final FournisseurContexte fournisseur = mock(FournisseurContexte.class);
    private final HttpServletRequest requete = mock(HttpServletRequest.class);
    private final ContexteAutorisation contexte = new ContexteAutorisation("agent.accueil",
            IdentifiantEtablissement.capitaleNationale(), Set.of(), Set.of());

    @Test
    @DisplayName("format, essai et versement, pour l'établissement du contexte")
    void gestesDeLImport() {
        ImportRsipaController controleur = new ImportRsipaController(format, importer, fournisseur);
        GererLeFormatRsipa.VueFormatRsipa vue = new GererLeFormatRsipa.VueFormatRsipa(null, List.of(), List.of());
        GererLeFormatRsipa.CommandeFormat commande = new GererLeFormatRsipa.CommandeFormat(null, null, null, "RSIPA",
                Map.of(), "motif");
        ImporterLesEvaluationsRsipa.CommandeFichier fichier = new ImporterLesEvaluationsRsipa.CommandeFichier("a.csv",
                new byte[] {1});
        ImporterLesEvaluationsRsipa.CommandeVersement versement = new ImporterLesEvaluationsRsipa.CommandeVersement(
                "a.csv", new byte[] {1}, List.of());
        RapportDImportRsipa rapport = new RapportDImportRsipa("a.csv", "e", 0, null, List.of());
        when(fournisseur.depuis(requete)).thenReturn(contexte);
        when(format.consulter(contexte)).thenReturn(vue);
        when(format.decrire(contexte, commande)).thenReturn(vue);
        when(importer.essayer(contexte, fichier)).thenReturn(rapport);
        when(importer.verser(contexte, versement)).thenReturn(rapport);

        assertThat(controleur.consulterLeFormat(requete)).isSameAs(vue);
        assertThat(controleur.decrireLeFormat(requete, commande)).isSameAs(vue);
        assertThat(controleur.essayer(requete, fichier)).isSameAs(rapport);
        assertThat(controleur.verser(requete, versement)).isSameAs(rapport);
    }

    @Test
    @DisplayName("les évaluations versées, pour l'usager nommé au chemin")
    void evaluationsDeLUsager() {
        EvaluationsRsipaController controleur = new EvaluationsRsipaController(evaluations, fournisseur);
        UUID usager = UUID.randomUUID();
        ConsulterLesEvaluationsRsipa.VueEvaluationsRsipa vue = new ConsulterLesEvaluationsRsipa.VueEvaluationsRsipa(
                usager.toString(), List.of());
        when(fournisseur.depuis(requete)).thenReturn(contexte);
        when(evaluations.consulter(contexte, new IdentifiantUsager(usager))).thenReturn(vue);

        assertThat(controleur.consulter(requete, usager)).isSameAs(vue);
    }
}
