package ca.vinaitsolution.telesoin.application.chronologie;

import static ca.vinaitsolution.telesoin.application.doubles.ConsignationDEssai.ICI;
import static ca.vinaitsolution.telesoin.application.doubles.ConsignationDEssai.MAINTENANT;
import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.doubles.DossierChronologiqueDEssai;
import ca.vinaitsolution.telesoin.domain.chronologie.SourceDeLHistorique;
import ca.vinaitsolution.telesoin.domain.chronologie.SourceDeLaChronologie;
import ca.vinaitsolution.telesoin.domain.consentement.DeclarationDeConsentement;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Contrat des ports {@link SourceDeLaChronologie} et {@link SourceDeLHistorique} (ADR-0042, ADR-0054), exécuté
 * contre chacune de leurs réalisations : la garde {@code estLisible} dit exactement ce que la lecture applique —
 * une source qui se dit illisible ne rend rien, et une personne sans aucune permission ne lit aucune rubrique.
 * C'est ce qui permet à l'export de dire « exclue faute de droit » sans se tromper.
 */
@DisplayName("Contrat des sources du dossier : la garde dit ce que la lecture applique")
class SourcesDuDossierContratTest {

    private final DossierChronologiqueDEssai essai = new DossierChronologiqueDEssai();
    private final List<ContexteAutorisation> personnes = List.of(essai.pilote, essai.infirmiere,
            new ContexteAutorisation("sans.droit", ICI, Set.of(), Set.of(), Set.of()),
            new ContexteAutorisation("inf.essai", ICI, Set.of(), Set.of(), Set.of("dossier-sante.dossier.consulter",
                    "usager.fiches.consulter")).avecPortee(Set.of("dossier-sante.dossier.consulter")));

    @BeforeEach
    void peupler() {
        essai.banc.consigner(essai.infirmiere, "APPEL_TELEPHONIQUE", MAINTENANT.minus(Duration.ofHours(3)));
        essai.plan(LocalDate.of(2026, 11, 1), "Chute récente");
        essai.demande(DossierChronologiqueDEssai.NORD, "Soins de plaie");
        essai.visite(LocalDate.of(2026, 11, 16), "Usagère hospitalisée");
        essai.consentement(DeclarationDeConsentement.Nature.ACCORD, 1, MAINTENANT.minus(Duration.ofDays(4)));
        essai.ficheModifiee(MAINTENANT.minus(Duration.ofDays(9)));
        essai.probleme("Diabète de type 2", MAINTENANT.minus(Duration.ofDays(3)));
    }

    @Test
    @DisplayName("chronologie : une source illisible ne rend rien; sans aucune permission, aucune n'est lisible")
    void chronologie() {
        for (SourceDeLaChronologie source : essai.sources.chronologie()) {
            for (ContexteAutorisation personne : personnes) {
                if (!source.estLisible(personne, essai.rita)) {
                    assertThat(source.elements(personne, essai.rita))
                            .as("%s pour %s", source.getClass().getSimpleName(), personne.identifiantUtilisateur())
                            .isEmpty();
                }
            }
            assertThat(source.estLisible(personnes.get(2), essai.rita)).as(source.getClass().getSimpleName()).isFalse();
        }
        assertThat(essai.sources.chronologie()).as("au moins une source lisible du pilotage rend des éléments")
                .anyMatch(source -> source.estLisible(essai.pilote, essai.rita)
                        && !source.elements(essai.pilote, essai.rita).isEmpty());
    }

    @Test
    @DisplayName("historique : une source illisible ne rend rien; sans aucune permission, aucune n'est lisible")
    void historique() {
        for (SourceDeLHistorique source : essai.sources.historique()) {
            for (ContexteAutorisation personne : personnes) {
                if (!source.estLisible(personne, essai.rita)) {
                    assertThat(source.modifications(personne, essai.rita))
                            .as("%s pour %s", source.getClass().getSimpleName(), personne.identifiantUtilisateur())
                            .isEmpty();
                }
            }
            assertThat(source.estLisible(personnes.get(2), essai.rita)).as(source.getClass().getSimpleName()).isFalse();
        }
        assertThat(essai.sources.historique()).as("au moins une source lisible du pilotage rend des modifications")
                .anyMatch(source -> source.estLisible(essai.pilote, essai.rita)
                        && !source.modifications(essai.pilote, essai.rita).isEmpty());
    }
}
