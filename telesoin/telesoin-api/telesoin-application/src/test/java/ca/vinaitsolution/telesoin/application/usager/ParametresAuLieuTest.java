package ca.vinaitsolution.telesoin.application.usager;

import static ca.vinaitsolution.telesoin.application.doubles.ParametresSadParLieuDEssai.ICI;
import static ca.vinaitsolution.telesoin.application.doubles.ParametresSadParLieuDEssai.JOUR;
import static ca.vinaitsolution.telesoin.application.doubles.ParametresSadParLieuDEssai.NUIT;
import static ca.vinaitsolution.telesoin.application.doubles.ParametresSadParLieuDEssai.SANS_UNITE;
import static ca.vinaitsolution.telesoin.application.doubles.ParametresSadParLieuDEssai.U1;
import static ca.vinaitsolution.telesoin.application.doubles.ParametresSadParLieuDEssai.U2;
import static ca.vinaitsolution.telesoin.application.doubles.ParametresSadParLieuDEssai.U3;
import static ca.vinaitsolution.telesoin.application.doubles.ParametresSadParLieuDEssai.systeme;
import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.doubles.ParametresSadParLieuDEssai;
import ca.vinaitsolution.telesoin.application.intervention.SeuilDeNoteTardive;
import ca.vinaitsolution.telesoin.application.planification.SuivreLaRouteExecutee;
import ca.vinaitsolution.telesoin.application.tournee.ReglesDeLaTourneeDeLEtablissement;
import ca.vinaitsolution.telesoin.domain.organisation.CibleDeSurcharge;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * US-613 (ADR-0214) — où se lit un paramètre : l'équipe à son unité, l'intervenante à son port d'attache, l'usager à
 * son territoire de résidence; ce qu'on ne sait pas situer lit l'établissement.
 */
@DisplayName("Paramètres au lieu de ce qu'ils règlent (US-613)")
class ParametresAuLieuTest {

    private static final String PLANIFICATION = "planification";
    private static final String TOLERANCE = SuivreLaRouteExecutee.PARAMETRE_TOLERANCE;
    private static final String NOTES = SeuilDeNoteTardive.MODULE;
    private static final String SEUIL = SeuilDeNoteTardive.PARAMETRE;

    @Test
    @DisplayName("une équipe lit son unité, puis son territoire; une équipe sans unité connue, l'établissement")
    void equipe() {
        ParametresAuLieu lieux = new ParametresSadParLieuDEssai()
                .etablissement(PLANIFICATION, TOLERANCE, "20")
                .surcharger(CibleDeSurcharge.territoire("GASPE"), PLANIFICATION, TOLERANCE, "30")
                .surcharger(CibleDeSurcharge.unite("CLSC-GAS"), PLANIFICATION, TOLERANCE, "5")
                .lieux();

        assertThat(lieux.deLEquipe(systeme(), PLANIFICATION, JOUR).entier(TOLERANCE)).isEqualTo(5);
        assertThat(lieux.deLEquipe(systeme(), PLANIFICATION, NUIT).entier(TOLERANCE)).isEqualTo(30);
        assertThat(lieux.deLEquipe(systeme(), PLANIFICATION, SANS_UNITE).entier(TOLERANCE)).isEqualTo(20);
        assertThat(lieux.deLEquipe(systeme(), PLANIFICATION, new IdentifiantEquipe(UUID.randomUUID()))
                .entier(TOLERANCE)).as("équipe inconnue").isEqualTo(20);
        assertThat(lieux.deLEtablissement(ICI, PLANIFICATION).entier(TOLERANCE)).isEqualTo(20);
    }

    @Test
    @DisplayName("une intervenante lit son port d'attache; sans port d'attache, l'établissement")
    void intervenante() {
        String conservation = ReglesDeLaTourneeDeLEtablissement.CONSERVATION;
        ParametresAuLieu lieux = new ParametresSadParLieuDEssai()
                .surcharger(CibleDeSurcharge.unite("CLSC-PAB"), ReglesDeLaTourneeDeLEtablissement.MODULE,
                        conservation, "8")
                .lieux();

        assertThat(lieux.deLIntervenant(systeme(), ReglesDeLaTourneeDeLEtablissement.MODULE, "inf.a")
                .entier(conservation)).isEqualTo(8);
        assertThat(lieux.deLIntervenant(systeme(), ReglesDeLaTourneeDeLEtablissement.MODULE, "inf.b")
                .entier(conservation)).as("défaut du module").isEqualTo(24);
    }

    @Test
    @DisplayName("un usager lit son territoire de résidence; non rattaché, l'établissement — même lus d'un coup")
    void usager() {
        ParametresAuLieu lieux = new ParametresSadParLieuDEssai()
                .etablissement(NOTES, SEUIL, "1440")
                .surcharger(CibleDeSurcharge.territoire("GASPE"), NOTES, SEUIL, "240")
                .surcharger(CibleDeSurcharge.unite("CLSC-PAB"), NOTES, SEUIL, "120")
                .lieux();

        assertThat(lieux.deLUsager(systeme(), NOTES, U1).entier(SEUIL))
                .as("l'unité ne surcharge pas un paramètre lu au territoire de l'usager").isEqualTo(240);
        assertThat(lieux.deLUsager(systeme(), NOTES, U2).entier(SEUIL)).isEqualTo(1440);
        assertThat(lieux.deLUsager(systeme(), NOTES, U3).entier(SEUIL)).isEqualTo(1440);
        assertThat(lieux.desUsagers(systeme(), NOTES, List.of(U1, U2, U3)))
                .containsOnlyKeys(U1, U2, U3)
                .hasEntrySatisfying(U1, configuration -> assertThat(configuration.entier(SEUIL)).isEqualTo(240))
                .hasEntrySatisfying(U3, configuration -> assertThat(configuration.entier(SEUIL)).isEqualTo(1440));
    }
}
