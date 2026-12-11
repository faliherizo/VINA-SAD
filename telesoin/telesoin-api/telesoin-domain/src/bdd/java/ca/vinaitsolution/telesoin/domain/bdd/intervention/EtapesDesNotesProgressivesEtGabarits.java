package ca.vinaitsolution.telesoin.domain.bdd.intervention;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import ca.vinaitsolution.telesoin.domain.intervention.BrouillonDeNote;
import ca.vinaitsolution.telesoin.domain.intervention.GabaritDeNote;
import ca.vinaitsolution.telesoin.domain.intervention.GabaritUtilise;
import ca.vinaitsolution.telesoin.domain.intervention.NoteIntervention;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.questionnaire.Applicabilite;
import ca.vinaitsolution.telesoin.domain.questionnaire.SituationDeSaisie;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Étapes de « Brouillon de note d'intervention et gabarits ciblés » (lot D4, CE-01 à CE-09). Les instants
 * sont fixes : le domaine ne lit aucune horloge.
 */
public class EtapesDesNotesProgressivesEtGabarits {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final IdentifiantUsager USAGER = IdentifiantUsager.de("11111111-1111-4111-8111-111111111111");
    private static final IdentifiantValeur TYPE = new IdentifiantValeur(
            UUID.fromString("22222222-2222-4222-8222-222222222222"));
    private static final Instant JOUR = Instant.parse("2026-11-21T00:00:00Z");

    private BrouillonDeNote brouillon;
    private NoteIntervention note;
    private GabaritDeNote gabarit;
    private GabaritDeNote version2;
    private Throwable refus;

    private static Instant a(String heure) {
        String[] parties = heure.split(":");
        return JOUR.plus(Duration.ofHours(Integer.parseInt(parties[0])))
                .plus(Duration.ofMinutes(Integer.parseInt(parties[1])));
    }

    @Etantdonné("un brouillon de note ouvert à {word} par {string}")
    public void brouillonOuvert(String heure, String auteur) {
        brouillon = BrouillonDeNote.ouvrir(new BrouillonDeNote.Ouverture(UUID.randomUUID(), ICI, USAGER, auteur, null,
                a(heure)), BrouillonDeNote.Contenu.VIDE);
    }

    @Quand("{string} enregistre le texte {string}")
    public void enregistrer(String qui, String texte) {
        refus = catchThrowable(() -> brouillon.enregistrer(qui, new BrouillonDeNote.Contenu(null, texte, null, null),
                a("14:05")));
    }

    @Quand("{string} complète le brouillon : texte {string}, {int} minutes")
    public void completer(String qui, String texte, int minutes) {
        brouillon.enregistrer(qui, new BrouillonDeNote.Contenu(TYPE, texte, minutes, null), a("14:10"));
    }

    @Quand("{string} supprime le brouillon")
    public void supprimer(String qui) {
        refus = catchThrowable(() -> brouillon.supprimer(qui, a("15:00")));
    }

    @Quand("{string} demande l'inscription du brouillon")
    public void demanderLInscription(String qui) {
        refus = catchThrowable(() -> brouillon.aInscrire(qui));
    }

    @Quand("{string} inscrit le brouillon à {word}")
    public void inscrire(String qui, String heure) {
        BrouillonDeNote.Contenu contenu = brouillon.aInscrire(qui);
        note = new NoteIntervention(UUID.randomUUID(), USAGER, ICI, contenu.type(), contenu.texte(),
                Duration.ofMinutes(contenu.dureeMinutes()), null, null, null, qui, brouillon.realisation(), a(heure));
        brouillon.marquerInscrit(qui, note, a(heure));
    }

    @Alors("le brouillon est {string} avec le texte {string}")
    public void etat(String statut, String texte) {
        assertThat(brouillon.statut().name()).isEqualTo(statut);
        assertThat(brouillon.contenu().texte()).isEqualTo(texte);
    }

    @Alors("l'accès au brouillon est refusé")
    public void accesRefuse() {
        assertThat(refus).isInstanceOf(AccesRefuse.class);
    }

