package ca.vinaitsolution.telesoin.domain.usager;

import ca.vinaitsolution.telesoin.domain.plateforme.ChampDeConfiguration;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.SemenceDeValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.TypeDeReferentiel;
import ca.vinaitsolution.telesoin.domain.referentiel.ValeurDeReferentiel;
import java.util.Objects;

/**
 * La qualité d'un représentant de l'usager (US-646, ADR-0263) : une valeur du référentiel {@value #REFERENTIEL}, que
 * l'établissement administre (FONC-T03) — tuteur, mandataire, titulaire de l'autorité parentale, proche aidant au
 * départ. Le code ne lit que deux attributs, jamais le code de la valeur (ADR-0004).
 *
 * @param exigeUnePiece    la qualité ne s'établit que sur pièce justificative
 * @param lieeALaMinorite  la qualité tient à la minorité de l'usager et cesse de valoir au seuil d'âge
 */
public record QualiteDeRepresentation(IdentifiantValeur valeur, boolean exigeUnePiece, boolean lieeALaMinorite) {

    /** Le référentiel des qualités de représentant. */
    public static final String REFERENTIEL = "qualite-du-representant";

    /** Attribut booléen : la qualité exige une pièce justificative. Vrai par défaut. */
    public static final String EXIGE_UNE_PIECE = "exigeUnePieceJustificative";

    /** Attribut booléen : la qualité tient à la minorité de l'usager (autorité parentale). Faux par défaut. */
    public static final String LIEE_A_LA_MINORITE = "lieeALaMinorite";

    public QualiteDeRepresentation {
        Objects.requireNonNull(valeur, "valeur");
    }

    /**
     * Le référentiel et ses semences, celles de l'étude (`compte-de-l-usager.md`, § 3.2) : tuteur, mandataire, titulaire
     * de l'autorité parentale — sur pièce —, et proche aidant désigné, sans pièce. Les pièces exigées et la fréquence
     * de revue attendent la réponse de l'organisme (Q-638c); l'établissement les règle par les attributs et par DYN-05.
     * Une seule déclaration, pour la production comme pour les essais.
     */
    public static TypeDeReferentiel declaration() {
        return TypeDeReferentiel.declarer(REFERENTIEL, "usager")
                .attribut(ChampDeConfiguration.booleen(EXIGE_UNE_PIECE, true))
                .attribut(ChampDeConfiguration.booleen(LIEE_A_LA_MINORITE, false))
                .valeurs(SemenceDeValeur.de("TUTEUR", "Tuteur ou tutrice").enAnglais("Tutor"),
                        SemenceDeValeur.de("MANDATAIRE", "Mandataire (mandat de protection homologué)")
                                .enAnglais("Mandatary (homologated protection mandate)"),
                        SemenceDeValeur.de("AUTORITE_PARENTALE", "Titulaire de l'autorité parentale")
                                .enAnglais("Holder of parental authority").avec(LIEE_A_LA_MINORITE, "true"),
                        SemenceDeValeur.de("PROCHE_AIDANT", "Proche aidant désigné")
                                .enAnglais("Designated caregiver").avec(EXIGE_UNE_PIECE, "false"));
    }

    /**
     * La qualité que porte cette valeur du référentiel. Sans attribut, une qualité exige sa pièce — l'oubli ne dispense
     * pas de la preuve — et ne tient pas à la minorité.
     */
    public static QualiteDeRepresentation de(ValeurDeReferentiel valeur) {
        return new QualiteDeRepresentation(valeur.id(),
                valeur.attribut(EXIGE_UNE_PIECE).map(Boolean::parseBoolean).orElse(true),
                valeur.attributVrai(LIEE_A_LA_MINORITE));
    }
}
