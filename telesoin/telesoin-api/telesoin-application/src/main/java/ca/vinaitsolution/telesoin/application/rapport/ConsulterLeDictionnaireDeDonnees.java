package ca.vinaitsolution.telesoin.application.rapport;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.rapport.DictionnaireDeDonnees;

/**
 * Le dictionnaire de données à l'écran (critère 11.3 du Devis, ADR-0034; FONC-T07).
 *
 * <p>C'est le dictionnaire que l'export complet remet à l'organisme — tables, colonnes, types,
 * significations tirées des commentaires de la base, portée de l'export et ce qu'il laisse —, rendu
 * consultable sans avoir à produire ni à décompresser un paquet. Il ne contient aucune donnée : le lire
 * n'expose personne, il n'est donc pas journalisé.
 */
public class ConsulterLeDictionnaireDeDonnees {

    private final DictionnaireDeDonnees dictionnaire;

    public ConsulterLeDictionnaireDeDonnees(DictionnaireDeDonnees dictionnaire) {
        this.dictionnaire = dictionnaire;
    }

    public DictionnaireDeDonnees.Contenu lire(ContexteAutorisation contexte) {
        contexte.exigerPermission("rapports.dictionnaire.consulter", Role.ROLE_TS_PILOTAGE, Role.ROLE_TS_EXTRACTION,
                Role.ROLE_TS_ADMINISTRATION);
        return dictionnaire.lire();
    }
}
