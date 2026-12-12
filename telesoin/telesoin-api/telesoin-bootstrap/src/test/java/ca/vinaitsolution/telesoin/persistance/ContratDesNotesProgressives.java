package ca.vinaitsolution.telesoin.persistance;

import static ca.vinaitsolution.telesoin.persistance.DocumentationCliniqueDuContratJpa.a;
import static ca.vinaitsolution.telesoin.persistance.DocumentationCliniqueDuContratJpa.dans;
import static ca.vinaitsolution.telesoin.persistance.DocumentationCliniqueDuContratJpa.par;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.intervention.BrouillonATerminer;
import ca.vinaitsolution.telesoin.application.intervention.LectureDesBrouillonsATerminer;
import ca.vinaitsolution.telesoin.domain.intervention.AddendaDeNote;
import ca.vinaitsolution.telesoin.domain.intervention.BrouillonDeNote;
import ca.vinaitsolution.telesoin.domain.intervention.DepotBrouillonsDeNotes;
import ca.vinaitsolution.telesoin.domain.intervention.DepotGabaritsDeNotes;
import ca.vinaitsolution.telesoin.domain.intervention.DepotInterventions;
import ca.vinaitsolution.telesoin.domain.intervention.DepotRetraitsDeGabarits;
import ca.vinaitsolution.telesoin.domain.intervention.GabaritDeNote;
import ca.vinaitsolution.telesoin.domain.intervention.GabaritUtilise;
import ca.vinaitsolution.telesoin.domain.intervention.NoteIntervention;
import ca.vinaitsolution.telesoin.domain.intervention.StatutDeBrouillon;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.PorteeDeLecture;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.questionnaire.Applicabilite;
import ca.vinaitsolution.telesoin.domain.questionnaire.RetraitDeVersion;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.Duration;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

/**
 * Contrat des ports des notes progressives (critères 4.5, 4.6, 4.9 et 4.10; ADR-0057, ADR-0219, ADR-0229), joué sur
 * chaque SGBD : un brouillon se relit tel qu'enregistré et se réécrit tant qu'il est en cours, puis plus; les gabarits
 * se versionnent, le plus haut fait foi; un retrait par version; les addenda s'ajoutent dans l'ordre; « mes
 * brouillons » se borne à l'auteur, au registre et à la portée; rien ne franchit l'établissement.
 */
public interface ContratDesNotesProgressives extends DocumentationCliniqueDuContratJpa {

    String AUTEUR = "inf.roy";

    DepotBrouillonsDeNotes depotDesBrouillonsDeNotes();

    DepotGabaritsDeNotes depotDesGabaritsDeNotes();

    DepotRetraitsDeGabarits depotDesRetraitsDeGabarits();

    DepotInterventions depotDesInterventions();

    LectureDesBrouillonsATerminer lectureDesBrouillonsATerminer();

    private DepotBrouillonsDeNotes brouillons() {
        return sousLaPortee(DepotBrouillonsDeNotes.class, depotDesBrouillonsDeNotes());
    }

    private DepotGabaritsDeNotes gabarits() {
        return sousLaPortee(DepotGabaritsDeNotes.class, depotDesGabaritsDeNotes());
    }

    private DepotRetraitsDeGabarits retraits() {
        return sousLaPortee(DepotRetraitsDeGabarits.class, depotDesRetraitsDeGabarits());
    }

    private DepotInterventions interventions() {
        return sousLaPortee(DepotInterventions.class, depotDesInterventions());
    }

    private LectureDesBrouillonsATerminer mesBrouillons() {
        return sousLaPortee(LectureDesBrouillonsATerminer.class, lectureDesBrouillonsATerminer());
    }

    private BrouillonDeNote ouvert(IdentifiantEtablissement ici, IdentifiantUsager usager, String auteur,
                                   GabaritUtilise gabarit, int minutes) {
        BrouillonDeNote brouillon = BrouillonDeNote.ouvrir(new BrouillonDeNote.Ouverture(UUID.randomUUID(), ici,
                usager, auteur, gabarit, a(minutes)), new BrouillonDeNote.Contenu(null, "Plaie propre", null, null));
        brouillons().enregistrer(brouillon);
        return brouillon;
    }

