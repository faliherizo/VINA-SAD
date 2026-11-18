package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.List;

/**
 * Ce qu'un historique en ajout seul apporte de neuf à l'enregistrement (FONC-T02).
 *
 * <p>Le domaine ne retire ni ne réordonne jamais une transition, un élément de synthèse : son
 * historique commence par les lignes déjà en base, dans leur ordre de relecture. Les lignes à écrire
 * sont donc exactement celles qui suivent. Les réécrire toutes — ce que faisait une collection
 * {@code orphanRemoval} — effaçait puis réinsérait l'historique à chaque enregistrement, avec des
 * identifiants renouvelés : l'historique restait lisible, mais n'était plus celui qu'on avait écrit.
 */
final class HistoriqueEnAjoutSeul {

    private HistoriqueEnAjoutSeul() {
    }

    /**
     * Les éléments de {@code historique} qui ne sont pas encore en base.
     *
     * @throws IllegalStateException si l'historique est plus court que ce qui est en base : l'écrire
     *         reviendrait à effacer des lignes, ce que ni le domaine ni la base n'admettent.
     */
    static <T> List<T> aAjouter(List<T> historique, int dejaEnregistres) {
        if (historique.size() < dejaEnregistres) {
            throw new IllegalStateException("Historique en ajout seul raccourci : " + dejaEnregistres
                    + " lignes en base, " + historique.size() + " à enregistrer.");
        }
        return historique.subList(dejaEnregistres, historique.size());
    }
}
