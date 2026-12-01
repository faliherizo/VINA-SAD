package ca.vinaitsolution.telesoin.application.tournee;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/**
 * La preuve saisie hors ligne avec une confirmation (critère 7.6 du Devis, ADR-0118) : la signature de l'usager
 * recueillie sur l'appareil, ou la position relevée sur place — l'une ou l'autre, le mécanisme s'en déduit.
 *
 * <p>Les coordonnées ne servent qu'au constat fait par les services rendus au moment du rejeu : un conflit garde la
 * signature, mais de la position il ne garde que le fait qu'elle a été relevée, ou pourquoi elle ne l'a pas été.
 */
public record PreuveDeTerrain(Signature signature, Position position) {

    /**
     * @param qualite {@code USAGER} ou {@code REPRESENTANT}
     * @param trace   le tracé manuscrit; absent si la personne a tapé son nom
     */
    public record Signature(String signataire, String qualite, String trace) {
    }

    /** @param indisponible {@code PERMISSION_REFUSEE} ou {@code POSITION_INDISPONIBLE}, faute de position */
    public record Position(Double latitude, Double longitude, Double precisionMetres, String indisponible) {
    }

    public PreuveDeTerrain {
        if ((signature == null) == (position == null)) {
            throw new RegleMetierViolee("refus.application.tournee.preuve-terrain-signature-position-rien-autre",
                    "Une preuve de terrain est une signature ou une position, et rien d'autre.");
        }
    }

    /** Ce qui se lit de la preuve à la réconciliation, sans les coordonnées. */
    public String enClair() {
        if (signature != null) {
            return "signature de « " + signature.signataire() + " » (" + signature.qualite() + ", "
                    + (signature.trace() == null ? "nom tapé" : "tracé manuscrit") + ")";
        }
        return position.indisponible() == null ? "position relevée sur place (coordonnées non conservées)"
                : "position non relevée (" + position.indisponible() + ")";
    }
}
