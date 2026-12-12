package ca.vinaitsolution.telesoin.application.usager;

import java.util.function.Supplier;

/**
 * Port : une activation d'invitation comme un tout (US-643, ADR-0244). Réussie, l'ouverture du compte, le consentement
 * du proche, la consommation de l'invitation et le journal s'écrivent ensemble ou pas du tout; refusée, l'essai faux
 * compté s'écrit quand même. L'implantation est une transaction de la base; les essais l'exécutent simplement.
 */
@FunctionalInterface
public interface UniteDeLActivation {

    <T> T executer(Supplier<T> travail);
}