    @Alors("le geste sur le brouillon est refusé : {string}")
    public void refuse(String extrait) {
        assertThat(refus).isInstanceOf(RegleMetierViolee.class).hasMessageContaining(extrait);
    }

    @Alors("la note inscrite porte le texte {string}, réalisée à {word}, consignée à {word}")
    public void noteInscrite(String texte, String realisee, String consignee) {
        assertThat(note.resume()).isEqualTo(texte);
        assertThat(note.realiseeA()).isEqualTo(a(realisee));
        assertThat(note.consigneeA()).isEqualTo(a(consignee));
        assertThat(brouillon.note()).contains(note.identifiant());
    }

    @Etantdonné("un gabarit {string} ciblé sur la profession {string} et le contexte {string}")
    public void gabaritCible(String code, String profession, String contexte) {
        gabarit = GabaritDeNote.definir(UUID.randomUUID(), ICI, code, new GabaritDeNote.Definition("Visite à domicile",
                TYPE, "Constat :\nSuite :", new Applicabilite(Set.of(profession), Set.of(), Set.of(), Set.of(),
                Set.of(), Set.of(contexte)), true), Optional.empty(), "pilote", a("08:00"));
    }

    @Quand("le gabarit est redéfini inactif")
    public void retirer() {
        version2 = GabaritDeNote.definir(UUID.randomUUID(), ICI, gabarit.code(), new GabaritDeNote.Definition(
                gabarit.libelle(), gabarit.type(), gabarit.texte(), gabarit.applicabilite(), false),
                Optional.of(gabarit), "pilote", a("09:00"));
    }

    @Quand("un brouillon est ouvert depuis le gabarit")
    public void ouvrirDepuisLeGabarit() {
        brouillon = BrouillonDeNote.ouvrir(new BrouillonDeNote.Ouverture(UUID.randomUUID(), ICI, USAGER, "inf.a",
                gabarit.utilise(), a("14:00")), gabarit.amorce());
    }

    @Alors("le gabarit est proposé à la profession {string} dans le contexte {string}")
    public void propose(String profession, String contexte) {
        assertThat(gabarit.estProposeA(situation(profession, contexte))).isTrue();
    }

    @Alors("le gabarit n'est pas proposé à la profession {string} dans le contexte {string}, motif {string}")
    public void nonPropose(String profession, String contexte, String motif) {
        assertThat(gabarit.motifsDeNonProposition(situation(profession, contexte)))
                .anySatisfy(texte -> assertThat(texte).contains(motif));
    }

    @Alors("le gabarit n'est pas proposé dans une situation inconnue")
    public void inconnue() {
        assertThat(gabarit.estProposeA(SituationDeSaisie.inconnue())).isFalse();
    }

    @Alors("la version 2 n'est pas proposée à la profession {string} dans le contexte {string}, motif {string}")
    public void version2NonProposee(String profession, String contexte, String motif) {
        assertThat(version2.version()).isEqualTo(2);
        assertThat(version2.motifsDeNonProposition(situation(profession, contexte))).containsExactly(motif);
    }

    @Alors("la version 1 reste active")
    public void version1() {
        assertThat(gabarit.version()).isOne();
        assertThat(gabarit.actif()).isTrue();
    }

    @Alors("le brouillon part du type et du texte du gabarit, sans durée")
    public void amorce() {
        assertThat(brouillon.contenu().type()).isEqualTo(gabarit.type());
        assertThat(brouillon.contenu().texte()).isEqualTo(gabarit.texte());
        assertThat(brouillon.contenu().dureeMinutes()).isNull();
        assertThat(brouillon.gabarit()).contains(new GabaritUtilise("VISITE-SAD", 1));
    }

    private static SituationDeSaisie situation(String profession, String contexte) {
        return new SituationDeSaisie(Optional.of(profession), Set.of(), Set.of(), Set.of(), Optional.empty(),
                Optional.of(contexte));
    }
}
