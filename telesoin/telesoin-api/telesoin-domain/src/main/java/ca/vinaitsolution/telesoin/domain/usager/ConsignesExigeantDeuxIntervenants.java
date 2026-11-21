package ca.vinaitsolution.telesoin.domain.usager;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * Port de lecture des consignes de sécurité qui exigent deux intervenants (critère 3.5 du Devis, ADR-0055),
 * offert au contrôle d'assignation de la planification. Une consigne l'exige quand sa catégorie porte l'attribut
 * {@link ReferentielsDeLaFiche#ATTRIBUT_EXIGE_DEUX_INTERVENANTS}.
 *
 * <p>Ce n'est pas une lecture pour l'affichage : le contrôle de sécurité vaut même pour qui ne peut pas lire les
 * consignes — on lui en tait le texte, pas l'existence.
 */
public interface ConsignesExigeantDeuxIntervenants {

    /**
     * Les consignes non retirées de ces usagers dont la catégorie exige deux intervenants; un usager qui n'en a
     * aucune est absent de la table.
     */
    Map<IdentifiantUsager, List<ConsigneExigeantDeuxIntervenants>> de(ContexteAutorisation contexte,
                                                                      Collection<IdentifiantUsager> usagers);
}
