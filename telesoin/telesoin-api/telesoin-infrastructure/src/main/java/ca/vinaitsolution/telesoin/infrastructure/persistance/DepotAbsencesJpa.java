package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.horaire.Absence;
import ca.vinaitsolution.telesoin.domain.horaire.DepotAbsences;
import ca.vinaitsolution.telesoin.domain.horaire.Intervalle;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Adaptateur JPA des absences des intervenants (critère 5.1, Liquibase 080; ADR-0229). Une absence s'écrit, puis ne
 * reçoit que son annulation, par une mise à jour conditionnelle : une absence déjà annulée reste telle quelle.
 */
@Repository
public class DepotAbsencesJpa implements DepotAbsences {

    private final AbsencesRepository absences;

    public DepotAbsencesJpa(AbsencesRepository absences) {
        this.absences = absences;
    }

    @Override
    @Transactional
    public void enregistrer(Absence absence) {
        String etablissement = absence.etablissement().code();
        if (!absences.existsByIdentifiantAndEtablissement(absence.identifiant(), etablissement)) {
            absences.save(AbsenceDIntervenantJpa.de(absence));
            return;
        }
        absence.annulationEventuelle().ifPresent(annulation -> absences.annuler(absence.identifiant(), etablissement,
                annulation.par(), annulation.le(), annulation.motif()));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Absence> absence(ContexteAutorisation contexte, UUID identifiant) {
        return absences.findByIdentifiantAndEtablissement(identifiant, contexte.etablissement().code())
                .map(AbsenceDIntervenantJpa::versDomaine);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Absence> sur(ContexteAutorisation contexte, Collection<String> intervenants, Intervalle periode) {
        if (intervenants.isEmpty()) {
            return List.of();
        }
        return absences.chevauchant(contexte.etablissement().code(), intervenants, periode.debut(), periode.fin())
                .stream().map(AbsenceDIntervenantJpa::versDomaine).toList();
    }
}
