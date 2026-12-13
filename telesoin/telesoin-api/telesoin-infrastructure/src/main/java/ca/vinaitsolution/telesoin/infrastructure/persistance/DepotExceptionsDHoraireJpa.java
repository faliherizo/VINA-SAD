package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.horaire.DepotExceptionsDHoraire;
import ca.vinaitsolution.telesoin.domain.horaire.ExceptionDHoraire;
import ca.vinaitsolution.telesoin.domain.horaire.PlageDuJour;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.IntStream;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Adaptateur JPA des exceptions d'horaire (critère 5.1, Liquibase 080; ADR-0229). Une exception s'écrit avec ses
 * plages, puis ne reçoit que son annulation, par une mise à jour conditionnelle : une exception déjà annulée reste
 * telle quelle.
 */
@Repository
public class DepotExceptionsDHoraireJpa implements DepotExceptionsDHoraire {

    private final ExceptionsDHoraireRepository exceptions;
    private final PlagesDesExceptionsDHoraireRepository plages;

    public DepotExceptionsDHoraireJpa(ExceptionsDHoraireRepository exceptions,
                                      PlagesDesExceptionsDHoraireRepository plages) {
        this.exceptions = exceptions;
        this.plages = plages;
    }

    @Override
    @Transactional
    public void enregistrer(ExceptionDHoraire exception) {
        String etablissement = exception.etablissement().code();
        if (!exceptions.existsByIdentifiantAndEtablissement(exception.identifiant(), etablissement)) {
            exceptions.save(ExceptionDHoraireJpa.de(exception));
            plages.saveAll(IntStream.rangeClosed(1, exception.plages().size())
                    .mapToObj(rang -> PlageDExceptionDHoraireJpa.de(exception, rang)).toList());
            return;
        }
        exception.annulationEventuelle().ifPresent(annulation -> exceptions.annuler(exception.identifiant(),
                etablissement, annulation.par(), annulation.le(), annulation.motif()));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ExceptionDHoraire> exception(ContexteAutorisation contexte, UUID identifiant) {
        String etablissement = contexte.etablissement().code();
        return exceptions.findByIdentifiantAndEtablissement(identifiant, etablissement)
                .map(ligne -> ligne.versDomaine(plages.findByEtablissementAndExceptionOrderByRangAsc(etablissement,
                        identifiant).stream().map(PlageDExceptionDHoraireJpa::versDomaine).toList()));
    }

    @Override
    @Transactional(readOnly = true)
    public List<ExceptionDHoraire> entre(ContexteAutorisation contexte, Collection<String> intervenants, LocalDate du,
                                         LocalDate au) {
        if (intervenants.isEmpty()) {
            return List.of();
        }
        String etablissement = contexte.etablissement().code();
        Map<UUID, List<PlageDuJour>> parException = new HashMap<>();
        plages.desExceptions(etablissement, intervenants, du, au).forEach(plage -> parException
                .computeIfAbsent(plage.exception(), cle -> new ArrayList<>()).add(plage.versDomaine()));
        return exceptions.findByEtablissementAndIntervenantInAndDateBetweenOrderByDateAscConsigneAAsc(etablissement,
                intervenants, du, au).stream()
                .map(ligne -> ligne.versDomaine(parException.getOrDefault(ligne.identifiant(), List.of()))).toList();
    }
}
