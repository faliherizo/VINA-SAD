package ca.vinaitsolution.telesoin.application.usager;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.usager.SuiviDeLaFiche;

/**
 * Port de lecture du suivi d'une fiche pour le compte de l'usager (US-645) : le module usager ne lit pas les épisodes de
 * suivi eux-mêmes, seulement s'il en est un d'ouvert et quand le dernier s'est clos, dans l'établissement du contexte.
 */
@FunctionalInterface
public interface SuivisDesFiches {

    SuiviDeLaFiche suiviDe(ContexteAutorisation contexte, IdentifiantUsager usager);
}
