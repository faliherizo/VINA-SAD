package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;

import ca.vinaitsolution.telesoin.domain.intervention.DepotInterventions;
import ca.vinaitsolution.telesoin.domain.intervention.NoteIntervention;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Adaptateur des notes d'intervention. Ajout seul : aucune méthode de mise à jour n'existe. */
@Repository
public class DepotInterventionsJpa implements DepotInterventions {

    private final Repositories.NoteInterventionRepository notes;

    public DepotInterventionsJpa(Repositories.NoteInterventionRepository notes) {
        this.notes = notes;
    }

    @Override
    @Transactional
    public void consigner(NoteIntervention note) {
        NoteInterventionJpa entite = new NoteInterventionJpa();
        entite.setIdentifiant(note.identifiant());
        entite.setUsagerId(note.usager().valeur());
        entite.setEtablissement(note.etablissement().code());
        entite.setTypeValeurId(note.type().valeur());
        entite.setResume(note.resume());
        entite.setDureeMinutes((int) note.duree().toMinutes());
        entite.setAlerteLiee(note.alerteLiee());
        entite.setNoteRectifiee(note.noteRectifiee());
        entite.setMotifRectification(note.motifRectification());
        entite.setAuteur(note.auteur());
        entite.setRealiseeA(note.realiseeA());
        entite.setConsigneeA(note.consigneeA());
        notes.save(entite);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<NoteIntervention> note(ContexteAutorisation contexte, UUID identifiant) {
        return notes.findByIdentifiantAndEtablissement(identifiant, contexte.etablissement().code())
                .map(DepotInterventionsJpa::versDomaine);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<NoteIntervention> notesDe(ContexteAutorisation contexte, IdentifiantUsager usager,
                                          Pagination pagination) {
        var resultat = notes.findByUsagerIdAndEtablissementOrderByRealiseeADesc(usager.valeur(),
                contexte.etablissement().code(),
                PageRequest.of(pagination.numeroPage(), pagination.taillePage()));
        return Page.de(resultat.getContent().stream().map(DepotInterventionsJpa::versDomaine).toList(),
                pagination, resultat.getTotalElements());
    }

    @Override
    @Transactional(readOnly = true)
    public ChargeIntervention charge(ContexteAutorisation contexte, Instant debut, Instant fin) {
        List<Object[]> resultat = notes.charge(contexte.etablissement().code(), debut, fin);
        if (resultat.isEmpty()) {
            return new ChargeIntervention(0, Duration.ZERO, 0);
        }
        Object[] ligne = resultat.getFirst();
        return new ChargeIntervention(((Number) ligne[0]).longValue(),
                Duration.ofMinutes(((Number) ligne[1]).longValue()),
                ((Number) ligne[2]).longValue());
    }

    private static NoteIntervention versDomaine(NoteInterventionJpa entite) {
        return new NoteIntervention(entite.getIdentifiant(),
                new IdentifiantUsager(entite.getUsagerId()),
                new IdentifiantEtablissement(entite.getEtablissement()),
                new IdentifiantValeur(entite.getTypeValeurId()),
                entite.getResume(), Duration.ofMinutes(entite.getDureeMinutes()),
                entite.getAlerteLiee(), entite.getNoteRectifiee(), entite.getMotifRectification(),
                entite.getAuteur(),
                entite.getRealiseeA(), entite.getConsigneeA());
    }
}
