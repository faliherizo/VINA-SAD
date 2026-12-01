package ca.vinaitsolution.telesoin.domain.communication;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.List;

/**
 * Accès d'un participant au relais média (TURN), remis avec son jeton d'entrée dans la salle.
 *
 * <p>Le relais est ce qui permet à un poste dont le pare-feu n'ouvre que le port 443 sortant de
 * joindre un appel (Devis 23.5, 23.10, ADR-0048). Les identifiants sont <strong>éphémères et
 * propres au participant</strong> : ils sont dérivés du secret du relais, que le client ne reçoit
 * jamais, et cessent d'être acceptés par le relais à {@code expireA}.
 *
 * @param adresses adresses du relais au format WebRTC ({@code turn:} ou {@code turns:})
 * @param utilisateur nom d'utilisateur éphémère présenté au relais
 * @param motDePasse mot de passe éphémère présenté au relais
 * @param expireA instant à partir duquel le relais refuse ces identifiants
 */
public record AccesRelaisMedia(List<String> adresses, String utilisateur, String motDePasse,
                               Instant expireA) {

    public AccesRelaisMedia {
        if (adresses == null || adresses.isEmpty()) {
            throw new RegleMetierViolee("refus.domaine.communication.acces-relais-media-designe-moins-adresse",
                    "Un accès au relais média désigne au moins une adresse.");
        }
        if (!adresses.stream().allMatch(AccesRelaisMedia::estUneAdresseDeRelais)) {
            throw new RegleMetierViolee("refus.domaine.communication.adresse-relais-media-commence-turn-turns",
                    "Une adresse de relais média commence par « turn: » ou « turns: ».");
        }
        adresses = List.copyOf(adresses);
        if (utilisateur == null || utilisateur.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.communication.nom-utilisateur-relais-media-obligatoire",
                    "Le nom d'utilisateur du relais média est obligatoire.");
        }
        if (motDePasse == null || motDePasse.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.communication.mot-passe-relais-media-obligatoire",
                    "Le mot de passe du relais média est obligatoire.");
        }
        if (expireA == null) {
            throw new RegleMetierViolee("refus.domaine.communication.acces-relais-sans-expiration-serait-permanent-duree",
                    "Un accès au relais sans expiration serait permanent : la durée est obligatoire.");
        }
    }

    /** Vrai si l'une des adresses passe par TLS sur le port 443, seul port sortant toujours ouvert. */
    public boolean traverseUnPareFeuLimiteAu443() {
        return adresses.stream()
                .anyMatch(adresse -> adresse.matches("turns:[^:?]+:443(\\?transport=tcp)?"));
    }

    /** Le mot de passe ne figure jamais dans une trace : un journal n'est pas un canal de remise. */
    @Override
    public String toString() {
        return "AccesRelaisMedia[adresses=%s, utilisateur=%s, expireA=%s]"
                .formatted(adresses, utilisateur, expireA);
    }

    private static boolean estUneAdresseDeRelais(String adresse) {
        return adresse != null && (adresse.startsWith("turn:") || adresse.startsWith("turns:"));
    }
}
