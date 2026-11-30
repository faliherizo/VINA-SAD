package ca.vinaitsolution.telesoin.domain.suivi;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.Optional;

/**
 * Données d'ouverture d'un épisode de suivi : usager, établissement, protocole et équipe.
 *
 * <p>Le protocole est facultatif (ADR-0166) : sans lui, l'épisode est une prise en charge du soutien à domicile —
 * l'équipe responsable de l'usager —, et la télésurveillance, hors du périmètre de l'appel d'offres, n'est pas requise.
 *
 * @param protocole         protocole de télésurveillance, ou {@code null} pour une prise en charge seule
 * @param equipeResponsable équipe responsable, ou {@code null} : l'usager relève alors de tout l'établissement
 */
public record OuvertureEpisode(
        IdentifiantUsager usager,
        IdentifiantEtablissement etablissement,
        ProtocoleDuSuivi protocole,
        IdentifiantEquipe equipeResponsable) {

    public OuvertureEpisode {
        if (usager == null || etablissement == null) {
            throw new RegleMetierViolee("refus.domaine.suivi.episode-suivi-porte-toujours-son-usager-son",
                    "Un épisode de suivi porte toujours son usager et son établissement.");
        }
    }

    /** Ouverture d'un télésuivi, sous le protocole et la version donnés. */
    public OuvertureEpisode(IdentifiantUsager usager, IdentifiantEtablissement etablissement, String codeProtocole,
                            int numeroVersionProtocole, IdentifiantEquipe equipeResponsable) {
        this(usager, etablissement, new ProtocoleDuSuivi(codeProtocole, numeroVersionProtocole), equipeResponsable);
    }

    /** Ouverture d'une prise en charge sans protocole de télésurveillance. */
    public static OuvertureEpisode priseEnCharge(IdentifiantUsager usager, IdentifiantEtablissement etablissement,
                                                 IdentifiantEquipe equipeResponsable) {
        return new OuvertureEpisode(usager, etablissement, (ProtocoleDuSuivi) null, equipeResponsable);
    }

    public Optional<ProtocoleDuSuivi> protocoleDuSuivi() {
        return Optional.ofNullable(protocole);
    }
}
