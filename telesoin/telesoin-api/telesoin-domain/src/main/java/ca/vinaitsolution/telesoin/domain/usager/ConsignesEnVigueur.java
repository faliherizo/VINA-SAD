package ca.vinaitsolution.telesoin.domain.usager;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * Port de lecture des consignes de sécurité en vigueur (critère 3.5 du Devis, ADR-0026 et ADR-0051), offert aux
 * modules qui montrent des visites : l'agenda de la planification, le suivi des interventions. Une seule lecture
 * pour tous les usagers d'une vue, au jour du calendrier de l'établissement.
 */
public interface ConsignesEnVigueur {

    /**
     * Les consignes en vigueur aujourd'hui pour ces usagers, que la personne a le droit de lire; un usager sans
     * consigne est absent de la table, et la table est vide si la personne ne peut pas lire les consignes.
     */
    Map<IdentifiantUsager, List<ConsigneSignalee>> de(ContexteAutorisation contexte,
                                                      Collection<IdentifiantUsager> usagers);
}
