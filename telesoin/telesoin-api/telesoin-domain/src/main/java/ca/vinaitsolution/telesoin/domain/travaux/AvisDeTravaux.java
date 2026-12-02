package ca.vinaitsolution.telesoin.domain.travaux;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Devis 14.8 (ADR-0187) — la trace d'un avis adressé à un contact d'un établissement touché par des travaux : la preuve
 * que l'organisme a été avisé, et quand. Un établissement sans contact laisse lui aussi sa trace, sans courriel.
 *
 * @param courriel {@code null} si et seulement si l'établissement n'a déclaré aucun contact
 */
public record AvisDeTravaux(UUID fenetre, IdentifiantEtablissement etablissement, String courriel,
                            NatureDeLAvis nature, Envoi envoi) {

    public AvisDeTravaux {
        Objects.requireNonNull(fenetre, "Un avis porte sur une fenêtre.");
        Objects.requireNonNull(etablissement, "Un avis est adressé à un établissement.");
        Objects.requireNonNull(nature, "Un avis a sa nature.");
        Objects.requireNonNull(envoi, "Un avis a son envoi.");
        if ((courriel == null) != (envoi.issue() == IssueDeLAvis.SANS_CONTACT)) {
            throw new RegleMetierViolee("refus.domaine.travaux.avis-sans-courriel",
                    "Un avis a un courriel, sauf celui qui constate l'absence de contact.");
        }
    }

    /** L'issue de l'envoi, et son instant. */
    public record Envoi(IssueDeLAvis issue, Instant a) {

        public Envoi {
            Objects.requireNonNull(issue, "Un envoi a son issue.");
            Objects.requireNonNull(a, "Un envoi a son instant.");
        }
    }
}
