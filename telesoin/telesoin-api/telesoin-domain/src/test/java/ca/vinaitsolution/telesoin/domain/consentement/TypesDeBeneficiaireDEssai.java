package ca.vinaitsolution.telesoin.domain.consentement;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.Libelles;
import ca.vinaitsolution.telesoin.domain.referentiel.ValeurDeReferentiel;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

/**
 * Types de bénéficiaire tels que la migration 068 les sème (FONC-T03) : mêmes codes, mêmes libellés,
 * même attribut. Un consentement ne porte que l'identifiant de la valeur; le titre de correspondant
 * se lit sur la valeur, avec ses attributs — jamais sur le code.
 */
public final class TypesDeBeneficiaireDEssai {

    private static final IdentifiantEtablissement CAPITALE = IdentifiantEtablissement.capitaleNationale();

    public static final ValeurDeReferentiel VALEUR_PROCHE_AIDANT = type(1, "PROCHE_AIDANT", "Proche aidant",
            Consentement.TITRE_PROCHE_AIDANT);
    public static final ValeurDeReferentiel VALEUR_PERSONNEL_MILIEU_VIE = type(2, "PERSONNEL_MILIEU_VIE",
            "Personnel d'une RI ou d'une RPA", Consentement.TITRE_MILIEU_DE_VIE);

    public static final IdentifiantValeur PROCHE_AIDANT = VALEUR_PROCHE_AIDANT.id();
    public static final IdentifiantValeur PERSONNEL_MILIEU_VIE = VALEUR_PERSONNEL_MILIEU_VIE.id();

    private TypesDeBeneficiaireDEssai() {
    }

    /** Un type créé par l'établissement, avec les attributs qu'il lui donne — ou aucun. */
    public static ValeurDeReferentiel nouveau(String code, Map<String, String> attributs) {
        return new ValeurDeReferentiel(new IdentifiantValeur(UUID.randomUUID()), CAPITALE,
                Consentement.REFERENTIEL_DU_TYPE_DE_BENEFICIAIRE, code, Libelles.francais(code), 99, true, null,
                new TreeMap<>(attributs), null);
    }

    private static ValeurDeReferentiel type(int rang, String code, String libelle, String titre) {
        return new ValeurDeReferentiel(new IdentifiantValeur(new UUID(0x4A, rang)), CAPITALE,
                Consentement.REFERENTIEL_DU_TYPE_DE_BENEFICIAIRE, code, Libelles.francais(libelle), rang, true, null,
                new TreeMap<>(Map.of(Consentement.TITRE_DU_CORRESPONDANT, titre)), null);
    }
}
