package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;

import ca.vinaitsolution.telesoin.domain.intervention.AddendaDeNote;
import ca.vinaitsolution.telesoin.domain.intervention.DepotInterventions;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import java.util.Collection;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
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
    private final NamedParameterJdbcTemplate jdbc;
    private final DialecteSql dialecte;

    public DepotInterventionsJpa(Repositories.NoteInterventionRepository notes, NamedParameterJdbcTemplate jdbc,
            DialecteSql dialecte) {
        this.dialecte = dialecte;
        this.notes = notes;
        this.jdbc = jdbc;
    }

    /** Addenda (Devis 4.6, Liquibase 085) : une ligne nouvelle, jamais réécrite — la base le garantit. */
    @Override
    @Transactional
    public void ajouterAddenda(AddendaDeNote addenda) {
        jdbc.update("insert into note_intervention_addenda (identifiant, etablissement, usager_id, note_id, texte, "
                        + "auteur, consigne_a) values (:identifiant, :etablissement, :usager, :note, :texte, :auteur, :le)",
                new MapSqlParameterSource("identifiant", addenda.identifiant())
                        .addValue("etablissement", addenda.etablissement().code())
                        .addValue("usager", addenda.usager().valeur())
                        .addValue("note", addenda.note())
                        .addValue("texte", addenda.texte())
                        .addValue("auteur", addenda.auteur())
                        .addValue("le", InstantsEnBase.versBase(addenda.consigneA())));
    }

    @Override
    @Transactional(readOnly = true)
    public List<AddendaDeNote> addendaDe(ContexteAutorisation contexte, Collection<UUID> notesVisees) {
        if (notesVisees.isEmpty()) {
            return List.of();
        }
        return jdbc.query("select * from note_intervention_addenda where etablissement = :etablissement "
                        + "and note_id in (:notes) order by consigne_a, identifiant",
                new MapSqlParameterSource("etablissement", contexte.etablissement().code())
                        .addValue("notes", notesVisees),
                (ligne, rang) -> new AddendaDeNote(dialecte.lireUuid(ligne, "identifiant"),
                        dialecte.lireUuid(ligne, "note_id"),
                        new IdentifiantUsager(dialecte.lireUuid(ligne, "usager_id")),
                        new IdentifiantEtablissement(ligne.getString("etablissement")), ligne.getString("texte"),
                        ligne.getString("auteur"), InstantsEnBase.lire(ligne, "consigne_a")));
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
        entite.setServiceValeurId(note.service().map(IdentifiantValeur::valeur).orElse(null));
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
                entite.getRealiseeA(), entite.getConsigneeA(),
                entite.getServiceValeurId() == null ? null : new IdentifiantValeur(entite.getServiceValeurId()));
    }
}