    private GabaritDeNote gabarit(IdentifiantEtablissement ici, String code, int version, String libelle) {
        GabaritDeNote gabarit = new GabaritDeNote(UUID.randomUUID(), ici, code, version, libelle,
                valeurDeReferentiel(ici, "type-d-intervention", null), "Constat :", new Applicabilite(
                Set.of("INF"), Set.of(), Set.of("SAD"), Set.of(), Set.of(), Set.of()), true, "pilote", a(version));
        gabarits().definir(gabarit);
        return gabarit;
    }

    private NoteIntervention note(IdentifiantEtablissement ici, IdentifiantUsager usager, String auteur) {
        NoteIntervention note = new NoteIntervention(UUID.randomUUID(), usager, ici,
                valeurDeReferentiel(ici, "type-d-intervention", null), "Pansement refait", Duration.ofMinutes(30),
                null, null, null, auteur, a(5), a(6));
        interventions().consigner(note);
        return note;
    }

    @Test
    @DisplayName("un brouillon se relit tel qu'enregistré, et se réécrit tant qu'il est en cours")
    default void brouillonEnCours() {
        IdentifiantEtablissement ici = etablissementNeuf();
        IdentifiantUsager usager = new IdentifiantUsager(UUID.randomUUID());
        BrouillonDeNote ancien = ouvert(ici, usager, AUTEUR, null, 0);
        BrouillonDeNote brouillon = ouvert(ici, usager, AUTEUR, new GabaritUtilise("SOINS", 2), 10);
        ouvert(ici, usager, "inf.allard", null, 20);
        IdentifiantValeur type = valeurDeReferentiel(ici, "type-d-intervention", null);
        IdentifiantValeur service = valeurDeReferentiel(ici, "service-offert", null);
        brouillon.enregistrer(AUTEUR, new BrouillonDeNote.Contenu(type, "Plaie refermée", 45, a(8), service), a(30));
        brouillons().enregistrer(brouillon);

        assertThat(brouillons().parIdentifiant(dans(ici), brouillon.identifiant())).get()
                .usingRecursiveComparison().isEqualTo(brouillon);
        assertThat(brouillons().enCoursDe(dans(ici), usager, AUTEUR, 5)).extracting(BrouillonDeNote::identifiant)
                .containsExactly(brouillon.identifiant(), ancien.identifiant());
        assertThat(brouillons().enCoursDe(dans(ici), usager, AUTEUR, 1)).extracting(BrouillonDeNote::identifiant)
                .containsExactly(brouillon.identifiant());
        assertThat(brouillons().parIdentifiant(dans(ici), UUID.randomUUID())).isEmpty();
    }

    @Test
    @DisplayName("un brouillon inscrit en note ou supprimé ne se reprend plus : le refus est métier")
    default void brouillonClos() {
        IdentifiantEtablissement ici = etablissementNeuf();
        IdentifiantUsager usager = new IdentifiantUsager(UUID.randomUUID());
        BrouillonDeNote aInscrire = ouvert(ici, usager, AUTEUR, null, 0);
        BrouillonDeNote resteOuvert = ouvert(ici, usager, AUTEUR, null, 0);
        NoteIntervention note = new NoteIntervention(UUID.randomUUID(), usager, ici,
                valeurDeReferentiel(ici, "type-d-intervention", null), "Pansement refait", Duration.ofMinutes(30),
                null, null, null, AUTEUR, a(5), a(6));
        aInscrire.marquerInscrit(AUTEUR, note, a(6));
        brouillons().inscrire(aInscrire, note);
        BrouillonDeNote aSupprimer = ouvert(ici, usager, AUTEUR, null, 1);
        BrouillonDeNote copieOuverte = brouillons().parIdentifiant(dans(ici), aSupprimer.identifiant()).orElseThrow();
        aSupprimer.supprimer(AUTEUR, a(7));
        brouillons().enregistrer(aSupprimer);

        BrouillonDeNote inscrit = brouillons().parIdentifiant(dans(ici), aInscrire.identifiant()).orElseThrow();
        assertThat(inscrit.statut()).isEqualTo(StatutDeBrouillon.INSCRIT);
        assertThat(inscrit.note()).contains(note.identifiant());
        assertThat(interventions().note(dans(ici), note.identifiant())).contains(note);
        assertThatThrownBy(() -> brouillons().enregistrer(BrouillonDeNote.reconstituer(new BrouillonDeNote.Etat(
                aInscrire.identifiant(), ici, usager, AUTEUR, null, a(0), a(9), null, StatutDeBrouillon.EN_COURS,
                null, null)))).isInstanceOf(RegleMetierViolee.class).hasMessageContaining("déjà inscrit");
        assertThatThrownBy(() -> brouillons().enregistrer(copieOuverte)).isInstanceOf(RegleMetierViolee.class)
                .hasMessageContaining("supprimé");
        assertThat(brouillons().enCoursDe(dans(ici), usager, AUTEUR, 5)).extracting(BrouillonDeNote::identifiant)
                .containsExactly(resteOuvert.identifiant());
    }

