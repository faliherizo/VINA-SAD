package ca.vinaitsolution.telesoin.domain.donnees;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.LocalDate;

/**
 * Ce que l'organisme demande, et pour quand (Contrat 10.23.03 d) vi) : « dans le délai indiqué par
 * celui-ci »). Le délai est donc une date fixée par l'organisme, non un délai type de la plateforme.
 */
public record TermesDeLaDemande(String objet, LocalDate recueLe, LocalDate echeance) {

    static final int LONGUEUR_MAXIMALE_DE_L_OBJET = 500;

    public TermesDeLaDemande {
        if (objet == null || objet.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.donnees.indiquez-objet-demande-organisme",
                    "Indiquez l'objet de la demande de l'organisme.");
        }
        objet = objet.strip();
        if (objet.length() > LONGUEUR_MAXIMALE_DE_L_OBJET) {
            throw new RegleMetierViolee("refus.domaine.donnees.objet-demande-tient-500-caracteres-plus",
                    "L'objet de la demande tient en 500 caractères au plus.");
        }
        if (recueLe == null || echeance == null) {
            throw new RegleMetierViolee("refus.domaine.donnees.indiquez-date-reception-demande-delai-fixe-organisme",
                    "Indiquez la date de réception de la demande et le délai fixé par l'organisme.");
        }
        if (echeance.isBefore(recueLe)) {
            throw new RegleMetierViolee("refus.domaine.donnees.delai-fixe-organisme-peut-preceder-reception-demande",
                    "Le délai fixé par l'organisme ne peut pas précéder la réception de la demande.");
        }
    }
}
