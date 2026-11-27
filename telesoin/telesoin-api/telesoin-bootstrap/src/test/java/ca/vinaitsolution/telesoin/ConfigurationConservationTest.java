package ca.vinaitsolution.telesoin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import ca.vinaitsolution.telesoin.application.plateforme.ParametresDEtablissement;
import ca.vinaitsolution.telesoin.domain.conservation.LieuDArchivage;
import ca.vinaitsolution.telesoin.domain.conservation.ReglesDArchivage;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.ConfigurationDeModule;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Critère 3.8 (ADR-0138) — la durée et le lieu de l'archive, paramètres du module « conservation ». */
@DisplayName("Réglages d'archivage lus aux paramètres de l'établissement (critère 3.8, ADR-0138)")
class ConfigurationConservationTest {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private final ParametresDEtablissement parametres = mock(ParametresDEtablissement.class);

    private void fixer(Map<String, String> valeurs) {
        when(parametres.enVigueur(ICI, ConfigurationConservation.MODULE)).thenReturn(new ConfigurationDeModule(
                new CleDeModule(ConfigurationConservation.MODULE), new TreeMap<>(valeurs)));
    }

    @Test
    @DisplayName("défaut : rien n'est déclaré, l'archivage sera refusé")
    void parDefaut() {
        fixer(Map.of());
        assertThat(ConfigurationConservation.reglesDArchivage(parametres, ICI)).isEqualTo(ReglesDArchivage.nonDeclarees());
    }

    @Test
    @DisplayName("les valeurs fixées à l'écran Paramètres deviennent les réglages d'archivage")
    void valeursFixees() {
        fixer(Map.of(ReglesDArchivage.PARAMETRE_DUREE, "84", ReglesDArchivage.PARAMETRE_LIEU,
                "ENTREPOT_DE_LA_PLATEFORME", ReglesDArchivage.PARAMETRE_PERMANENTE, "false"));
        assertThat(ConfigurationConservation.reglesDArchivage(parametres, ICI)).isEqualTo(new ReglesDArchivage(
                Optional.of(84), false, Optional.of(LieuDArchivage.ENTREPOT_DE_LA_PLATEFORME), Optional.empty()));
    }

    @Test
    @DisplayName("le module « conservation » déclare les quatre paramètres, et leur défaut ne déclare rien")
    void parametresDuModule() {
        assertThat(new ConfigurationModules().moduleConservation().parametres().champs())
                .extracting(champ -> champ.cle() + "=" + champ.defaut())
                .contains("archivageDureeMois=0", "archivageConservationPermanente=false",
                        "archivageLieu=NON_DECLARE", "archivageDestination=null");
    }
}
