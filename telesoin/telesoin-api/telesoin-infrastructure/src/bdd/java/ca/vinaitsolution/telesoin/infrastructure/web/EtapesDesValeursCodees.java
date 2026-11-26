package ca.vinaitsolution.telesoin.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.parc.FamilleAppareil;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Quand;

/**
 * Étapes de « Valeurs codées exposées dans la langue choisie » (US-491, CE-01 à CE-03). La requête est posée par
 * l'étape commune « une requête en … » ({@link EtapesDesRefusDansLaLangueChoisie}), qui l'oublie après chaque
 * scénario.
 */
public class EtapesDesValeursCodees {

    private final LibellesDesValeurs valeurs = new LibellesDesValeurs();
    private String lu;

    @Quand("on lit le libellé de la famille d'appareils {string}")
    public void libelleDeLaFamille(String famille) {
        FamilleAppareil valeur = FamilleAppareil.valueOf(famille);
        lu = valeurs.libelle(valeur, valeur.libelle());
    }

    @Quand("on lit le libellé d'une valeur hors fichier, rédigé {string}")
    public void libelleHorsFichier(String francais) {
        lu = valeurs.libelle(HorsFichier.VALEUR, francais);
    }

    @Alors("le libellé lu est {string}")
    public void libelleLu(String attendu) {
        assertThat(lu).isEqualTo(attendu);
    }

    private enum HorsFichier { VALEUR }
}
