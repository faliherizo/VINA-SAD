package ca.vinaitsolution.telesoin.application.sante;

import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.ValeurDeReferentiel;
import ca.vinaitsolution.telesoin.domain.sante.Consultation;
import ca.vinaitsolution.telesoin.domain.sante.SignesVitaux;
import java.util.function.Function;

/**
 * Libellés des listes d'une consultation, tirés des référentiels de l'établissement (FONC-T03) :
 * chargés une fois pour une page, non une fois par ligne.
 */
record LibellesDesConsultations(Function<IdentifiantValeur, ValeurDeReferentiel> types,
                                Function<IdentifiantValeur, ValeurDeReferentiel> voies,
                                Function<IdentifiantValeur, ValeurDeReferentiel> niveaux) {

    static LibellesDesConsultations de(ConsulterLesReferentiels referentiels, IdentifiantEtablissement etablissement) {
        return new LibellesDesConsultations(referentiels.resolveur(etablissement, Consultation.REFERENTIEL_DU_TYPE),
                referentiels.resolveur(etablissement, SignesVitaux.REFERENTIEL_DE_LA_VOIE),
                referentiels.resolveur(etablissement, Consultation.REFERENTIEL_DU_NIVEAU_D_URGENCE));
    }

    String type(IdentifiantValeur type) {
        return types.apply(type).libelles().francais();
    }

    String voie(IdentifiantValeur voie) {
        return voies.apply(voie).libelles().francais();
    }

    String niveauDUrgence(IdentifiantValeur niveau) {
        return niveaux.apply(niveau).libelles().francais();
    }
}
