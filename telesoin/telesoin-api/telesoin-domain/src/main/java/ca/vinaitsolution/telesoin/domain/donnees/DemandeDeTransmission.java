package ca.vinaitsolution.telesoin.domain.donnees;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Clock;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Optional;

/**
 * Demande de transmission des données faite par l'organisme (FONC-S04, Contrat 10.23.03 d) vi)).
 *
 * <p>Le contrat oblige à transmettre « dans le délai indiqué par » l'organisme, « chaque fois » qu'il
 * le requiert. Le registre rend cette obligation vérifiable : la demande, son délai, et la remise —
 * un paquet produit en réponse, avec sa date et son empreinte. Une demande n'est remise qu'une fois;
 * une nouvelle demande de l'organisme est une nouvelle ligne, jamais la réouverture d'une ancienne.
 *
 * <p>Les dates se lisent dans le fuseau de l'horloge reçue : une remise faite à 21 h à Québec le jour
 * de l'échéance est dans le délai, même s'il est déjà le lendemain en temps universel.
 */
public record DemandeDeTransmission(Consignation consignation, TermesDeLaDemande termes, Optional<Remise> remise) {

    public DemandeDeTransmission {
        if (consignation == null || termes == null) {
            throw new RegleMetierViolee("refus.domaine.donnees.demande-porte-consignation-termes",
                    "Une demande porte sa consignation et ses termes.");
        }
        remise = remise == null ? Optional.empty() : remise;
    }

    /** Inscrit une demande reçue; une demande ne peut pas avoir été reçue dans le futur. */
    public static DemandeDeTransmission consigner(Consignation consignation, TermesDeLaDemande termes,
                                                  Clock horloge) {
        if (termes.recueLe().isAfter(LocalDate.now(horloge))) {
            throw new RegleMetierViolee("refus.domaine.donnees.date-reception-demande-peut-etre-future",
                    "La date de réception de la demande ne peut pas être future.");
        }
        return new DemandeDeTransmission(consignation, termes, Optional.empty());
    }

    public DemandeDeTransmission remettre(Remise remiseFaite) {
        if (estRemise()) {
            throw new RegleMetierViolee("refus.domaine.donnees.demande-deja-recu-remise-nouvelle-demande-organisme",
                    "Cette demande a déjà reçu sa remise; une nouvelle demande de "
                    + "l'organisme se consigne à part.");
        }
        return new DemandeDeTransmission(consignation, termes, Optional.of(remiseFaite));
    }

    public boolean estRemise() {
        return remise.isPresent();
    }

    public SituationDeLaDemande situation(Clock horloge) {
        if (remise.isPresent()) {
            LocalDate remiseLe = LocalDate.ofInstant(remise.get().remiseA(), horloge.getZone());
            return remiseLe.isAfter(termes.echeance())
                    ? SituationDeLaDemande.REMISE_EN_RETARD : SituationDeLaDemande.REMISE_DANS_LE_DELAI;
        }
        return LocalDate.now(horloge).isAfter(termes.echeance())
                ? SituationDeLaDemande.ECHEANCE_DEPASSEE : SituationDeLaDemande.EN_COURS;
    }

    /** Jours jusqu'à l'échéance : zéro le jour même, négatif une fois le délai dépassé. */
    public long joursRestants(Clock horloge) {
        return ChronoUnit.DAYS.between(LocalDate.now(horloge), termes.echeance());
    }
}
