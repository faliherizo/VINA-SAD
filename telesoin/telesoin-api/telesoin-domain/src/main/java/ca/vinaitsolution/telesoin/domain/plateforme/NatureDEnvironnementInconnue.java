package ca.vinaitsolution.telesoin.domain.plateforme;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/** Devis 16.12 (ADR-0086) — la nature déclarée par une instance ne désigne aucun environnement connu. */
public class NatureDEnvironnementInconnue extends RegleMetierViolee {
    public NatureDEnvironnementInconnue(String valeur) {
        super("refus.domaine.plateforme.nature-d-environnement-inconnue",
                "La nature d'environnement déclarée (TELESOIN_ENVIRONNEMENT) vaut « {{valeur}} », qui n'en "
                + "désigne aucune. Déclarez l'une de : production, recette (ou test), formation, developpement. Le "
                + "démarrage est refusé plutôt que de deviner (Devis 16.12, ADR-0086).",
                ParametreDeRefus.texte("valeur", valeur));
    }
}
