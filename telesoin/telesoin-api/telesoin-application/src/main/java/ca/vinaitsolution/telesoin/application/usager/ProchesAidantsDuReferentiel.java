package ca.vinaitsolution.telesoin.application.usager;

import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.domain.consentement.Consentement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.ValeurDeReferentiel;
import ca.vinaitsolution.telesoin.domain.usager.AucunTypeDeProcheAidant;

/**
 * Les types de bénéficiaire au titre de proche aidant (US-642) : le code ne lit que l'attribut
 * {@link Consentement#TITRE_DU_CORRESPONDANT}, jamais le code de la valeur (ADR-0004). Sans attribut, une valeur est
 * de proche aidant, comme le veut son défaut.
 */
final class ProchesAidantsDuReferentiel {

    private ProchesAidantsDuReferentiel() {
    }

    /** Vrai si cette valeur range son bénéficiaire parmi les proches aidants. */
    static boolean estProcheAidant(ValeurDeReferentiel type) {
        return type.attribut(Consentement.TITRE_DU_CORRESPONDANT).orElse(Consentement.TITRE_PROCHE_AIDANT)
                .equals(Consentement.TITRE_PROCHE_AIDANT);
    }

    /** Le premier type actif de proche aidant, dans l'ordre du référentiel. */
    static IdentifiantValeur premierActif(ConsulterLesReferentiels referentiels,
                                          IdentifiantEtablissement etablissement) {
        return referentiels.referentiel(etablissement, Consentement.REFERENTIEL_DU_TYPE_DE_BENEFICIAIRE).valeurs()
                .stream().filter(ValeurDeReferentiel::active).filter(ProchesAidantsDuReferentiel::estProcheAidant)
                .findFirst().map(ValeurDeReferentiel::id).orElseThrow(AucunTypeDeProcheAidant::new);
    }
}
