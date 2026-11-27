package ca.vinaitsolution.telesoin.domain.tournee;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;

/**
 * Une valeur du dossier emportée au paquet de tournée pour préremplir une question hors ligne (critère 6.8, ADR-0143) :
 * pour un usager visité, un formulaire emporté et l'une de ses questions qui déclare une source, la valeur lue, ce que
 * l'écran en dit, et l'instant de la lecture. Rien d'autre du dossier ne part avec elle.
 *
 * <p>Elle voyage dans le paquet, chiffré au coffre de l'appareil et effacé avec lui (ADR-0050, ADR-0078, ADR-0129); au
 * rejeu, l'appareil la renvoie avec la saisie qui l'a reprise, et le serveur la compare à la valeur courante.
 *
 * @param formulaire code du formulaire emporté
 * @param question   code de la question préremplie
 * @param libelle    la source telle que l'écran la nomme (« Nom (fiche de l'usager) »)
 * @param valeur     la valeur lue au dossier
 * @param lueA       instant de la lecture, à la composition du paquet
 */
public record PreremplissageDeTournee(String formulaire, String question, String libelle, String valeur,
                                      Instant lueA) {

    public PreremplissageDeTournee {
        if (vide(formulaire) || vide(question) || vide(libelle) || valeur == null || lueA == null) {
            throw new RegleMetierViolee("refus.domaine.tournee.preremplissage-complet",
                    "Une valeur emportée nomme son formulaire, sa question et sa source, et porte sa valeur et "
                            + "l'instant de sa lecture.");
        }
    }

    private static boolean vide(String texte) {
        return texte == null || texte.isBlank();
    }
}
