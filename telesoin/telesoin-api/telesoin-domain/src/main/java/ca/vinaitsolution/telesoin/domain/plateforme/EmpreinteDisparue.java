package ca.vinaitsolution.telesoin.domain.plateforme;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;

/**
 * Devis 16.12 (ADR-0086) — la base n'a plus d'empreinte d'environnement, pas même en attente.
 *
 * <p>La migration 126 la pose dans toute base, neuve ou déjà déployée; seule une main l'efface. Une base qui l'a
 * perdue pourrait être une copie de production dont on a voulu effacer la marque : le démarrage est refusé
 * plutôt que de l'estampiller à la nature déclarée.
 */
public class EmpreinteDisparue extends EnvironnementIncompatible {
    public EmpreinteDisparue() {
        super("refus.domaine.plateforme.empreinte-disparue",
                "Démarrage refusé : la base n'a plus d'empreinte d'environnement (table empreinte_d_environnement "
                + "vide). La migration 126 la pose dans toute base et rien ne l'efface hors d'une intervention manuelle "
                + "(Devis 16.12, ADR-0086). Faites établir l'origine de la base et rétablir son empreinte par la "
                + "personne autorisée, selon la procédure {{procedure}}.",
                ParametreDeRefus.texte("procedure", PROCEDURE));
    }
}
