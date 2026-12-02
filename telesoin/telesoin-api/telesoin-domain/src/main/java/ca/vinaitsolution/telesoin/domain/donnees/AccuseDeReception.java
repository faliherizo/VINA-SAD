package ca.vinaitsolution.telesoin.domain.donnees;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.function.Supplier;

/**
 * Accusé de réception du paquet de fin de contrat, donné par l'organisme.
 *
 * <p>L'auteur est nommé — personne et fonction — parce que l'accusé engage l'organisme : c'est lui
 * qui atteste avoir reçu ses données, et la plateforme n'a plus de session de l'établissement à qui
 * l'attribuer (les sessions cessent à l'engagement de la clôture).
 */
public record AccuseDeReception(Instant accuseA, String signataire, String fonction) {

    static final int LONGUEUR_MAXIMALE = 128;

    public AccuseDeReception {
        if (accuseA == null) {
            throw new RegleMetierViolee("refus.domaine.donnees.accuse-reception-porte-date",
                    "Un accusé de réception porte sa date.");
        }
        signataire = obligatoire(signataire, () -> new RegleMetierViolee(
                "refus.domaine.donnees.accuse-reception-nomme-son-signataire",
                "Indiquez le nom de la personne qui accuse réception."));
        fonction = obligatoire(fonction, () -> new RegleMetierViolee(
                "refus.domaine.donnees.accuse-reception-nomme-la-fonction",
                "Indiquez la fonction de la personne qui accuse réception."));
    }

    private static String obligatoire(String valeur, Supplier<RegleMetierViolee> manquante) {
        if (valeur == null || valeur.isBlank()) {
            throw manquante.get();
        }
        String nettoyee = valeur.strip();
        if (nettoyee.length() > LONGUEUR_MAXIMALE) {
            throw new RegleMetierViolee("refus.domaine.donnees.nom-fonction-tiennent-chacun-128-caracteres-plus",
                    "Le nom et la fonction tiennent chacun en 128 caractères au plus.");
        }
        return nettoyee;
    }
}
