package ca.vinaitsolution.telesoin.domain.alerte;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.Libelles;
import ca.vinaitsolution.telesoin.domain.referentiel.ValeurDeReferentiel;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

/**
 * Motifs de fermeture d'une alerte, tels que la migration 066 les sème (FONC-T03) : mêmes codes,
 * mêmes libellés, même attribut. L'alerte reçoit le motif lu, avec ses attributs — jamais un code.
 */
public final class MotifsDEssai {

    private static final IdentifiantEtablissement CAPITALE = IdentifiantEtablissement.capitaleNationale();

    public static final ValeurDeReferentiel INTERVENTION_A_DOMICILE = motif(1, "INTERVENTION_A_DOMICILE",
            "Intervention à domicile réalisée", false);
    public static final ValeurDeReferentiel SUIVI_TELEPHONIQUE = motif(2, "SUIVI_TELEPHONIQUE",
            "Suivi téléphonique réalisé", false);
    public static final ValeurDeReferentiel AUCUNE_ACTION_REQUISE = motif(6, "AUCUNE_ACTION_REQUISE",
            "Aucune action requise", false);
    public static final ValeurDeReferentiel FAUX_POSITIF = motif(7, "FAUX_POSITIF", "Faux positif documenté", true);

    private MotifsDEssai() {
    }

    /** Un motif créé par l'établissement, avec les attributs qu'il lui donne — ou aucun. */
    public static ValeurDeReferentiel nouveau(String code, Map<String, String> attributs) {
        return new ValeurDeReferentiel(new IdentifiantValeur(UUID.randomUUID()), CAPITALE,
                Alerte.REFERENTIEL_DU_MOTIF_DE_FERMETURE, code, Libelles.francais(code), 99, true, null,
                new TreeMap<>(attributs), null);
    }

    private static ValeurDeReferentiel motif(int rang, String code, String libelle, boolean fauxPositif) {
        return new ValeurDeReferentiel(new IdentifiantValeur(new UUID(0x3B, rang)), CAPITALE,
                Alerte.REFERENTIEL_DU_MOTIF_DE_FERMETURE, code, Libelles.francais(libelle), rang, true, null,
                new TreeMap<>(Map.of(Alerte.EST_UN_FAUX_POSITIF, Boolean.toString(fauxPositif))), null);
    }
}
