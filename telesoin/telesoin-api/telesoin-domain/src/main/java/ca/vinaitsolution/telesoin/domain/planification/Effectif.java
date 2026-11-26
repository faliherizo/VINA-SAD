package ca.vinaitsolution.telesoin.domain.planification;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.List;

/**
 * Combien d'intervenants l'occurrence aura une fois l'assignation faite, et les consignes de sécurité de son
 * usager qui exigent qu'ils soient au moins deux ce jour-là (critère 3.5 du Devis, ADR-0055). Une consigne
 * l'exige quand sa catégorie porte l'attribut de référentiel {@code exigeDeuxIntervenants} : le code ne lit
 * jamais la valeur « intervention à deux » elle-même.
 *
 * @param participants          les intervenants de l'occurrence après l'assignation, celui qu'on place compris
 * @param consignesExigeantDeux ces consignes, dites en clair (catégorie, et texte si on peut le lire)
 */
public record Effectif(int participants, List<String> consignesExigeantDeux) {

    /** Le nombre d'intervenants qu'une consigne « à deux » exige. */
    public static final int EXIGE = 2;

    public Effectif {
        if (participants < 1) {
            throw new RegleMetierViolee("refus.domaine.planification.assignation-place-moins-intervenant-nomme",
                    "Une assignation place au moins l'intervenant qu'elle nomme.");
        }
        consignesExigeantDeux = consignesExigeantDeux == null ? List.of() : List.copyOf(consignesExigeantDeux);
    }

    /** Un intervenant seul, chez un usager sans consigne qui en exige deux. */
    public static Effectif seul() {
        return new Effectif(1, List.of());
    }

    /** Vrai si une consigne en vigueur exige deux intervenants et que l'occurrence n'en aurait pas autant. */
    public boolean estInsuffisant() {
        return !consignesExigeantDeux.isEmpty() && participants < EXIGE;
    }
}
