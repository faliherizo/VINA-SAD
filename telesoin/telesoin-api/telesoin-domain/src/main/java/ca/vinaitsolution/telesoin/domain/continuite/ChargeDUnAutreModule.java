package ca.vinaitsolution.telesoin.domain.continuite;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import java.util.List;

/**
 * Port de la charge qu'un intervenant porte dans un autre module que la planification (critère 5.12,
 * ADR-0044) : ses tâches ouvertes, ses demandes de services. Chaque module offre son adaptateur, qui passe
 * par ses propres cas d'utilisation — droits, portée, historique et journal compris : le transfert ne lit
 * ni n'écrit les tables d'un autre module.
 *
 * <p>Ajouter une nature de charge, c'est ajouter un adaptateur, non modifier le transfert.
 */
public interface ChargeDUnAutreModule {

    NatureDeCharge nature();

    /** Faux si le module n'est pas offert à l'établissement, ou si la personne n'y peut pas réassigner. */
    boolean estOfferte(ContexteAutorisation contexte);

    /**
     * Ce que l'intervenant qui part porte dans le périmètre; un élément que l'intervenant qui reçoit ne peut
     * pas prendre porte son empêchement.
     */
    List<ElementDeCharge> elements(ContexteAutorisation contexte, PerimetreDuTransfert perimetre);

    /** Confie l'élément à l'intervenant qui reçoit, avec ce motif en clair, à l'historique de son module. */
    void transferer(ContexteAutorisation contexte, ElementDeCharge element, PerimetreDuTransfert perimetre,
                    String motif);
}
