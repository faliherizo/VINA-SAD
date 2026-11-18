package ca.vinaitsolution.telesoin.application.sante;

import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.ValeurDeReferentiel;
import ca.vinaitsolution.telesoin.domain.sante.LigneDeMedication;
import java.util.function.Function;

/**
 * Voies d'administration et sources de la médication, tirées des référentiels de l'établissement
 * (FONC-T03) : chargées une fois pour un profil, non une fois par ligne.
 */
record ListesDeLaMedication(Function<IdentifiantValeur, ValeurDeReferentiel> voies,
                            Function<IdentifiantValeur, ValeurDeReferentiel> sources) {

    static ListesDeLaMedication de(ConsulterLesReferentiels referentiels, IdentifiantEtablissement etablissement) {
        return new ListesDeLaMedication(
                referentiels.resolveur(etablissement, LigneDeMedication.REFERENTIEL_DE_LA_VOIE),
                referentiels.resolveur(etablissement, LigneDeMedication.REFERENTIEL_DE_LA_SOURCE));
    }

    String voie(LigneDeMedication ligne) {
        return voies.apply(ligne.voie()).libelles().francais();
    }

    String source(LigneDeMedication ligne) {
        return sources.apply(ligne.source()).libelles().francais();
    }
}