    @Test
    @DisplayName("la version la plus haute de chaque gabarit fait foi; les versions se relisent à l'identique")
    default void gabaritsDeNotes() {
        IdentifiantEtablissement ici = etablissementNeuf();
        GabaritDeNote soinsV1 = gabarit(ici, "SOINS", 1, "Soins de plaie");
        GabaritDeNote soinsV2 = gabarit(ici, "SOINS", 2, "Soins de plaie révisés");
        GabaritDeNote accueil = gabarit(ici, "ACCUEIL", 1, "Accueil");
        GabaritDeNote libre = new GabaritDeNote(UUID.randomUUID(), ici, "LIBRE", 1, "Note libre", null, "Texte libre",
                Applicabilite.UNIVERSELLE, false, "pilote", a(3));
        gabarits().definir(libre);

        assertThat(gabarits().enVigueur(ici)).containsExactly(accueil, libre, soinsV2);
        assertThat(gabarits().enVigueur(ici, "SOINS")).contains(soinsV2);
        assertThat(gabarits().enVigueur(ici, "INCONNU")).isEmpty();
        assertThat(gabarits().versions(ici, "SOINS")).containsExactly(soinsV2, soinsV1);
        assertThatThrownBy(() -> gabarits().definir(new GabaritDeNote(UUID.randomUUID(), ici, "SOINS", 2, "Doublon",
                null, "Doublon", Applicabilite.UNIVERSELLE, true, "pilote", a(4))))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThat(gabarits().versions(ici, "SOINS")).hasSize(2);
    }

    @Test
    @DisplayName("un seul retrait par version de gabarit; les retraits se rangent par code puis par version")
    default void retraitsDeGabarits() {
        IdentifiantEtablissement ici = etablissementNeuf();
        RetraitDeVersion soins2 = new RetraitDeVersion("SOINS", 2, ici, a(10), a(9), "pilote", "Remplacé");
        RetraitDeVersion soins1 = new RetraitDeVersion("SOINS", 1, ici, a(5), a(4), "pilote", "Périmé");
        RetraitDeVersion accueil = new RetraitDeVersion("ACCUEIL", 3, ici, a(5), a(4), "pilote", "Doublon");
        retraits().consigner(soins2);
        retraits().consigner(soins1);
        retraits().consigner(accueil);

        assertThat(retraits().retraits(ici)).containsExactly(accueil, soins1, soins2);
        assertThat(retraits().retraits(ici, "SOINS")).containsExactly(soins1, soins2);
        assertThat(retraits().retraits(ici, "AUTRE")).isEmpty();
        assertThatThrownBy(() -> retraits().consigner(new RetraitDeVersion("SOINS", 1, ici, a(20), a(20), "pilote",
                "Encore"))).isInstanceOf(DataIntegrityViolationException.class);
        assertThat(retraits().retraits(ici, "SOINS")).hasSize(2);
    }

    @Test
    @DisplayName("les addenda d'une note se relisent dans l'ordre où ils ont été consignés")
    default void addenda() {
        IdentifiantEtablissement ici = etablissementNeuf();
        IdentifiantUsager usager = new IdentifiantUsager(UUID.randomUUID());
        NoteIntervention note = note(ici, usager, AUTEUR);
        NoteIntervention autre = note(ici, usager, AUTEUR);
        AddendaDeNote second = new AddendaDeNote(UUID.randomUUID(), note.identifiant(), usager, ici, "Rappel",
                AUTEUR, a(30));
        AddendaDeNote premier = new AddendaDeNote(UUID.randomUUID(), note.identifiant(), usager, ici, "Précision",
                AUTEUR, a(20));
        AddendaDeNote ailleurs = new AddendaDeNote(UUID.randomUUID(), autre.identifiant(), usager, ici, "Autre",
                AUTEUR, a(10));
        interventions().ajouterAddenda(second);
        interventions().ajouterAddenda(premier);
        interventions().ajouterAddenda(ailleurs);

        assertThat(interventions().addendaDe(dans(ici), List.of(note.identifiant()))).containsExactly(premier, second);
        assertThat(interventions().addendaDe(dans(ici), List.of(note.identifiant(), autre.identifiant())))
                .containsExactly(ailleurs, premier, second);
        assertThat(interventions().addendaDe(dans(ici), List.of())).isEmpty();
    }

