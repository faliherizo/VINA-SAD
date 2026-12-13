package ca.vinaitsolution.telesoin.domain.usager;

import java.util.Objects;
import java.util.Optional;

/**
 * Un message d'invitation à transporter (US-644, ADR-0244) : une seule part — le lien <em>ou</em> le code —, sans
 * aucune donnée clinique ni nom d'établissement de santé, à la coordonnée de la fiche. Le domaine ne compose pas le
 * texte : la passerelle le rédige dans la langue demandée, sous la marque VINA.
 *
 * @param destinataire le courriel ou le téléphone de la fiche
 * @param langue       la langue du message
 * @param part         ce que le message porte
 * @param valeur       le lien d'activation complet, ou le code de remise
 * @param expediteur   l'adresse d'expédition de l'établissement, absente pour celle de la plateforme
 */
public record MessageDInvitation(String destinataire, LangueDeLInvitation langue, PartDeLInvitation part,
                                 String valeur, Optional<String> expediteur) {

    public MessageDInvitation {
        Objects.requireNonNull(langue);
        Objects.requireNonNull(part);
        Objects.requireNonNull(expediteur);
        if (destinataire == null || destinataire.isBlank() || valeur == null || valeur.isBlank()) {
            throw new IllegalArgumentException("Un message d'invitation porte un destinataire et une valeur.");
        }
    }

    /** Masqué : ni le destinataire, ni le lien, ni le code n'apparaissent dans un journal ou une trace. */
    @Override
    public String toString() {
        return "MessageDInvitation[" + part + ", " + langue + ", masqué]";
    }
}
