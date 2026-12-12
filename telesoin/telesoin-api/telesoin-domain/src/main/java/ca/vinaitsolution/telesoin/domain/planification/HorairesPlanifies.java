package ca.vinaitsolution.telesoin.domain.planification;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;

/**
 * Port de lecture du relevé des horaires (critère 17.6; ADR-0230) : les rendez-vous de l'établissement du contexte dont
 * le jour tombe dans la fenêtre, annulés et suspendus compris, par début croissant puis par identifiant — un ordre
 * total, pour que les pages ne se recouvrent pas. Ceux d'un autre établissement n'y sont jamais.
 */
public interface HorairesPlanifies {

    TrancheDeRendezVous tranche(ContexteAutorisation contexte, FenetreDeReleve fenetre, PageDeReleve page);
}