    @Test
    @DisplayName("mes brouillons : ceux de l'auteur, d'un usager au registre, dans sa portée, nommés par leur gabarit")
    default void mesBrouillonsDeNotes() {
        IdentifiantEtablissement ici = etablissementNeuf();
        UUID nord = UUID.randomUUID();
        IdentifiantUsager suivi = usagerAuRegistre(ici, "Paul", "Gagnon");
        IdentifiantUsager horsEquipe = usagerAuRegistre(ici, "Rose", "Tremblay");
        episode(ici, suivi, nord, "ACTIF");
        episode(ici, horsEquipe, nord, "TERMINE_COMME_PREVU");
        gabarit(ici, "SOINS", 1, "Soins de plaie");
        gabarit(ici, "SOINS", 2, "Soins de plaie révisés");
        BrouillonDeNote avecGabarit = ouvert(ici, suivi, AUTEUR, new GabaritUtilise("SOINS", 1), 10);
        BrouillonDeNote libre = ouvert(ici, horsEquipe, AUTEUR, null, 5);
        ouvert(ici, new IdentifiantUsager(UUID.randomUUID()), AUTEUR, null, 20);
        ouvert(ici, suivi, "inf.allard", null, 30);

        assertThat(mesBrouillons().notesEnCours(par(AUTEUR, ici), PorteeDeLecture.toutLEtablissement(), 10))
                .containsExactly(new BrouillonATerminer(avecGabarit.identifiant(), BrouillonATerminer.Nature.NOTE,
                        suivi, "Paul Gagnon", "Soins de plaie révisés", a(10)), new BrouillonATerminer(
                        libre.identifiant(), BrouillonATerminer.Nature.NOTE, horsEquipe, "Rose Tremblay", null, a(5)));
        assertThat(mesBrouillons().notesEnCours(par(AUTEUR, ici), PorteeDeLecture.toutLEtablissement(), 1))
                .hasSize(1);
        assertThat(mesBrouillons().notesEnCours(par(AUTEUR, ici),
                PorteeDeLecture.equipes(Set.of(new IdentifiantEquipe(nord))), 10))
                .extracting(BrouillonATerminer::identifiant).containsExactly(avecGabarit.identifiant());
        assertThat(mesBrouillons().notesEnCours(par(AUTEUR, ici), PorteeDeLecture.equipes(Set.of()), 10)).isEmpty();
    }

    @Test
    @DisplayName("un autre établissement ne voit ni brouillon, ni gabarit, ni retrait, ni addenda")
    default void rienNeFranchitLEtablissement() {
        IdentifiantEtablissement ici = etablissementNeuf();
        IdentifiantEtablissement ailleurs = etablissementNeuf();
        IdentifiantUsager usager = usagerAuRegistre(ici, "Paul", "Gagnon");
        BrouillonDeNote brouillon = ouvert(ici, usager, AUTEUR, null, 0);
        gabarit(ici, "SOINS", 1, "Soins de plaie");
        retraits().consigner(new RetraitDeVersion("SOINS", 1, ici, a(5), a(4), "pilote", "Périmé"));
        NoteIntervention note = note(ici, usager, AUTEUR);
        interventions().ajouterAddenda(new AddendaDeNote(UUID.randomUUID(), note.identifiant(), usager, ici, "Rappel",
                AUTEUR, a(30)));

        assertThat(brouillons().parIdentifiant(dans(ailleurs), brouillon.identifiant())).isEmpty();
        assertThat(brouillons().enCoursDe(dans(ailleurs), usager, AUTEUR, 5)).isEmpty();
        assertThat(gabarits().enVigueur(ailleurs)).isEmpty();
        assertThat(gabarits().versions(ailleurs, "SOINS")).isEmpty();
        assertThat(retraits().retraits(ailleurs)).isEmpty();
        assertThat(interventions().addendaDe(dans(ailleurs), List.of(note.identifiant()))).isEmpty();
        assertThat(mesBrouillons().notesEnCours(par(AUTEUR, ailleurs), PorteeDeLecture.toutLEtablissement(), 10))
                .isEmpty();
    }
}
