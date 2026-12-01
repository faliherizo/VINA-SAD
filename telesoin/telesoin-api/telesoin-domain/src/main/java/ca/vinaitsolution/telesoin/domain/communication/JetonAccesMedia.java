package ca.vinaitsolution.telesoin.domain.communication;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.List;

/**
 * Jeton d'accès au serveur média, à durée de vie courte et à portée d'une seule salle.
 *
 * @param jeton jeton signé, à transmettre au client
 * @param nomDeSalle salle à laquelle il donne accès
 * @param expireA expiration ; le jeton est demandé au moment de rejoindre, jamais mis en cache
 * @param adresseServeur adresse du serveur média à joindre
 * @param peutPublier autorisation de publier son propre flux
 * @param relais accès au relais média de ce participant; vide quand aucun relais n'est déployé
 */
public record JetonAccesMedia(String jeton, String nomDeSalle, Instant expireA,
                              String adresseServeur, boolean peutPublier,
                              List<AccesRelaisMedia> relais) {

    /** Jeton sans relais : le poste joint le serveur média par ses seuls ports directs. */
    public JetonAccesMedia(String jeton, String nomDeSalle, Instant expireA,
                           String adresseServeur, boolean peutPublier) {
        this(jeton, nomDeSalle, expireA, adresseServeur, peutPublier, List.of());
    }

    public JetonAccesMedia {
        if (jeton == null || jeton.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.communication.jeton-acces-media-obligatoire",
                    "Le jeton d'accès média est obligatoire.");
        }
        if (nomDeSalle == null || nomDeSalle.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.communication.salle-jeton-obligatoire",
                    "La salle du jeton est obligatoire.");
        }
        if (expireA == null) {
            throw new RegleMetierViolee("refus.domaine.communication.jeton-sans-expiration-jeton-permanent-duree-obligatoire",
                    "Un jeton sans expiration est un jeton permanent : la durée est obligatoire.");
        }
        if (adresseServeur == null || adresseServeur.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.communication.adresse-serveur-media-obligatoire",
                    "L'adresse du serveur média est obligatoire.");
        }
        if (relais == null) {
            throw new RegleMetierViolee("refus.domaine.communication.liste-relais-obligatoire-meme-vide",
                    "La liste des relais est obligatoire, même vide.");
        }
        relais = List.copyOf(relais);
    }

    /**
     * Le même jeton, remis avec les accès au relais de son participant.
     *
     * <p>Le jeton et ses accès au relais partent ensemble, dans la seule réponse qui suit la
     * vérification du droit de participer : nul n'obtient d'accès au relais sans avoir obtenu le
     * droit d'entrer dans la salle.
     */
    public JetonAccesMedia avecRelais(List<AccesRelaisMedia> accesAuRelais) {
        return new JetonAccesMedia(jeton, nomDeSalle, expireA, adresseServeur, peutPublier,
                accesAuRelais);
    }

    public boolean estValideA(Instant instant) {
        return instant.isBefore(expireA);
    }
}
