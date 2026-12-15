package ca.vinaitsolution.telesoin.application.doubles;

/**
 * Refuse une voie que la colonne {@code tentative_sur_compte_inconnu.voie} refuserait : la consignation échouerait sans
 * bruit, puisqu'un journal en panne n'empêche pas la décision, et la tentative manquerait au registre.
 */
public final class VoieDuRegistre {

    private static final int LONGUEUR_DE_LA_COLONNE = 32;

    private VoieDuRegistre() {
    }

    public static String admise(String voie) {
        if (voie.length() > LONGUEUR_DE_LA_COLONNE) {
            throw new IllegalArgumentException("Voie trop longue pour le registre des tentatives : " + voie);
        }
        return voie;
    }
}
