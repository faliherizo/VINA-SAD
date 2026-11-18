package ca.vinaitsolution.telesoin.application.doubles;

import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.util.UUID;

/**
 * Identifiants des types de bénéficiaire que {@link ReferentielsDEssai} sème dans chaque
 * établissement (mêmes codes que Liquibase 068) : un consentement d'essai désigne son type par ces
 * constantes, que le cas d'utilisation lise ou non le référentiel.
 */
public final class TypesDeBeneficiaireDEssai {

    /** Code PROCHE_AIDANT, titre de correspondant « proche aidant ». */
    public static final IdentifiantValeur PROCHE_AIDANT = new IdentifiantValeur(new UUID(0x4A, 1));

    /** Code PERSONNEL_MILIEU_VIE, titre de correspondant « milieu de vie ». */
    public static final IdentifiantValeur PERSONNEL_MILIEU_VIE = new IdentifiantValeur(new UUID(0x4A, 2));

    private TypesDeBeneficiaireDEssai() {
    }
}
