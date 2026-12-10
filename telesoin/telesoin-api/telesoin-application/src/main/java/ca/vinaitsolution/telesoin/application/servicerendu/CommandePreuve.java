package ca.vinaitsolution.telesoin.application.servicerendu;

import java.time.LocalDateTime;

/**
 * La preuve qui accompagne une confirmation, telle que l'écran ou l'appareil la transmet (critère 7.6, ADR-0103) :
 * seule la partie du mécanisme employé est lue.
 *
 * @param signature la signature de l'usager recueillie sur l'appareil de l'intervenant
 * @param position  la position relevée par l'appareil, ou pourquoi il n'en a pas
 * @param appel     l'appel de confirmation, tel que la personne de l'équipe le consigne
 */
public record CommandePreuve(SignatureRecueillie signature, PositionRelevee position, AppelConsigne appel) {

    /**
     * @param signataire le nom de qui signe
     * @param qualite    {@code USAGER} ou {@code REPRESENTANT}
     * @param trace      le tracé manuscrit, chemin « M x y L x y … »; absent si le signataire a tapé son nom
     * @param enveloppe  l'enveloppe du fournisseur, quand le signataire a signé sur place dans sa session (ADR-0209);
     *                   il n'y a alors pas de tracé
     */
    public record SignatureRecueillie(String signataire, String qualite, String trace, String enveloppe) {

        /** Une signature tracée ou tapée sur l'appareil (ADR-0103). */
        public SignatureRecueillie(String signataire, String qualite, String trace) {
            this(signataire, qualite, trace, null);
        }
    }

    /**
     * Les coordonnées servent au calcul du constat et ne sont conservées nulle part.
     *
     * @param precisionMetres l'incertitude que l'appareil déclare
     * @param indisponible    {@code PERMISSION_REFUSEE} ou {@code POSITION_INDISPONIBLE}, faute de position
     */
    public record PositionRelevee(Double latitude, Double longitude, Double precisionMetres, String indisponible) {
    }

    /**
     * @param appeleLe      heure locale de l'établissement
     * @param interlocuteur qui a répondu, si l'appel a joint quelqu'un
     * @param issue         ce qu'il ressort de l'appel
     */
    public record AppelConsigne(LocalDateTime appeleLe, Boolean joint, String interlocuteur, String issue) {
    }
}
