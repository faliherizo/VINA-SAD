package ca.vinaitsolution.telesoin.application.usager;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.usager.DelaiDeSuspensionApresLeSuivi;

/** Le délai de suspension après le suivi que retient chaque établissement (US-645, DYN-05). */
@FunctionalInterface
public interface DelaisDeSuspensionApresLeSuivi {

    DelaiDeSuspensionApresLeSuivi retenu(IdentifiantEtablissement etablissement);
}
