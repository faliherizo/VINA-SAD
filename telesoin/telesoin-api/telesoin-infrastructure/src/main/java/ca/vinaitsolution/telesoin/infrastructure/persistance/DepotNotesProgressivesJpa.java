package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.intervention.BrouillonDeNote;
import ca.vinaitsolution.telesoin.domain.intervention.DepotBrouillonsDeNotes;
import ca.vinaitsolution.telesoin.domain.intervention.DepotGabaritsDeNotes;
import ca.vinaitsolution.telesoin.domain.intervention.DepotInterventions;
import ca.vinaitsolution.telesoin.domain.intervention.GabaritDeNote;
import ca.vinaitsolution.telesoin.domain.intervention.NoteIntervention;
import ca.vinaitsolution.telesoin.domain.intervention.StatutDeBrouillon;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Adaptateur JPA des brouillons et des gabarits de notes (critères 4.5 et 4.9, Liquibase 100; ADR-0057, ADR-0229).
 * Toute lecture est bornée à l'établissement; un brouillon clos et une version de gabarit ne se modifient plus — la
 * base le garantit par déclencheur.
 */
@Repository
public class DepotNotesProgressivesJpa implements DepotBrouillonsDeNotes, DepotGabaritsDeNotes {

    private final BrouillonsDeNotesRepository brouillons;
    private final GabaritsDeNotesRepository gabarits;
    private final DepotInterventions interventions;

    public DepotNotesProgressivesJpa(BrouillonsDeNotesRepository brouillons, GabaritsDeNotesRepository gabarits,
                                     DepotInterventions interventions) {
        this.brouillons = brouillons;
        this.gabarits = gabarits;
        this.interventions = interventions;
    }

    /**
     * Seul un brouillon EN_COURS se réécrit. Deux requêtes concurrentes (une sauvegarde automatique pendant
     * l'inscription) liraient sinon le même brouillon ouvert, et la seconde heurterait le déclencheur de la base (500,
     * relevé par le balayage d'intrusion du 2026-12-10) : elle reçoit ici le refus métier du domaine.
     */
    @Override
    @Transactional
    public void enregistrer(BrouillonDeNote brouillon) {
        BrouillonDeNoteJpa ligne = BrouillonDeNoteJpa.de(brouillon);
        if (brouillons.reecrire(ligne.reecriture()) == 0) {
            refuserSiDejaClos(brouillon);
            brouillons.save(ligne);
        }
    }

    private void refuserSiDejaClos(BrouillonDeNote brouillon) {
        Optional<StatutDeBrouillon> statut = brouillons.statut(brouillon.identifiant(),
                brouillon.etablissement().code());
        if (statut.isEmpty()) {
            return;
        }
        throw statut.get() == StatutDeBrouillon.INSCRIT
                ? new RegleMetierViolee("refus.domaine.intervention.brouillon-deja-inscrit-en-note",
                "Ce brouillon est déjà inscrit en note : il ne se modifie plus.")
                : new RegleMetierViolee("refus.domaine.intervention.brouillon-supprime",
                "Ce brouillon a été supprimé : il ne se reprend plus.");
    }

    @Override
    @Transactional
    public void inscrire(BrouillonDeNote brouillon, NoteIntervention note) {
        interventions.consigner(note);
        enregistrer(brouillon);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<BrouillonDeNote> parIdentifiant(ContexteAutorisation contexte, UUID identifiant) {
        return brouillons.findByIdentifiantAndEtablissement(identifiant, contexte.etablissement().code())
                .map(BrouillonDeNoteJpa::versDomaine);
    }

    @Override
    @Transactional(readOnly = true)
    public List<BrouillonDeNote> enCoursDe(ContexteAutorisation contexte, IdentifiantUsager usager, String auteur,
                                           int limite) {
        return brouillons.findByEtablissementAndUsagerIdAndAuteurAndStatutOrderByModifieADescIdentifiantAsc(
                        contexte.etablissement().code(), usager.valeur(), auteur, StatutDeBrouillon.EN_COURS,
                        Limit.of(limite)).stream().map(BrouillonDeNoteJpa::versDomaine).toList();
    }

    @Override
    @Transactional
    public void definir(GabaritDeNote gabarit) {
        gabarits.save(GabaritDeNoteJpa.de(gabarit));
    }

    @Override
    @Transactional(readOnly = true)
    public List<GabaritDeNote> enVigueur(IdentifiantEtablissement etablissement) {
        return gabarits.enVigueur(etablissement.code()).stream().map(GabaritDeNoteJpa::versDomaine).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<GabaritDeNote> enVigueur(IdentifiantEtablissement etablissement, String code) {
        return gabarits.findFirstByEtablissementAndCodeOrderByVersionDesc(etablissement.code(), code)
                .map(GabaritDeNoteJpa::versDomaine);
    }

    @Override
    @Transactional(readOnly = true)
    public List<GabaritDeNote> versions(IdentifiantEtablissement etablissement, String code) {
        return gabarits.findByEtablissementAndCodeOrderByVersionDesc(etablissement.code(), code).stream()
                .map(GabaritDeNoteJpa::versDomaine).toList();
    }
}
