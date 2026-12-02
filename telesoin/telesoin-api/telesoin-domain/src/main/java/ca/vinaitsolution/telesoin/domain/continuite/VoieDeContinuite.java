package ca.vinaitsolution.telesoin.domain.continuite;

/** Ce que la continuité propose pour une absence (US-584, critères 5.5 et 5.12 du Devis). */
public enum VoieDeContinuite {

    /** La charge de l'intervenant passe en bloc, pour la période de l'absence, à un autre (critère 5.12). */
    TRANSFERT_TEMPORAIRE,

    /** Chaque intervention touchée change d'intervenant, une à une (critère 5.5). */
    REAFFECTATION_A_L_OCCURRENCE
}
