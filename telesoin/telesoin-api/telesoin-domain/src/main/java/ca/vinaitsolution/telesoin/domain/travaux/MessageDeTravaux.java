package ca.vinaitsolution.telesoin.domain.travaux;

import java.util.Objects;

/**
 * Ce qu'un avis dit à un contact d'un établissement (ADR-0187) : la fenêtre, sa nature, l'établissement et le contact.
 * Le message ne cite rien d'autre — ni usager ni donnée de santé : des travaux concernent la plateforme.
 */
public record MessageDeTravaux(Destinataire destinataire, NatureDeLAvis nature, FenetreDeTravaux fenetre) {

    public MessageDeTravaux {
        Objects.requireNonNull(destinataire, "Un message a son destinataire.");
        Objects.requireNonNull(nature, "Un message a sa nature.");
        Objects.requireNonNull(fenetre, "Un message porte sur une fenêtre.");
    }

    /** Le contact d'un établissement à qui l'avis s'adresse. */
    public record Destinataire(String nomDeLEtablissement, String nom, String courriel) {
    }
}
