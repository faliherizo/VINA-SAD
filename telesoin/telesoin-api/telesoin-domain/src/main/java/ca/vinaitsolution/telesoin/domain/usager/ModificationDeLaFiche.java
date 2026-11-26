package ca.vinaitsolution.telesoin.domain.usager;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.List;

/**
 * Une modification de la fiche d'un usager : qui, quand, et quels champs, avant et après (critère 3.4
 * du Devis, ADR-0018 et ADR-0026).
 *
 * <p>Elle s'écrit une fois et ne se réécrit jamais : l'historique est en ajout seul, et la base le
 * refuse autrement. Une modification sans changement n'existe pas — enregistrer une fiche identique ne
 * laisse aucune trace, plutôt qu'une version vide qui ferait croire à une correction.
 */
public record ModificationDeLaFiche(IdentifiantUsager usager, IdentifiantEtablissement etablissement,
                                    String auteur, Instant survenueA, List<ChangementDeChamp> changements) {

    public ModificationDeLaFiche {
        if (usager == null || etablissement == null || survenueA == null) {
            throw new RegleMetierViolee("refus.domaine.usager.modification-nomme-son-usager-son-etablissement",
                    "Une modification nomme son usager, son établissement et son instant.");
        }
        auteur = SaisieDeFiche.exige(auteur, 128, "L'auteur d'une modification de fiche");
        changements = changements == null ? List.of() : List.copyOf(changements);
        if (changements.isEmpty()) {
            throw new RegleMetierViolee("refus.domaine.usager.modification-fiche-porte-moins-changement",
                    "Une modification de fiche porte au moins un changement.");
        }
    }
}
