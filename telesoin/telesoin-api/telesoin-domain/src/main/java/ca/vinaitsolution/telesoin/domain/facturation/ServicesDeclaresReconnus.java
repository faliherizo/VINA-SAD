package ca.vinaitsolution.telesoin.domain.facturation;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Les services rendus hors plan qu'un prestataire a déclarés et que l'équipe a reconnus (critère 8.5, ADR-0119), tels
 * que la facturation les compte : l'usager et le service de leur mandat, le jour et la durée déclarés.
 */
@FunctionalInterface
public interface ServicesDeclaresReconnus {

    List<FaitsDuPrestataire.Realise> duPrestataire(ContexteAutorisation contexte, UUID partenaire, LocalDate du,
                                                   LocalDate au);
}
