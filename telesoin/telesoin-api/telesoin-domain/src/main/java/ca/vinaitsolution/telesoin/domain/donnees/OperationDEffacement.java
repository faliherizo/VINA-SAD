package ca.vinaitsolution.telesoin.domain.donnees;

import ca.vinaitsolution.telesoin.domain.journal.Empreinte;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/**
 * Ce qui a été effacé d'une table : le nombre de lignes, l'empreinte de leur contenu, et le
 * recomptage fait après coup (annexe 10.23.06 A, « Validation technique »).
 *
 * @param empreinte SHA-256 du contenu des lignes effacées, triées : la preuve de <em>quoi</em> a été
 *                  effacé, sans en garder une copie
 * @param restantes lignes encore trouvées par la même sélection après l'effacement
 */
public record OperationDEffacement(String table, long lignes, Empreinte empreinte, long restantes) {

    public OperationDEffacement {
        if (table == null || table.isBlank() || empreinte == null) {
            throw new RegleMetierViolee("refus.domaine.donnees.operation-effacement-nomme-table-porte-empreinte",
                    "Une opération d'effacement nomme sa table et porte son empreinte.");
        }
        if (lignes < 0 || restantes < 0) {
            throw new RegleMetierViolee("refus.domaine.donnees.nombre-lignes-negatif",
                    "Un nombre de lignes n'est pas négatif.");
        }
    }
}
