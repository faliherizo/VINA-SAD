package ca.vinaitsolution.telesoin.domain.facturationusagers;

import java.time.LocalDate;

/**
 * Ce que l'intervenante déclare d'un épisode (US-630, ADR-0250) : sa fin prévue, dont le type se déduit, ou un type
 * imposé, et le motif qui justifie un type imposé ou un changement.
 *
 * @param finPrevue fin prévue du suivi, ou {@code null} sans durée déclarée
 * @param type      type imposé, ou {@code null} pour retenir celui que la durée désigne
 * @param motif     motif d'un type imposé ou d'un changement, ou {@code null}
 */
public record DemandeDeTypeDeSuivi(LocalDate finPrevue, TypeDeSuivi type, String motif) {
}
